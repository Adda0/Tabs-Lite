package com.gbros.tabslite.ui.tab

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.gbros.tabslite.data.FontStyle
import com.gbros.tabslite.data.chord.ChordNotation
import com.gbros.tabslite.data.tab.TabContentBlock
import com.gbros.tabslite.data.tab.TabText
import java.util.IdentityHashMap

internal class MultiColumnAutoscroll {
    var fixedColumnsHeight = 0
    var fixedColumnsProgress = 0f
}

internal data class ColumnBlock(val index: Int, val block: TabContentBlock, val offset: Int = 0) {
    fun splitAt(end: Int): Pair<ColumnBlock, ColumnBlock> {
        val content = block.content
        val next = end + if (content.text.startsWith("\r\n", end)) 2 else 1
        return copy(block = block.copy(content = content.slice(0, end))) to
            copy(block = block.copy(content = content.slice(next, content.length), spaceBefore = false), offset = offset + next)
    }
}

internal fun List<TabContentBlock>.toColumnBlocks(): List<ColumnBlock> = mapIndexed { index, block -> ColumnBlock(index, block) }

/** The space between columns of a [maxWidth] split into [columnCount] */
internal fun Density.columnGap(maxWidth: Int, columnCount: Int): Int = minOf(8.dp.roundToPx(), (maxWidth / columnCount) / 4)

/** Splits [blocks] into [columnCount] columns of [height], as [MultiColumnTabContent] shows them */
internal fun partitionTabColumns(blocks: List<ColumnBlock>, columnCount: Int, height: Int, heightOf: (ColumnBlock) -> Int) =
    partitionMultiColumn(
        blocks = blocks,
        columnCount = columnCount,
        columnHeight = height,
        heightOf = heightOf,
        lineEnds = { entry ->
            val text = entry.block.content.text
            text.indices.filter { text[it] == '\n' }.map { if (it > 0 && text[it - 1] == '\r') it - 1 else it }
        },
        splitAt = ColumnBlock::splitAt,
    )

private fun TabText.slice(from: Int, to: Int): TabText = TabText(
    text = text.substring(from, to),
    chords = chordsOverlapping(from, to).map { span -> span.copy(start = span.start.coerceIn(from, to) - from, end = span.end.coerceIn(from, to) - from) },
    links = links.mapNotNull { span ->
        if (span.start >= to || span.end <= from) null else span.copy(start = maxOf(span.start, from) - from, end = minOf(span.end, to) - from)
    },
    marks = marks.mapNotNull { span ->
        if (span.start >= to || span.end <= from) null else span.copy(start = maxOf(span.start, from) - from, end = minOf(span.end, to) - from)
    },
)

@Composable
internal fun MultiColumnTabContent(
    blocks: List<TabContentBlock>,
    columnCount: Int,
    fontSizeSp: Float,
    fontStyle: FontStyle,
    notation: ChordNotation,
    lastColumnScrollState: ScrollState,
    autoscroll: MultiColumnAutoscroll,
    onChordClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    currentBlockIndex: Int? = null,
    currentChordOffset: Int? = null,
    onTextTap: ((blockIndex: Int, charOffset: Int) -> Unit)? = null,
) {
    val indexed = remember(blocks) { blocks.toColumnBlocks() }
    val activeBlock by rememberUpdatedState(currentBlockIndex)
    val activeOffset by rememberUpdatedState(currentChordOffset)
    val textTap by rememberUpdatedState(onTextTap)
    val chordClick by rememberUpdatedState(onChordClick)
    SubcomposeLayout(modifier.clipToBounds()) { constraints ->
        val gap = columnGap(constraints.maxWidth, columnCount)
        val contentWidth = constraints.maxWidth - gap * (columnCount - 1)
        val width = contentWidth / columnCount
        val fullHeight = constraints.maxHeight
        var measureIndex = 0
        // whole blocks are measured once, though both heights may be tried
        val heights = IdentityHashMap<ColumnBlock, Int>()
        fun heightOf(entry: ColumnBlock): Int = heights.getOrPut(entry) {
            subcompose("measure-${measureIndex++}") {
                TabContentBlockView(block = entry.block, fontSizeSp = fontSizeSp, fontStyle = fontStyle, notation = notation, onChordClick = {})
            }.single().measure(Constraints(maxWidth = width)).height
        }
        // only as tall as the room below the header ([Constraints.minHeight]) when the whole song fits there
        val short = constraints.minHeight
        val compact = if (short in 1 until fullHeight) {
            partitionTabColumns(indexed, columnCount, short, ::heightOf).takeIf { it.columns.last().sumOf(::heightOf) <= short }
        } else null
        val height = if (compact != null) short else fullHeight
        val partition = compact ?: partitionTabColumns(indexed, columnCount, height, ::heightOf)
        autoscroll.fixedColumnsHeight = partition.fixedColumnsHeight
        val columns = partition.columns.mapIndexed { index, entries ->
            val last = index == columnCount - 1
            val columnWidth = if (last) contentWidth - width * index else width
            subcompose(index) {
                Column(if (last) Modifier.verticalScroll(lastColumnScrollState) else Modifier) {
                    entries.forEach { entry ->
                        val highlighted = if (activeBlock == entry.index) activeOffset?.minus(entry.offset)?.takeIf {
                            entry.block.content.chords.any { chord -> chord.start == it }
                        } else null
                        val requester = remember { BringIntoViewRequester() }
                        if (highlighted != null) {
                            LaunchedEffect(entry.index, entry.offset, highlighted) { requester.bringIntoView() }
                        }
                        TabContentBlockView(
                            modifier = Modifier.bringIntoViewRequester(requester),
                            block = entry.block,
                            fontSizeSp = fontSizeSp,
                            fontStyle = fontStyle,
                            notation = notation,
                            highlightedChordOffset = highlighted,
                            onTextTap = textTap?.let { tap -> { offset -> tap(entry.index, entry.offset + offset) } },
                            onChordClick = { chordClick(it) },
                        )
                    }
                }
            }.single().measure(Constraints.fixed(columnWidth, height))
        }
        layout(constraints.maxWidth, height) {
            var x = 0
            columns.forEach {
                it.placeRelative(x, 0)
                x += it.width + gap
            }
        }
    }
}
