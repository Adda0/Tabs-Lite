package com.gbros.tabslite.data.tab

import kotlin.test.Test
import kotlin.test.assertEquals

class RhythmRowsTest {
    @Test
    fun parsesBeatCellsAndStrumsWithoutTrailingNotes() {
        assertEquals(
            listOf(
                RhythmRow("", listOf(listOf("1", "&"), listOf("2", "&"))),
                RhythmRow("Verse: 3", listOf(listOf("D", "-"), listOf("vvv", "u"))),
                RhythmRow("Bridge: 9", emptyList()),
            ),
            parseRhythmRows("| 1 & | 2 &\n\nVerse: 3 | D - | vvv u (softly)\nBridge: 9"),
        )
    }
}
