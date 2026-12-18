package com.gbros.tabslite.ui.tab

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gbros.tabslite.R
import com.gbros.tabslite.data.tab.CapoSuggestion
import com.gbros.tabslite.data.tab.FavoriteKey
import com.gbros.tabslite.data.tab.TabViewMode
import com.gbros.tabslite.platform.SaveRequest
import com.gbros.tabslite.platform.rememberSaveSong
import com.gbros.tabslite.utilities.tagKey

/** Opens the list of songs with a tag ([tagKey]) */
val LocalNavigateToTag = compositionLocalOf<(String) -> Unit> { {} }

/** What the fork adds to [TabScreen]: see [TabForkController] */
data class TabForkActions(
    val onCapoStep: (up: Boolean, keepKey: Boolean) -> Unit = { _, _ -> },
    val onToggleFavoriteKey: () -> Unit = {},
    val onSelectFavoriteKey: (FavoriteKey) -> Unit = {},
    val onSelectOriginalKey: () -> Unit = {},
    val onSelectCapoSuggestion: (CapoSuggestion) -> Unit = {},
    /** Pauses autoscroll and goes back to the top; null without the button */
    val onAutoscrollResetClick: (() -> Unit)? = null,
    val onSectionReferencesExpandedToggled: (Boolean) -> Unit = {},
    val onChordHintsToggled: (Boolean) -> Unit = {},
    val onTabViewModeSelected: (TabViewMode) -> Unit = {},
    val onColumnCountChange: (Int) -> Unit = {},
    val onTextSizeStep: (Boolean) -> Unit = {},
    val onDetailsHiddenToggled: (Boolean) -> Unit = {},
    val onHeaderDiagramsToggled: (Boolean) -> Unit = {},
    val onBlankLinesHiddenToggled: (Boolean) -> Unit = {},
    val onTagClick: (String) -> Unit = {},
    val onTagsChange: (List<String>) -> Unit = {},
    val onSaveSongFile: (tabId: String) -> Unit = {},
)

@Composable
internal fun rememberTabForkActions(viewModel: TabViewModel): TabForkActions {
    val saveSong = rememberSaveSong()
    val fork = viewModel.fork
    return TabForkActions(
        onCapoStep = fork::onCapoStep,
        onToggleFavoriteKey = fork::onToggleFavoriteKey,
        onSelectFavoriteKey = fork::onSelectFavoriteKey,
        onSelectOriginalKey = fork::onTransposeToOriginalClick,
        onSelectCapoSuggestion = fork::onCapoSuggestionClick,
        onAutoscrollResetClick = viewModel::onAutoscrollResetClick,
        onSectionReferencesExpandedToggled = fork::onSectionReferencesExpandedToggled,
        onChordHintsToggled = fork::onChordHintsToggled,
        onTabViewModeSelected = fork::onTabViewModeSelected,
        onColumnCountChange = fork::onColumnCountChange,
        onTextSizeStep = viewModel::onTextSizeStep,
        onDetailsHiddenToggled = fork::onDetailsHiddenToggled,
        onHeaderDiagramsToggled = fork::onHeaderDiagramsToggled,
        onBlankLinesHiddenToggled = fork::onBlankLinesHiddenToggled,
        onTagClick = LocalNavigateToTag.current,
        onTagsChange = fork::onTagsChange,
        onSaveSongFile = { saveSong(SaveRequest.Single(it)) },
    )
}

/** The tab menu's display options, and saving the song to a song folder */
@Composable
internal fun TabForkMenuItems(state: TabUiState, actions: TabForkActions, closeMenu: () -> Unit) {
    val fork = state.fork
    SongDisplayMenuItems(
        viewMode = fork.tabViewMode,
        expandReferences = fork.sectionReferencesExpanded,
        chordHints = fork.chordHintsShown,
        onViewModeSelected = actions.onTabViewModeSelected,
        onExpandReferencesToggled = actions.onSectionReferencesExpandedToggled,
        onChordHintsToggled = actions.onChordHintsToggled,
        layout = fork.layout,
        onHeaderDiagramsToggled = actions.onHeaderDiagramsToggled,
        onBlankLinesHiddenToggled = actions.onBlankLinesHiddenToggled,
    )
    val tab = state.tab
    if (tab != null && tab.tabAccessType != "local_file") DropdownMenuItem(
        text = { Text(stringResource(R.string.save_song_file)) },
        onClick = { closeMenu(); actions.onSaveSongFile(tab.tabId) },
    )
}

