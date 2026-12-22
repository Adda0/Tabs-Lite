package com.gbros.tabslite.utilities

import android.view.KeyEvent.KEYCODE_DPAD_LEFT
import android.view.KeyEvent.KEYCODE_ESCAPE
import android.view.KeyEvent.META_ALT_ON
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import com.gbros.tabslite.R

/**
 * Keyboard shortcuts that work on every screen, beside Ctrl+F (see [isSearchShortcut])
 */
internal sealed interface AppShortcut {
    /** What the system's Back does, but never leaving the app */
    data object Back : AppShortcut
}

/**
 * Map a key press to a shortcut that works on every screen:
 * - Alt ← : back, as in browsers
 *
 * Escape goes back too, even from a text field, so it isn't here: see [isEscape].
 */
internal fun appShortcut(key: Key, modifiers: KeyModifiers): AppShortcut? = when {
    modifiers.altOnly && key == Key.DirectionLeft -> AppShortcut.Back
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
    )
)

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
        handleShortcut(event, appShortcut(event.key, event.modifiers)) { shortcut ->
            if (event.nativeKeyEvent.repeatCount > 0) return@handleShortcut true
            when (shortcut) {
                AppShortcut.Back -> goBack()
            }
        }
    }
}
