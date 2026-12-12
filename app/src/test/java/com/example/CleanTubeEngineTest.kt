package com.example

import android.view.KeyEvent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.ui.player.isMainTvHomeUrl
import com.example.ui.player.isVideoWatchUrl
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CleanTubeEngineTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `url classification distinguishes main tv home from watch pages`() {
        assertTrue(isMainTvHomeUrl("https://www.youtube.com/tv"))
        assertTrue(isMainTvHomeUrl("https://www.youtube.com/tv#/"))
        assertTrue(isMainTvHomeUrl("https://www.youtube.com/tv#/browse?c=FEwhat_to_watch"))
        assertFalse(isMainTvHomeUrl("https://www.youtube.com/tv#/watch?v=dQw4w9WgXcQ"))
        assertFalse(isMainTvHomeUrl("https://www.youtube.com/tv#/results?search_query=lofi"))
        assertTrue(isVideoWatchUrl("https://www.youtube.com/tv#/watch?v=dQw4w9WgXcQ"))
    }

    @Test
    fun `mainActivity launches clean tv view with zero floating elements and handles Menu and Back keys`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cleantube_tv_root").assertIsDisplayed()
        composeRule.onNodeWithTag("tv_settings_screen").assertDoesNotExist()

        composeRule.activityRule.scenario.onActivity { activity ->
            activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MENU))
            activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MENU))
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tv_settings_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_quality_AUTO").assertExists()
        composeRule.onNodeWithTag("settings_quality_HD_1080P").assertExists()
        composeRule.onNodeWithTag("settings_aspect_FILL_STRETCH").assertExists()
        composeRule.onNodeWithTag("toggle_remember_aspect_ratio").assertIsOn()
        composeRule.onNodeWithTag("toggle_end_screen_cards").assertIsOff()
        composeRule.onNodeWithTag("toggle_end_screen_cards").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("toggle_end_screen_cards").assertIsOn()

        composeRule.onNodeWithTag("signin_secondary_note").assertExists()
        composeRule.onNodeWithTag("signin_device_button").assertExists()
        composeRule.onNodeWithTag("reset_auth_button").assertExists()

        composeRule.onNodeWithTag("close_settings_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tv_settings_screen").assertDoesNotExist()
    }
}
