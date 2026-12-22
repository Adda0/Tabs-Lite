package com.gbros.tabslite.utilities

import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.gbros.tabslite.ui.common.shortcutKeyNames
import com.gbros.tabslite.ui.home.HomePage
import com.gbros.tabslite.ui.tab.tabShortcutHelp
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class AppKeyboardShortcutsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var backs = 0

    @After
    fun closeTheList() = KeyboardShortcutsList.hide()

    private fun show(canGoBack: Boolean = true) = compose.setContent {
        AppKeyboardShortcuts()
        BackHandler(enabled = canGoBack) { backs++ }
    }

    private val ctrl = AndroidKeyEvent.META_CTRL_ON or AndroidKeyEvent.META_CTRL_LEFT_ON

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

    @Test
    @Config(qualifiers = "w600dp-h1600dp")  // every row of the list on screen
    fun ctrlSlashListsTheShortcutsOfTheScreensShowing() {
        compose.setContent {
            AppKeyboardShortcuts()
            ProvideKeyboardShortcutHelp(tabShortcutHelp(playlistNavigation = false))
        }
        assertTrue(press(AndroidKeyEvent.KEYCODE_SLASH, meta = ctrl))

        // the title, and the row of its own shortcut
        compose.onAllNodesWithText("Keyboard shortcuts").assertCountEquals(2)
        // Escape and Alt+Left share a row
        compose.onNodeWithText("Back").assertIsDisplayed()
        compose.onNodeWithText("Esc").assertIsDisplayed()
        compose.onNodeWithText("Bigger text").assertIsDisplayed()
        compose.onNodeWithText("Search").assertIsDisplayed()

        compose.onNodeWithText("Close").performClick()
        compose.onNodeWithText("Bigger text").assertDoesNotExist()
    }

    @Test
    fun questionMarkListsTheShortcutsWhereverTheLayoutHasIt() {
        assertEquals(AppShortcut.ShowShortcuts, appShortcut(Key.Slash, KeyModifiers(shift = true), '?'.code))
        // on a German keyboard ? is Shift and ß
        assertEquals(AppShortcut.ShowShortcuts, appShortcut(Key.Minus, KeyModifiers(shift = true), '?'.code))
        assertNull(appShortcut(Key.Slash, KeyModifiers(ctrl = true, shift = true), '?'.code))
        assertNull(appShortcut(Key.Slash, KeyModifiers.None, '/'.code))
    }

    @Test
    fun keysAreNamedAsOnAKeyboard() {
        val resources = compose.activity.resources
        assertEquals(listOf("Alt", "←"), shortcutKeyNames(resources, AndroidKeyEvent.KEYCODE_DPAD_LEFT, AndroidKeyEvent.META_ALT_ON))
        assertEquals(listOf("Ctrl", "+"), shortcutKeyNames(resources, AndroidKeyEvent.KEYCODE_EQUALS, AndroidKeyEvent.META_CTRL_ON))
        assertEquals(listOf("Ctrl", "F"), shortcutKeyNames(resources, AndroidKeyEvent.KEYCODE_F, AndroidKeyEvent.META_CTRL_ON))
        assertEquals(listOf("Ctrl", "3"), shortcutKeyNames(resources, AndroidKeyEvent.KEYCODE_3, AndroidKeyEvent.META_CTRL_ON))
        assertEquals(listOf("Esc"), shortcutKeyNames(resources, AndroidKeyEvent.KEYCODE_ESCAPE, 0))
    }

    @Test
    fun ctrlAndANumberOpensThatHomePage() {
        val ctrlOnly = KeyModifiers(ctrl = true)
        assertEquals(AppShortcut.OpenHomePage(HomePage.Favorites), appShortcut(Key.One, ctrlOnly))
        assertEquals(AppShortcut.OpenHomePage(HomePage.Popular), appShortcut(Key.NumPad2, ctrlOnly))
        assertEquals(AppShortcut.OpenHomePage(HomePage.Tonight), appShortcut(Key.Five, ctrlOnly))
        assertNull("no sixth page", appShortcut(Key.Six, ctrlOnly))
        assertNull(appShortcut(Key.One, KeyModifiers.None))
        assertNull(appShortcut(Key.One, KeyModifiers(ctrl = true, shift = true)))
        assertNull(appShortcut(Key.One, KeyModifiers(alt = true)))

        val opened = mutableListOf<HomePage>()
        compose.setContent { AppKeyboardShortcuts(onOpenHomePage = { opened += it }) }
        assertTrue(press(AndroidKeyEvent.KEYCODE_3, meta = ctrl))
        assertEquals(listOf(HomePage.Playlists), opened)
    }

    @Test
    fun ctrlCommaOpensTheMainMenuOnTheHomeScreen() {
        assertEquals(AppShortcut.OpenSettings, appShortcut(Key.Comma, KeyModifiers(ctrl = true)))

        var wentHome = 0
        var menuOpened = 0
        compose.setContent {
            AppKeyboardShortcuts(onOpenMainMenu = { wentHome++ })
            OnMainMenuShortcut { menuOpened++ }
        }
        assertTrue(press(AndroidKeyEvent.KEYCODE_COMMA, meta = ctrl))
        compose.runOnIdle {
            assertEquals(1, wentHome)
            assertEquals(1, menuOpened)
        }
    }
}
