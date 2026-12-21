package com.gbros.tabslite.ui.tab

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.SubcomposeMeasureScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.toFontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gbros.tabslite.R
import com.gbros.tabslite.data.tab.TabContentBlock
import java.util.IdentityHashMap

/** A request to fit the song to the screen; [save] keeps the text size for the tab, as zooming does */
internal data class FitRequest(val id: Int, val save: Boolean)

/** Fitting the tab's text to the screen: see [TabFitMeasurer] */
@Stable
internal class TabFit {
    /** The size of the list's content, inside its side margins */
    var area by mutableStateOf(IntSize.Zero)
        private set
    var request by mutableStateOf<FitRequest?>(null)
        private set
    private var requests = 0

    /** For the tab's list, to measure the room its content has */
    val areaModifier: Modifier = Modifier.onSizeChanged { area = it }

    fun request(save: Boolean) {
        request = FitRequest(requests++, save)
    }

    fun done(finished: FitRequest) {
        if (request == finished) request = null
    }
}

private class LastRequest(var request: FitRequest? = null)

private data class FitResult(val request: FitRequest, val fontSizeSp: Float)

/**
 * When [fit] has a request, finds the largest text size at which all of [state]'s content, as it's shown
 * now, fits in [columnCount] columns of the list's area without scrolling, below the header
 * ([headerHeight]) and the pinned chords when they're in the list ([chordsInHeader]), and above
 * [bottomInset]. Blocks that keep their alignment must also fit across their column instead of
 * scrolling sideways, unless they can't at any size. Shows nothing.
 */
@Composable
internal fun TabFitMeasurer(
    fit: TabFit,
    state: TabUiState,
    columnCount: Int,
    chordsInHeader: Boolean,
    headerHeight: Int,
    viewportHeight: Dp,
    bottomInset: Dp,
    onFitted: suspend (FitRequest, fontSizeSp: Float) -> Unit,
) {
    val monospaceFamily = remember { Font(R.font.roboto_mono_regular).toFontFamily() }
    val textMeasurer = rememberTextMeasurer()
    val fitted by rememberUpdatedState(onFitted)
    val last = remember { LastRequest() }
    // reported from the composition: the list can't scroll while it's being measured
    var result by remember { mutableStateOf<FitResult?>(null) }
    result?.let { LaunchedEffect(it) { fitted(it.request, it.fontSizeSp) } }
    val blocks = state.content
    val indexed = remember(blocks) { blocks.toColumnBlocks() }
    SubcomposeLayout { _ ->
        val request = fit.request
        val area = fit.area
        if (request != null && request != last.request && blocks.isNotEmpty() && area.width > 0 && area.height > 0) {
            last.request = request
            result = FitResult(request, fittingFontSize(state, indexed, columnCount, area, chordsInHeader, headerHeight, viewportHeight, bottomInset, textMeasurer, monospaceFamily))
        }
        layout(0, 0) {}
    }
}

private fun SubcomposeMeasureScope.fittingFontSize(
    state: TabUiState,
    blocks: List<ColumnBlock>,
    columnCount: Int,
    area: IntSize,
    chordsInHeader: Boolean,
    headerHeight: Int,
    viewportHeight: Dp,
    bottomInset: Dp,
    textMeasurer: TextMeasurer,
    monospaceFamily: FontFamily,
): Float {
    val gap = if (columnCount > 1) columnGap(area.width, columnCount) else 0
    val width = (area.width - gap * (columnCount - 1)) / columnCount
    // as they are below the header, before they stick to the top
    val pinnedHeight = if (chordsInHeader) {
        subcompose("fit-pinned") {
            PinnedChords(
                chords = state.chords.pinnedVariations,
                pianoChords = state.chords.pinnedPianoChords,
                instrument = state.chords.instrument,
                notation = state.chords.chordNotation,
                stuckFraction = 0f,
            )
        }.maxOfOrNull { it.measure(Constraints(maxWidth = area.width)).height } ?: 0
    } else 0
    val height = if (columnCount == 1) {
        area.height - headerHeight - pinnedHeight - bottomInset.roundToPx()
    } else {
        // what the columns get below the header (see tabColumns), rounded as they are
        (viewportHeight - headerHeight.toDp()).coerceAtLeast(0.dp).roundToPx() - (pinnedHeight.toDp() + bottomInset).roundToPx()
    }
    if (height <= 0) return MIN_FONT_SIZE_SP

    var slot = 0
    fun heightOf(block: TabContentBlock, fontSizeSp: Float): Int = subcompose("fit-${slot++}") {
        TabContentBlockView(block = block, fontSizeSp = fontSizeSp, fontStyle = state.fontStyle, notation = state.chords.chordNotation, onChordClick = {})
    }.single().measure(Constraints(maxWidth = width)).height

    return largestFittingFontSize(MIN_FONT_SIZE_SP, monospaceFontSizeLimit(blocks, width, textMeasurer, monospaceFamily)) { fontSizeSp ->
        if (columnCount == 1) {
            var total = 0
            blocks.all { total += heightOf(it.block, fontSizeSp); total <= height }
        } else {
            // the fixed columns never overflow, so the song fits if the last one doesn't need to scroll
            val heights = IdentityHashMap<ColumnBlock, Int>()
            val measured = { entry: ColumnBlock -> heights.getOrPut(entry) { heightOf(entry.block, fontSizeSp) } }
            val lastColumn = partitionTabColumns(blocks, columnCount, height, measured).columns.last()
            lastColumn.sumOf(measured) <= height
        }
    }
}

/**
 * The largest text size at which every monospace block fits [width] once it shrinks (see
 * [MIN_MONOSPACE_SCALE]), rather than scrolling sideways; the largest size there is if some can't fit at all
 */
private fun monospaceFontSizeLimit(blocks: List<ColumnBlock>, width: Int, textMeasurer: TextMeasurer, monospaceFamily: FontFamily): Float {
    val longestLine = blocks.maxOfOrNull { entry ->
        if (entry.block.monospace) entry.block.content.text.lines().maxOfOrNull { it.trimEnd().length } ?: 0 else 0
    } ?: 0
    if (longestLine == 0) return MAX_FONT_SIZE_SP
    // every character of a monospace font is as wide, and text widths grow with the text size
    val widthPerSp = textMeasurer.measure("0".repeat(longestLine), TextStyle(fontFamily = monospaceFamily, fontSize = 100.sp)).size.width / 100f
    // the 0.98 is the room a monospace block leaves for rounding when it shrinks
    val limit = width * 0.98f / (MIN_MONOSPACE_SCALE * widthPerSp)
    return if (limit < MIN_FONT_SIZE_SP) MAX_FONT_SIZE_SP else minOf(limit, MAX_FONT_SIZE_SP)
}
