package com.gbros.tabslite.ui.common

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalSoundEffect
import androidx.compose.ui.platform.SoundEffect
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.window.Dialog
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The Click sounds setting, for buttons on screen and in the dialogs they open */
@RunWith(RobolectricTestRunner::class)
class ClickSoundsTest {
    @get:Rule
    val compose = createComposeRule()

    /** The system's click sound, counting how often it plays */
    private val clicks = object : SoundEffect {
        var played = 0
        override fun playClickSound() {
            played++
        }
    }

    private fun showButtons(play: Boolean) = compose.setContent {
        CompositionLocalProvider(LocalSoundEffect provides clicks) {
            ClickSounds(play = play) {
                TextButton(onClick = {}) { Text("On screen") }
                Dialog(onDismissRequest = {}) {
                    TextButton(onClick = {}) { Text("In a dialog") }
                }
            }
        }
    }

    @Test
    fun buttonsClickWhileTheSettingIsOn() {
        showButtons(play = true)
        compose.onNodeWithText("On screen").performClick()
        compose.onNodeWithText("In a dialog").performClick()
        compose.runOnIdle { assertEquals(2, clicks.played) }
    }

    @Test
    fun noButtonClicksWithTheSettingOff() {
        showButtons(play = false)
        compose.onNodeWithText("On screen").performClick()
        compose.onNodeWithText("In a dialog").performClick()
        compose.runOnIdle { assertEquals(0, clicks.played) }
    }
}
