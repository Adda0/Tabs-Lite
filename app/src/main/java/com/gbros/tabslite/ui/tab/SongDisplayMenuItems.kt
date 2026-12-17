package com.gbros.tabslite.ui.tab

import androidx.annotation.StringRes
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import com.gbros.tabslite.R
import com.gbros.tabslite.data.tab.TabViewMode

@Composable
internal fun SongDisplayMenuItems(
    viewMode: TabViewMode,
    expandReferences: Boolean,
    chordHints: Boolean,
    onViewModeSelected: (TabViewMode) -> Unit,
    onExpandReferencesToggled: (Boolean) -> Unit,
    onChordHintsToggled: (Boolean) -> Unit,
    layout: TabLayoutUiState,
    onHeaderDiagramsToggled: (Boolean) -> Unit,
    onBlankLinesHiddenToggled: (Boolean) -> Unit,
) {
    DisplayToggle(R.string.tab_expand_section_references, expandReferences, onExpandReferencesToggled)
    DisplayToggle(R.string.tab_chord_hints, chordHints, onChordHintsToggled)
    DisplayToggle(R.string.tab_header_diagrams, layout.headerDiagramsShown, onHeaderDiagramsToggled)
    DisplayToggle(R.string.tab_hide_blank_lines, layout.blankLinesHidden, onBlankLinesHiddenToggled)
    HorizontalDivider()
    for (mode in TabViewMode.entries) {
        val isSelected = mode == viewMode
        DropdownMenuItem(
            text = { Text(stringResource(mode.labelResId())) },
            trailingIcon = { RadioButton(selected = isSelected, onClick = null) },
            onClick = { onViewModeSelected(mode) },
            modifier = Modifier.semantics {
                role = Role.RadioButton
                selected = isSelected
            },
        )
    }
    HorizontalDivider()
}

@Composable
private fun DisplayToggle(@StringRes label: Int, checked: Boolean, onToggle: (Boolean) -> Unit) {
    DropdownMenuItem(
        text = { Text(stringResource(label)) },
        trailingIcon = { Switch(checked = checked, onCheckedChange = null) },
        onClick = { onToggle(!checked) },
        modifier = Modifier.semantics {
            role = Role.Switch
            toggleableState = ToggleableState(checked)
        },
    )
}

@StringRes
private fun TabViewMode.labelResId(): Int = when (this) {
    TabViewMode.Normal -> R.string.tab_view_mode_normal
    TabViewMode.LyricsOnly -> R.string.tab_view_mode_lyrics_only
    TabViewMode.ChordMap -> R.string.tab_view_mode_chord_map
}
