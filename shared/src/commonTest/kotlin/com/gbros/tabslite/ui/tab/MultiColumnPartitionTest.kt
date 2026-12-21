package com.gbros.tabslite.ui.tab

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** A block is a list of lyric lines of 1 unit each; a column holds [columnHeight] of them */
class MultiColumnPartitionTest {
    private val columnHeight = 6

    /** Blocks as `"line\nline"` strings, split only at their line breaks, like TabContentBlock.content */
    private fun partitionText(blocks: List<String>, columnCount: Int): MultiColumnPartition<String> =
        partitionMultiColumn(
            blocks = blocks,
            columnCount = columnCount,
            columnHeight = columnHeight,
            heightOf = { it.count { c -> c == '\n' } + 1 },
            lineEnds = { it.indices.filter { i -> it[i] == '\n' } },
            splitAt = { block, end -> block.substring(0, end) to block.substring(end + 1) }
        )

    @Test
    fun columnsFillToTheVisibleHeightBeforeTheNextOneStarts() {
        val result = partitionText(listOf("1\n2\n3", "4\n5\n6", "7", "8\n9", "10"), columnCount = 3)
        assertEquals(listOf(listOf("1\n2\n3", "4\n5\n6"), listOf("7", "8\n9", "10"), emptyList()), result.columns)
        assertEquals(10, result.fixedColumnsHeight)
    }

    @Test
    fun theLastColumnTakesWhatDoesNotFitAndOverflowsIfNeeded() {
        val result = partitionText(listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "10"), columnCount = 2)
        assertEquals(6, result.columns.first().size)
        assertEquals(listOf("7", "8", "9", "10"), result.columns.last())
        assertEquals(6, result.fixedColumnsHeight)
    }

    @Test
    fun aBlockTooTallForTheRestOfAColumnIsSplitAtItsLastLineThatFits() {
        val result = partitionText(listOf("a\nb\nc\nd", "z"), columnCount = 2)
        assertEquals(listOf(listOf("a\nb\nc\nd", "z"), emptyList()), result.columns)
        val split = partitionText(listOf("a\nb", "c\nd\ne\nf\ng\nh", "z"), columnCount = 2)
        assertEquals(listOf(listOf("a\nb", "c\nd\ne\nf"), listOf("g\nh", "z")), split.columns)
        assertEquals(6, split.fixedColumnsHeight)
    }

    @Test
    fun aBlockTooTallForTheWholeColumnIsSplitThereToo() {
        val result = partitionText(listOf("1\n2\n3\n4\n5\n6\n7", "z"), columnCount = 2)
        assertEquals(listOf("1\n2\n3\n4\n5\n6"), result.columns.first())
        assertEquals(listOf("7", "z"), result.columns.last())
        assertEquals(columnHeight, result.fixedColumnsHeight)
    }

    @Test
    fun moreThanTwoColumnsLeaveTheLastOneScrolling() {
        val lines = (1..15).map { it.toString() }
        val result = partitionText(lines, columnCount = 4)
        assertEquals(listOf(6, 6, 3, 0), result.columns.map { it.size })
        assertEquals(15, result.fixedColumnsHeight)
    }

    @Test
    fun noBlockIsLostOrDuplicatedAcrossSplits() {
        val lines = (1..20).map { it.toString() }
        for (height in 1..4) {
            val blocks = lines.chunked(height).map { it.joinToString("\n") }
            val result = partitionText(blocks, columnCount = 3)
            assertEquals(lines, result.columns.flatten().flatMap { it.split("\n") })
        }
    }

    @Test
    fun fewerBlocksThanColumnsLeaveTheExtraColumnsEmpty() {
        val result = partitionText(listOf("a"), columnCount = 3)
        assertEquals(listOf(listOf("a"), emptyList(), emptyList()), result.columns)
        assertEquals(1, result.fixedColumnsHeight)
    }

    @Test
    fun aSingleColumnNeedsNoPartition() {
        assertFailsWith<IllegalArgumentException> { partitionText(listOf("a"), columnCount = 1) }
    }
}
