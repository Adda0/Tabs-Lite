package com.gbros.tabslite.ui.common

import android.content.res.Resources
import android.view.KeyEvent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.gbros.tabslite.R
import com.gbros.tabslite.ui.tab.tabShortcutHelp
import com.gbros.tabslite.ui.theme.AppTheme
import com.gbros.tabslite.utilities.ShortcutHelp
import com.gbros.tabslite.utilities.ShortcutHelpGroup
import com.gbros.tabslite.utilities.appShortcutHelp

/**
 * The keyboard shortcuts of the screens showing, for a keyboard whose Meta+/ (Android's own list) the
 * system doesn't get, as on a Linux desktop running the app in Waydroid
 */
@Composable
fun KeyboardShortcutsDialog(groups: List<ShortcutHelpGroup>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.generic_action_close)) } },
        title = { Text(stringResource(R.string.keyboard_shortcuts_title)) },
        text = {
            LazyColumn {
                groups.filter { it.shortcuts.isNotEmpty() }.forEach { group ->
                    item {
                        Text(
                            text = stringResource(group.title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                        )
                    }
                    // the keys that do the same thing share a row
                    items(group.shortcuts.groupBy { it.label }.entries.toList()) { (label, shortcuts) ->
                        ShortcutRow(label = stringResource(label), shortcuts = shortcuts)
                    }
                }
            }
        },
    )
}

@Composable
private fun ShortcutRow(label: String, shortcuts: List<ShortcutHelp>) {
    val resources = LocalResources.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, modifier = Modifier.weight(1f).padding(end = 8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            shortcuts.forEachIndexed { index, shortcut ->
                if (index > 0) Text(text = "/", modifier = Modifier.align(Alignment.CenterVertically))
                shortcutKeyNames(resources, shortcut.keyCode, shortcut.modifiers).forEach { KeyCap(it) }
            }
        }
    }
}

@Composable
private fun KeyCap(name: String) {
    Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
        Text(text = name, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
    }
}

/**
 * The keys to press for a shortcut, as printed on a keyboard: the modifiers, then the key
 *
 * @param modifiers Its `KeyEvent.META_*_ON` flags
 */
internal fun shortcutKeyNames(resources: Resources, keyCode: Int, modifiers: Int): List<String> = buildList {
    if (modifiers and KeyEvent.META_CTRL_ON != 0) add(resources.getString(R.string.key_ctrl))
    if (modifiers and KeyEvent.META_ALT_ON != 0) add(resources.getString(R.string.key_alt))
    if (modifiers and KeyEvent.META_SHIFT_ON != 0) add(resources.getString(R.string.key_shift))
    add(keyName(resources, keyCode))
}

private fun keyName(resources: Resources, keyCode: Int): String = when (keyCode) {
    KeyEvent.KEYCODE_ESCAPE -> resources.getString(R.string.key_escape)
    KeyEvent.KEYCODE_ENTER -> resources.getString(R.string.key_enter)
    KeyEvent.KEYCODE_TAB -> resources.getString(R.string.key_tab)
    KeyEvent.KEYCODE_DPAD_UP -> "↑"
    KeyEvent.KEYCODE_DPAD_DOWN -> "↓"
    KeyEvent.KEYCODE_DPAD_LEFT -> "←"
    KeyEvent.KEYCODE_DPAD_RIGHT -> "→"
    // Ctrl and = makes the text bigger with or without Shift, so it's Ctrl + to the user
    KeyEvent.KEYCODE_EQUALS -> "+"
    KeyEvent.KEYCODE_MINUS -> "−"
    KeyEvent.KEYCODE_SLASH -> "/"
    KeyEvent.KEYCODE_COMMA -> ","
    in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> ('0' + (keyCode - KeyEvent.KEYCODE_0)).toString()
    in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> ('A' + (keyCode - KeyEvent.KEYCODE_A)).toString()
    else -> KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_")
}

@Composable @Preview
private fun KeyboardShortcutsDialogPreview() {
    AppTheme {
        KeyboardShortcutsDialog(groups = listOf(appShortcutHelp, tabShortcutHelp(playlistNavigation = true)), onDismiss = {})
    }
}