/** The layout controls, the tab's title and its tags */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TabTitleHeader(state: TabUiState, title: AnnotatedString, columns: TabColumns, actions: TabForkActions) {
    val layout = state.fork.layout
    FlowRow(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
        ColumnCountStepper(columns.count, actions.onColumnCountChange, columns.maxColumns)
        TextSizeStepper(state.fontSizeSp, actions.onTextSizeStep)
        IconButton(onClick = { actions.onDetailsHiddenToggled(!layout.detailsHidden) }) {
            Icon(
                imageVector = if (layout.detailsHidden) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                contentDescription = stringResource(
                    if (layout.detailsHidden) R.string.tab_show_details_accessibility_text else R.string.tab_hide_details_accessibility_text
                ),
            )
        }
    }

    Text(  // Tab title
        text = title,
        style = MaterialTheme.typography.titleLarge,
        overflow = TextOverflow.Ellipsis,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp)
    )
    var showEditTags by remember { mutableStateOf(false) }
    val tags = state.fork.tags
    if (tags.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            for (tag in tags) TextButton(onClick = { actions.onTagClick(tagKey(tag)) }) { Text("#$tag") }
            TextButton(onClick = { showEditTags = true }) { Text(stringResource(R.string.tab_edit_tags)) }
        }
    } else if (state.tab != null) {
        TextButton(onClick = { showEditTags = true }) { Text(stringResource(R.string.tab_edit_tags)) }
    }
    if (showEditTags) {
        EditTagsDialog(tags = tags, allTags = state.fork.allTags, onConfirm = actions.onTagsChange, onDismiss = { showEditTags = false })
    }
}

/**
 * The tab's description, summary, chord diagrams, note and key controls, unless the user hid the
 * details
 */
@Composable
internal fun TabDetails(
    state: TabUiState,
    onNavigateToTabByTabId: (id: String) -> Unit,
    onSimplifyClick: () -> Unit,
    onChordClick: (chord: String) -> Unit,
    onRetryNote: () -> Unit,
    onNoteClick: () -> Unit,
    onTransposeResetClick: () -> Unit,
    onTransposeUpClick: () -> Unit,
    onTransposeDownClick: () -> Unit,
    actions: TabForkActions,
) {
    val layout = state.fork.layout
    if (layout.detailsHidden) return
    val tab = state.tab
    val hasChords = state.hasChords
    val playingKey = state.fork.playingKey
    TabDescription(
        text = tab?.versionDescription.orEmpty(),
        key = tab?.tabId.orEmpty(),
        modifier = Modifier.padding(bottom = 8.dp),
    )

    TabSummary(
        difficulty = tab?.difficulty.orEmpty(),
        tuning = tab?.tuning.orEmpty(),
        capo = playingKey.capo,
        key = playingKey.writtenKey,
        soundingKey = playingKey.writtenKey.takeIf { hasChords && it.isNotBlank() }?.let {
            shownKey(it, state.transpose + playingKey.capo, state.chords.useFlats, state.chords.chordNotation)
        }.orEmpty(),
        version = tab?.version ?: 0,
        currentTabId = tab?.tabId,
        songVersions = state.songVersions,
        onNavigateToTabById = onNavigateToTabByTabId,
        belowVersions = if (hasChords) {
            { modifier -> SimplifyChordsButton(state = state.chords.simplify, onClick = onSimplifyClick, modifier = modifier) }
        } else null,
    )
    SongHeaderDiagrams(layout, state.chords, onChordClick)

    val note = state.myNote
    if (state.canEditNote && state.noteState == NoteState.Failed) {
        // not "no note": one may be there, which a new note would replace
        NoteLoadFailed(onRetry = onRetryNote, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
    } else if (note != null && state.canEditNote) {
        TabNote(
            note = note,
            onClick = onNoteClick,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }

    if (hasChords) {
        TabTransposeSection(
            transpose = state.transpose,
            playingKey = playingKey,
            useFlats = state.chords.useFlats,
            notation = state.chords.chordNotation,
            onTransposeResetClick = onTransposeResetClick,
            onTransposeUpClick = onTransposeUpClick,
            onTransposeDownClick = onTransposeDownClick,
            onCapoStep = actions.onCapoStep,
            onToggleFavoriteKey = actions.onToggleFavoriteKey,
            onSelectFavoriteKey = actions.onSelectFavoriteKey,
            onSelectOriginal = actions.onSelectOriginalKey,
            onSelectSuggestion = actions.onSelectCapoSuggestion,
        )
    }
}

/** Keeps the top bar's title clear of [TabBackButtonOverlay] */
@Composable
internal fun TabBackButtonSpace() {
    Spacer(Modifier.width(48.dp))
}

/** The Back button (or [navigationIcon]), staying on screen while the tab scrolls */
@Composable
internal fun BoxScope.TabBackButtonOverlay(navigationIcon: (@Composable () -> Unit)?, onNavigateBack: () -> Unit, start: Dp) {
    Box(modifier = Modifier.align(Alignment.TopStart).padding(start = start)) {
        if (navigationIcon != null) navigationIcon() else TabBackButton(onNavigateBack)
    }
}
