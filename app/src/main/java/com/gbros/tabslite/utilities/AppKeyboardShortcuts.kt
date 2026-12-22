package com.gbros.tabslite.utilities

import android.content.res.Configuration
import android.os.SystemClock
import android.view.KeyEvent.KEYCODE_1
import android.view.KeyEvent.KEYCODE_COMMA
import android.view.KeyEvent.KEYCODE_DPAD_LEFT
import android.view.KeyEvent.KEYCODE_ENTER
import android.view.KeyEvent.KEYCODE_ESCAPE
import android.view.KeyEvent.KEYCODE_SLASH
import android.view.KeyEvent.KEYCODE_TAB
import android.view.KeyEvent.META_ALT_ON
import android.view.KeyEvent.META_CTRL_ON
import android.view.KeyEvent.META_SHIFT_ON
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalInputModeManager
import com.gbros.tabslite.R
import com.gbros.tabslite.ui.common.KeyboardShortcutsDialog
import com.gbros.tabslite.ui.home.HomePage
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

    /** Open the main menu, which has the settings */
    data object OpenSettings : AppShortcut

    /** Show one of the home screen's pages */
    data class OpenHomePage(val page: HomePage) : AppShortcut
}

/** Ctrl and the page's number shows a home screen page, as Ctrl and a number shows a browser's tab */
private val PAGE_NUMBER_KEYS = listOf(
    listOf(Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six, Key.Seven, Key.Eight, Key.Nine),
    listOf(Key.NumPad1, Key.NumPad2, Key.NumPad3, Key.NumPad4, Key.NumPad5, Key.NumPad6, Key.NumPad7, Key.NumPad8, Key.NumPad9),
)

private fun homePageNumbered(key: Key): HomePage? {
    val index = PAGE_NUMBER_KEYS.firstNotNullOfOrNull { keys -> keys.indexOf(key).takeIf { it >= 0 } } ?: return null
    return HomePage.entries.getOrNull(index)
}

/**
 * Map a key press to a shortcut that works on every screen:
 * - Alt ← : back, as in browsers
 * - Ctrl / or ? : the list of keyboard shortcuts
 * - Ctrl , : the main menu with the settings, as many apps open their preferences
 * - Ctrl and a number : that home screen page, in their order there
 *
 * Escape goes back too, even from a text field, so it isn't here: see [isEscape].
 *
 * @param typed The character the key types, matched for ? wherever a keyboard layout has it
 */
internal fun appShortcut(key: Key, modifiers: KeyModifiers, typed: Int = 0): AppShortcut? = when {
    modifiers.altOnly && key == Key.DirectionLeft -> AppShortcut.Back
    modifiers.ctrlOnly && !modifiers.shift -> when (key) {
        Key.Slash -> AppShortcut.ShowShortcuts
        Key.Comma -> AppShortcut.OpenSettings
        else -> homePageNumbered(key)?.let { AppShortcut.OpenHomePage(it) }
    }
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
        ShortcutHelp(R.string.shortcut_focus_next, KEYCODE_TAB, 0),
        ShortcutHelp(R.string.shortcut_focus_previous, KEYCODE_TAB, META_SHIFT_ON),
        ShortcutHelp(R.string.shortcut_press_focused, KEYCODE_ENTER, 0),
        ShortcutHelp(R.string.keyboard_shortcuts_title, KEYCODE_SLASH, META_CTRL_ON),
        ShortcutHelp(R.string.menu_section_settings, KEYCODE_COMMA, META_CTRL_ON),
    ) + HomePage.entries.mapIndexed { index, page -> ShortcutHelp(page.title, KEYCODE_1 + index, META_CTRL_ON) }
)

@get:StringRes
private val HomePage.title: Int
    get() = when (this) {
        HomePage.Favorites -> R.string.title_favorites_playlist
        HomePage.Popular -> R.string.title_popular_playlist
        HomePage.Playlists -> R.string.title_playlists_page
        HomePage.LocalFiles -> R.string.title_local_files_page
        HomePage.Tonight -> R.string.title_tonight_page
    }

/**
 * Asks the home screen to open its main menu, from Ctrl+, on any screen: the app goes to the home
 * screen, and the menu opens once it's shown
 */
object MainMenuShortcut {
    private val _requested = MutableStateFlow(false)
    val requested: StateFlow<Boolean> = _requested.asStateFlow()

    fun request() {
        _requested.value = true
    }

    fun consume() {
        _requested.value = false
    }
}

/**
 * Open the main menu when [MainMenuShortcut] asks for it, while this composable is on screen
 */
@Composable
fun OnMainMenuShortcut(open: () -> Unit) {
    val currentOpen by rememberUpdatedState(open)
    LaunchedEffect(Unit) {
        MainMenuShortcut.requested.collect { requested ->
            if (requested) {
                MainMenuShortcut.consume()
                currentOpen()
            }
        }
    }
}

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
 * Whether the focus is moved with keys now rather than by touch, so the control that has it should be
 * marked: always on a TV, and elsewhere once a keyboard's key has moved the focus or typed (Android
 * leaves touch mode then, until the screen is touched again)
 */
@Composable
fun keyboardNavigation(): Boolean = LocalIsTv.current || LocalInputModeManager.current.inputMode == InputMode.Keyboard

/**
 * When a key last moved the focus, so a control can tell that it got the focus on the way to another
 * rather than by being picked
 */
object FocusMoveKeys {
    /** Long enough for the focus to change, whether while the key is handled or on the next frame */
    private const val JUST_NOW_MS = 300

    private var lastPressUptimeMs: Long? = null

    internal fun onKeyEvent(event: KeyEvent) {
        if (event.type != KeyEventType.KeyDown || event.modifiers.any) return
        when (event.key) {
            Key.Tab, Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight ->
                lastPressUptimeMs = event.nativeKeyEvent.eventTime
        }
    }

    /** Whether a key that moves the focus was pressed just now */
    fun movedFocusJustNow(): Boolean {
        val last = lastPressUptimeMs ?: return false
        return SystemClock.uptimeMillis() - last < JUST_NOW_MS
    }
}

/**
 * Handle the shortcuts that work on every screen. Put it before the screens, so their own shortcuts come
 * first.
 *
 * @param onOpenHomePage Go to the home screen, showing this page
 * @param onOpenMainMenu Go to the home screen, and open its main menu once it's shown (see [OnMainMenuShortcut])
 */
@Composable
fun AppKeyboardShortcuts(onOpenHomePage: (HomePage) -> Unit = {}, onOpenMainMenu: () -> Unit = {}) {
    ProvideKeyboardShortcutHelp(appShortcutHelp)
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val goBack: () -> Boolean = {
        // with nothing to go back to the system's Back would close the app, which a key shouldn't do by accident
        if (backDispatcher?.hasEnabledCallbacks() == true) backDispatcher.onBackPressed()
        true
    }
    OnKeyboardShortcut(whileTyping = true) { event ->
        // Tab and the arrows that move the focus come here too, since no screen takes them
        FocusMoveKeys.onKeyEvent(event)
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
                AppShortcut.OpenSettings -> { MainMenuShortcut.request(); onOpenMainMenu(); true }
                is AppShortcut.OpenHomePage -> { onOpenHomePage(shortcut.page); true }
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
