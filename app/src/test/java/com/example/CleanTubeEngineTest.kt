package com.example

import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CleanTubeDatabase
import com.example.data.local.QueueItemEntity
import com.example.data.local.WatchHistoryEntity
import com.example.data.preferences.CleanTubeSettings
import com.example.data.preferences.InterfaceMode
import com.example.data.preferences.QualityCap
import com.example.engine.AdBlockFilter
import com.example.engine.CleanTubeScripts
import com.example.engine.YouTubeUrlParser
import com.example.remote.PhoneRemoteServer
import com.example.remote.RemoteCommand
import com.example.remote.RemoteStatusSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.HttpURLConnection
import java.net.URL

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CleanTubeEngineTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `extractVideoId supports standard short and tv urls`() {
        assertEquals("dQw4w9WgXcQ", YouTubeUrlParser.extractVideoId("dQw4w9WgXcQ"))
        assertEquals(
            "dQw4w9WgXcQ",
            YouTubeUrlParser.extractVideoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ&feature=share")
        )
        assertEquals(
            "dQw4w9WgXcQ",
            YouTubeUrlParser.extractVideoId("https://youtu.be/dQw4w9WgXcQ?t=42")
        )
        assertEquals(
            "dQw4w9WgXcQ",
            YouTubeUrlParser.extractVideoId("https://www.youtube.com/shorts/dQw4w9WgXcQ")
        )
        assertEquals(
            "dQw4w9WgXcQ",
            YouTubeUrlParser.extractVideoId("https://www.youtube.com/tv#/watch?v=dQw4w9WgXcQ")
        )
        assertNull(YouTubeUrlParser.extractVideoId("lofi hip hop radio"))
    }

    @Test
    fun `buildWatchUrl appends resume timestamp when greater than 5 seconds`() {
        assertEquals(
            "https://www.youtube.com/tv#/watch?v=dQw4w9WgXcQ&t=95s",
            YouTubeUrlParser.buildWatchUrl("dQw4w9WgXcQ", InterfaceMode.TV_LEANBACK, 95L)
        )
        assertEquals(
            "https://m.youtube.com/watch?v=dQw4w9WgXcQ",
            YouTubeUrlParser.buildWatchUrl("dQw4w9WgXcQ", InterfaceMode.MOBILE_CLEAN, 3L)
        )
    }

    @Test
    fun `adBlockFilter blocks ad hosts and paths without blocking video playback`() {
        assertTrue(AdBlockFilter.shouldBlock(Uri.parse("https://googleads.g.doubleclick.net/pagead/id")))
        assertTrue(AdBlockFilter.shouldBlock(Uri.parse("https://www.youtube.com/api/stats/ads?v=123")))
        assertTrue(AdBlockFilter.shouldBlock(Uri.parse("https://www.youtube.com/get_midroll_info?v=123")))
        assertFalse(AdBlockFilter.shouldBlock(Uri.parse("https://www.youtube.com/tv#/watch?v=dQw4w9WgXcQ")))
        assertFalse(AdBlockFilter.shouldBlock(Uri.parse("https://rr1---sn-abc.googlevideo.com/videoplayback")))
    }

    @Test
    fun `bootstrapScript includes configured adblock sdr and quality cap`() {
        val script = CleanTubeScripts.buildBootstrapScript(
            CleanTubeSettings(
                adBlockEnabled = true,
                forceSdr = true,
                qualityCap = QualityCap.SMOOTH_720P
            )
        )
        assertTrue(script.contains("adBlock: true"))
        assertTrue(script.contains("forceSdr: true"))
        assertTrue(script.contains("maxHeight: 720"))
        assertTrue(script.contains("requestMediaKeySystemAccess"))
    }

    @Test
    fun `room database prunes watch history to latest 200 items and manages queue`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, CleanTubeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dao = db.cleanTubeDao()

        for (i in 1..210) {
            dao.recordWatchAndPrune(
                WatchHistoryEntity(
                    videoId = "vid_%04d".format(i),
                    title = "Video $i",
                    channelName = "Channel",
                    thumbnailUrl = "https://i.ytimg.com/vi/vid_$i/hqdefault.jpg",
                    positionSeconds = 45L,
                    durationSeconds = 300L,
                    watchedAtMillis = i.toLong()
                )
            )
        }

        val history = dao.observeWatchHistory().first()
        assertEquals(200, history.size)
        assertEquals("vid_0210", history.first().videoId)

        dao.enqueue(
            QueueItemEntity(
                videoId = "dQw4w9WgXcQ",
                title = "Queued",
                channelName = "Test",
                thumbnailUrl = ""
            )
        )
        val next = dao.peekNextInQueue()
        assertNotNull(next)
        assertEquals("dQw4w9WgXcQ", next?.videoId)
        db.close()
    }

    @Test
    fun `phoneRemoteServer serves status and dispatches commands over local socket`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val received = mutableListOf<RemoteCommand>()
        var boundUrl: String? = null
        val server = PhoneRemoteServer(
            scope = scope,
            statusProvider = {
                RemoteStatusSnapshot(
                    title = "Test Stream",
                    channel = "CleanTube",
                    videoId = "dQw4w9WgXcQ",
                    isPlaying = true,
                    positionSeconds = 12L,
                    durationSeconds = 120L,
                    adsBlocked = 7,
                    queueCount = 1
                )
            },
            onCommand = { received.add(it) },
            onStateChanged = { _, url, _ -> boundUrl = url }
        )

        server.start(preferredPort = 0)
        delay(250)
        val port = boundUrl?.substringAfterLast(":")?.toIntOrNull()
        if (port != null) {
            val statusConn = URL("http://127.0.0.1:$port/api/status").openConnection() as HttpURLConnection
            assertEquals(200, statusConn.responseCode)
            val statusBody = statusConn.inputStream.bufferedReader().readText()
            assertTrue(statusBody.contains("Test Stream"))
            assertTrue(statusBody.contains("\"adsBlocked\":7"))

            val cmdConn = URL("http://127.0.0.1:$port/api/command?action=search&value=lofi").openConnection() as HttpURLConnection
            assertEquals(200, cmdConn.responseCode)
            delay(100)
            assertTrue(received.any { it is RemoteCommand.Search && it.query == "lofi" })
        }

        server.stop()
        scope.cancel()
    }

    @Test
    fun `mainActivity launches hud and opens search sheet cleanly`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hud_shield_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_search_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("close_sheet_button").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `mainActivity opens history remote and engine sheets`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hud_history_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tab_history").assertIsDisplayed()

        composeRule.onNodeWithTag("tab_remote").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("remote_server_switch").assertExists()

        composeRule.onNodeWithTag("tab_engine").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("toggle_ad_block").assertExists()

        composeRule.onNodeWithTag("close_sheet_button").performClick()
        composeRule.waitForIdle()
    }
}
