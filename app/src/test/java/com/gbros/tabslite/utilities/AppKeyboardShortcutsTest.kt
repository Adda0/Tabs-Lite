package com.gbros.tabslite.utilities

import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AppKeyboardShortcutsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var backs = 0

    private fun show(canGoBack: Boolean = true) = compose.setContent {
        AppKeyboardShortcuts()
        BackHandler(enabled = canGoBack) { backs++ }
    }

    /** Press and release a key the way the root layout passes it on; true if both were consumed */
    private fun press(keyCode: Int, meta: Int = 0, typing: Boolean = false, repeat: Int = 0): Boolean = compose.runOnIdle {
        val down = HardwareKeyEvents.dispatch(AndroidKeyEvent(0, 0, AndroidKeyEvent.ACTION_DOWN, keyCode, repeat, meta), typing)
        val up = HardwareKeyEvents.dispatch(AndroidKeyEvent(0, 0, AndroidKeyEvent.ACTION_UP, keyCode, 0, meta), typing)
        down && up
    }

    private val alt = AndroidKeyEvent.META_ALT_ON or AndroidKeyEvent.META_ALT_LEFT_ON

    @Test
    fun escapeGoesBack() {
        show()
        assertTrue(press(AndroidKeyEvent.KEYCODE_ESCAPE))
        assertEquals(1, backs)
    }

    @Test
    fun escapeGoesBackFromATextField() {
        show()
        assertTrue(press(AndroidKeyEvent.KEYCODE_ESCAPE, typing = true))
        assertEquals(1, backs)
    }

    @Test
    fun aHeldEscapeGoesBackOnce() {
        show()
        press(AndroidKeyEvent.KEYCODE_ESCAPE)
        press(AndroidKeyEvent.KEYCODE_ESCAPE, repeat = 1)
        assertEquals(1, backs)
    }

    @Test
    fun altLeftGoesBackExceptWhileTyping() {
        show()
        assertTrue(press(AndroidKeyEvent.KEYCODE_DPAD_LEFT, meta = alt))
        assertEquals(1, backs)

        assertFalse(press(AndroidKeyEvent.KEYCODE_DPAD_LEFT, meta = alt, typing = true))
        assertEquals(1, backs)
    }

    @Test
    fun otherKeysDontGoBack() {
        show()
        assertFalse(press(AndroidKeyEvent.KEYCODE_DPAD_LEFT))
        assertFalse(press(AndroidKeyEvent.KEYCODE_ESCAPE, meta = AndroidKeyEvent.META_CTRL_ON or AndroidKeyEvent.META_CTRL_LEFT_ON))
        assertFalse(press(AndroidKeyEvent.KEYCODE_DPAD_LEFT, meta = alt or AndroidKeyEvent.META_SHIFT_ON or AndroidKeyEvent.META_SHIFT_LEFT_ON))
        assertEquals(0, backs)
    }

    @Test
    fun withNothingToGoBackToEscapeLeavesTheAppOpen() {
        show(canGoBack = false)
        assertTrue(press(AndroidKeyEvent.KEYCODE_ESCAPE))
        assertFalse(compose.activity.isFinishing)
    }
}
