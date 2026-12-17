package com.gbros.tabslite.ui.tab

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.gbros.tabslite.R
import com.gbros.tabslite.data.chord.Instrument
import kotlin.math.roundToInt

@Composable
internal fun TabBackButton(onBack: () -> Unit) {
    IconButton(onClick = onBack, modifier = Modifier.background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.small)) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.generic_action_back))
    }
}

@Composable
internal fun ColumnCountStepper(count: Int, onChange: (Int) -> Unit, maxColumns: Int = Int.MAX_VALUE) {
    val description = stringResource(R.string.column_count_value_accessibility_text, count)
    TabStepper(
        value = count.toString(),
        decrease = R.string.column_count_decrease_accessibility_text,
        increase = R.string.column_count_increase_accessibility_text,
        onDecrease = { onChange(count - 1) },
        onIncrease = { onChange(count + 1) },
        decreaseEnabled = count > 1,
        increaseEnabled = count < maxColumns,
        valueModifier = Modifier.semantics { contentDescription = description },
    )
}

@Composable
internal fun TextSizeStepper(fontSize: Float, onStep: (Boolean) -> Unit) {
    TabStepper(
        value = stringResource(R.string.tab_text_size_value, fontSize.roundToInt()),
        decrease = R.string.tab_text_size_decrease_accessibility_text,
        increase = R.string.tab_text_size_increase_accessibility_text,
        onDecrease = { onStep(false) },
        onIncrease = { onStep(true) },
        decreaseEnabled = fontSize > MIN_FONT_SIZE_SP,
        increaseEnabled = fontSize < MAX_FONT_SIZE_SP,
    )
}

@Composable
internal fun TabStepper(
    value: String,
    @StringRes decrease: Int,
    @StringRes increase: Int,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    decreaseEnabled: Boolean = true,
    increaseEnabled: Boolean = true,
    valueModifier: Modifier = Modifier,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onDecrease, enabled = decreaseEnabled, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.Remove, contentDescription = stringResource(decrease))
        }
        Text(value, modifier = valueModifier, style = MaterialTheme.typography.titleSmall)
        IconButton(onClick = onIncrease, enabled = increaseEnabled, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.Add, contentDescription = stringResource(increase))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SongHeaderDiagrams(layout: TabLayoutUiState, chords: TabChordsUiState, onChordClick: (String) -> Unit) {
    if (layout.tempo.isNotBlank()) Text(layout.tempo, style = MaterialTheme.typography.bodySmall)
    if (layout.rhythm.isNotBlank()) {
        if (layout.headerDiagramsShown) RhythmDiagram(layout.rhythm, modifier = Modifier.padding(vertical = 4.dp))
        else Text(layout.rhythm, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
    }
    if (layout.headerDiagramsShown) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (chords.instrument == Instrument.Piano) {
                chords.pinnedPianoChords.forEach { chord ->
                    PianoChordChip(chord, chords.chordNotation.display(chord.chordId), onClick = { onChordClick(chord.chordId) })
                }
            } else {
                chords.pinnedVariations.forEach { chord ->
                    ChordDiagramChip(chord, chords.chordNotation.display(chord.chordId), onClick = { onChordClick(chord.chordId) })
                }
            }
        }
    }
}
