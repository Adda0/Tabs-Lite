package com.gbros.tabslite.ui.tab

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gbros.tabslite.R
import com.gbros.tabslite.data.chord.Chord
import com.gbros.tabslite.data.chord.ChordNotation
import com.gbros.tabslite.data.tab.CapoSuggestion
import com.gbros.tabslite.data.tab.ChordDifficulty
import com.gbros.tabslite.data.tab.FavoriteKey
import com.gbros.tabslite.data.tab.MAX_CAPO
import com.gbros.tabslite.data.tab.isSameTransposition

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TabTransposeSection(
    transpose: Int,
    playingKey: TabPlayingKeyUiState,
    useFlats: Boolean,
    notation: ChordNotation,
    onTransposeResetClick: () -> Unit,
    onTransposeDownClick: () -> Unit,
    onTransposeUpClick: () -> Unit,
    onCapoStep: (up: Boolean, keepKey: Boolean) -> Unit,
    onToggleFavoriteKey: () -> Unit,
    onSelectFavoriteKey: (FavoriteKey) -> Unit,
    onSelectOriginal: () -> Unit,
    onSelectSuggestion: (CapoSuggestion) -> Unit,
) {
    val writtenKey = playingKey.writtenKey
    val capo = playingKey.capo
    val writtenCapo = playingKey.writtenCapo
    fun signed(steps: Int) = if (steps > 0) "+$steps" else steps.toString()
    fun keyName(steps: Int) = if (writtenKey.isBlank()) signed(steps) else shownKey(writtenKey, steps, useFlats, notation)
    fun keyWithSteps(steps: Int) = if (writtenKey.isBlank()) signed(steps) else "${keyName(steps)} (${signed(steps)})"
    fun describe(steps: Int, fret: Int) = if (fret > 0) "${keyName(steps)}@$fret (${keyName(steps + fret)})" else keyName(steps)
    val favoriteHere = playingKey.favoriteKeys.any { it.sameAs(transpose, capo) }

    Column(Modifier.padding(horizontal = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.tab_transpose_status, keyWithSteps(transpose + capo), keyWithSteps(transpose), capo),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
            )
            IconButton(
                onClick = onTransposeResetClick,
                enabled = transpose != 0 || capo != writtenCapo,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.tab_transpose_reset))
            }
            IconButton(onClick = onToggleFavoriteKey, modifier = Modifier.size(36.dp)) {
                Icon(
                    if (favoriteHere) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = stringResource(if (favoriteHere) R.string.tab_transpose_favorite_remove else R.string.tab_transpose_favorite_add),
                )
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TabStepper(
                value = if (writtenKey.isBlank()) stringResource(R.string.tab_transpose, transpose)
                else stringResource(R.string.tab_transpose_chords, keyWithSteps(transpose)),
                decrease = R.string.tab_chords_down_accessibility_text,
                increase = R.string.tab_chords_up_accessibility_text,
                onDecrease = onTransposeDownClick,
                onIncrease = onTransposeUpClick,
            )
            TabStepper(
                value = stringResource(R.string.tab_transpose_capo, capo),
                decrease = R.string.tab_capo_down_accessibility_text,
                increase = R.string.tab_capo_up_accessibility_text,
                onDecrease = { onCapoStep(false, false) },
                onIncrease = { onCapoStep(true, false) },
                decreaseEnabled = capo > 0,
                increaseEnabled = capo < MAX_CAPO,
            )
            TabStepper(
                value = stringResource(R.string.tab_transpose_capo_keep_key),
                decrease = R.string.tab_capo_keep_key_down_accessibility_text,
                increase = R.string.tab_capo_keep_key_up_accessibility_text,
                onDecrease = { onCapoStep(false, true) },
                onIncrease = { onCapoStep(true, true) },
                decreaseEnabled = capo > 0,
                increaseEnabled = capo < MAX_CAPO,
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            FilterChip(
                selected = isSameTransposition(playingKey.originalTranspose, transpose) && writtenCapo == capo,
                onClick = onSelectOriginal,
                label = { Text(stringResource(R.string.tab_transpose_original, describe(playingKey.originalTranspose, writtenCapo))) },
            )
            for (favorite in playingKey.favoriteKeys) {
                FilterChip(
                    selected = favorite.sameAs(transpose, capo),
                    onClick = { onSelectFavoriteKey(favorite) },
                    label = { Text(describe(favorite.transpose, favorite.capo)) },
                    leadingIcon = {
                        Icon(
                            if (favorite.best) Icons.Filled.Star else Icons.Filled.Favorite,
                            contentDescription = if (favorite.best) stringResource(R.string.tab_transpose_favorite_best) else null,
                        )
                    },
                )
            }
            for (suggestion in playingKey.suggestions) {
                val difficulty = when (suggestion.level) {
                    ChordDifficulty.Easy -> R.string.tab_capo_suggestions_difficulty_easy
                    ChordDifficulty.Medium -> R.string.tab_capo_suggestions_difficulty_medium
                    ChordDifficulty.Hard -> R.string.tab_capo_suggestions_difficulty_hard
                }
                FilterChip(
                    selected = isSameTransposition(suggestion.transpose, transpose) && suggestion.capo == capo,
                    onClick = { onSelectSuggestion(suggestion) },
                    label = { Text(stringResource(R.string.tab_capo_suggestion, describe(suggestion.transpose, suggestion.capo), stringResource(difficulty))) },
                )
            }
        }
    }
}

internal fun shownKey(writtenKey: String, steps: Int, useFlats: Boolean, notation: ChordNotation): String =
    notation.display(Chord.transposeChord(writtenKey.trim().replace('♯', '#').replace('♭', 'b'), steps, useFlats))