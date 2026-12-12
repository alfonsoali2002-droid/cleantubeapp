package com.example

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import com.example.data.preferences.SettingsRepository

class YourTubeApplication : Application() {

    lateinit var settingsRepository: SettingsRepository
        private set

    val isLowRamDeviceBox: Boolean by lazy {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        am == null || am.isLowRamDevice || am.memoryClass <= 128
    }

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(this)
    }
}
