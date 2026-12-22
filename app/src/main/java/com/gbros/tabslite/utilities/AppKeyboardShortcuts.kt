package com.gbros.tabslite.utilities

import android.content.res.Configuration
import android.view.KeyEvent.KEYCODE_DPAD_LEFT
import android.view.KeyEvent.KEYCODE_ESCAPE
import android.view.KeyEvent.KEYCODE_SLASH
import android.view.KeyEvent.META_ALT_ON
import android.view.KeyEvent.META_CTRL_ON
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.platform.LocalConfiguration
import com.gbros.tabslite.R
import com.gbros.tabslite.ui.common.KeyboardShortcutsDialog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Keyboard shortcuts that work on every screen, beside Ctrl+F (see [isSearchShortcut])
 */
internal sealed interface AppShortcut {
    /** What the system's Back does, but never leaving the app */
    data object Back : AppShortcut

    /** Show the list of keyboard shortcuts */
    data object ShowShortcuts : AppShortcut
}

/**
 * Map a key press to a shortcut that works on every screen:
 * - Alt ← : back, as in browsers
 * - Ctrl / or ? : the list of keyboard shortcuts
 *
 * Escape goes back too, even from a text field, so it isn't here: see [isEscape].
 *
 * @param typed The character the key types, matched for ? wherever a keyboard layout has it
 */
internal fun appShortcut(key: Key, modifiers: KeyModifiers, typed: Int = 0): AppShortcut? = when {
    modifiers.altOnly && key == Key.DirectionLeft -> AppShortcut.Back
    modifiers.ctrlOnly && !modifiers.shift && key == Key.Slash -> AppShortcut.ShowShortcuts
    !modifiers.any && typed == '?'.code -> AppShortcut.ShowShortcuts
    else -> null
}

/** Whether this key is a plain Escape, which goes back (closing the search bar from its text field) */
internal fun isEscape(key: Key, modifiers: KeyModifiers): Boolean = key == Key.Escape && modifiers == KeyModifiers.None

/** The shortcuts that work on every screen, for the lists of keyboard shortcuts */
internal val appShortcutHelp = ShortcutHelpGroup(
    title = R.string.shortcut_group_navigation,
    shortcuts = listOf(
        ShortcutHelp(R.string.generic_action_back, KEYCODE_ESCAPE, 0),
        ShortcutHelp(R.string.generic_action_back, KEYCODE_DPAD_LEFT, META_ALT_ON),
        ShortcutHelp(R.string.keyboard_shortcuts_title, KEYCODE_SLASH, META_CTRL_ON),
    )
)

/**
 * Shows the list of keyboard shortcuts, from its shortcut or the main menu
 */
object KeyboardShortcutsList {
    private val _visible = MutableStateFlow(false)
    val visible: StateFlow<Boolean> = _visible.asStateFlow()

    fun show() {
        _visible.value = true
    }

    fun hide() {
        _visible.value = false
    }
}

/** Whether a keyboard is connected, to offer the list of keyboard shortcuts */
@Composable
fun hasHardwareKeyboard(): Boolean {
    val configuration = LocalConfiguration.current
    return configuration.keyboard == Configuration.KEYBOARD_QWERTY &&
        configuration.hardKeyboardHidden != Configuration.HARDKEYBOARDHIDDEN_YES
}

/**
 * Handle the shortcuts that work on every screen. Put it before the screens, so their own shortcuts come
 * first.
 */
@Composable
fun AppKeyboardShortcuts() {
    ProvideKeyboardShortcutHelp(appShortcutHelp)
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val goBack: () -> Boolean = {
        // with nothing to go back to the system's Back would close the app, which a key shouldn't do by accident
        if (backDispatcher?.hasEnabledCallbacks() == true) backDispatcher.onBackPressed()
        true
    }
    OnKeyboardShortcut(whileTyping = true) { event ->
        handleShortcut(event, Unit.takeIf { isEscape(event.key, event.modifiers) }) {
            // a held key repeats, which would go back through every screen
            if (event.nativeKeyEvent.repeatCount == 0) goBack()
            true
        }
    }
    OnKeyboardShortcut { event ->
        handleShortcut(event, appShortcut(event.key, event.modifiers, event.utf16CodePoint)) { shortcut ->
            if (event.nativeKeyEvent.repeatCount > 0) return@handleShortcut true
            when (shortcut) {
                AppShortcut.Back -> goBack()
                AppShortcut.ShowShortcuts -> { KeyboardShortcutsList.show(); true }
            }
        }
    }

    val showShortcuts by KeyboardShortcutsList.visible.collectAsState()
    if (showShortcuts) {
        // the screens showing when it opens; a dialog has no shortcuts of its own
        val groups = remember { KeyboardShortcutHelp.shownGroups() }
        KeyboardShortcutsDialog(groups = groups, onDismiss = KeyboardShortcutsList::hide)
    }
}
