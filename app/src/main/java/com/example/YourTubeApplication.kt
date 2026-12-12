package com.example

import android.app.ActivityManager
import android.app.Application
import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.local.YourTubeDatabase
import com.example.data.network.NetworkModule
import com.example.data.preferences.SettingsRepository
import com.example.data.repository.GoogleAuthRepository
import com.example.data.repository.SponsorBlockRepository
import com.example.data.repository.YouTubeRepository
import com.example.data.security.SecureTokenStorage

class AppContainer(context: Context) {
    private val database = YourTubeDatabase.getInstance(context)
    private val dao = database.yourTubeDao()
    private val tokenStorage = SecureTokenStorage(context)

    val settingsRepository = SettingsRepository(context)
    val authRepository = GoogleAuthRepository(
        dao = dao,
        authApi = NetworkModule.googleAuthApiService,
        userInfoApi = NetworkModule.googleUserInfoApiService,
        tokenStorage = tokenStorage
    )
    val sponsorBlockRepository = SponsorBlockRepository(
        context = context,
        dao = dao,
        api = NetworkModule.sponsorBlockApiService,
        moshi = NetworkModule.moshi
    )
    val youTubeRepository = YouTubeRepository(
        dao = dao,
        api = NetworkModule.youTubeApiService,
        authRepository = authRepository
    )
}

class YourTubeApplication : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    private var coilLoader: ImageLoader? = null

    val isLowRamDeviceBox: Boolean by lazy {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        am == null || am.isLowRamDevice || am.memoryClass <= 128
    }

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun newImageLoader(): ImageLoader {
        val memoryFraction = if (isLowRamDeviceBox) 0.12 else 0.18
        val diskBytes = if (isLowRamDeviceBox) 32L * 1024 * 1024 else 64L * 1024 * 1024

        return ImageLoader.Builder(this)
            .okHttpClient(NetworkModule.okHttpClient)
            .bitmapConfig(if (isLowRamDeviceBox) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888)
            .allowHardware(!isLowRamDeviceBox)
            .crossfade(!isLowRamDeviceBox)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(memoryFraction)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("yourtube_thumbs"))
                    .maxSizeBytes(diskBytes)
                    .build()
            }
            .build()
            .also { coilLoader = it }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE) {
            coilLoader?.memoryCache?.clear()
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        coilLoader?.memoryCache?.clear()
    }
}
