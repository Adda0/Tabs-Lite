package com.gbros.tabslite.data.tab

import kotlin.test.Test
import kotlin.test.assertEquals

class ChordProTest {
    @Test
    fun inlineBracketedChordsBecomeChordTags() {
        val song = convertChordPro("[Am]Hello [C]world")
        assertEquals("[tab]{ch:Am}Hello {ch:C}world[/tab]", song.content)
    }

    @Test
    fun metadataDirectivesAreReadButNotShown() {
        val song = convertChordPro(
            "{title: Song}\n{artist: Someone}\n{key: G}\n{capo: 2}\n{tempo: 120}\n[Am]Hello"
        )
        assertEquals("Song", song.title)
        assertEquals("Someone", song.artist)
        assertEquals("G", song.key)
        assertEquals(2, song.capo)
        assertEquals("120 BPM", song.tempo)
        assertEquals("[tab]{ch:Am}Hello[/tab]", song.content)
    }

    @Test
    fun shortDirectiveNamesAndTimeAreRead() {
        val song = convertChordPro("{t: Song}\n{st: Someone}\n{time: 3/4}\nHello")
        assertEquals("Song", song.title)
        assertEquals("Someone", song.artist)
        assertEquals("3/4", song.tempo)
        assertEquals("Hello", song.content)
    }

    @Test
    fun verseOpensANumberedSection() {
        val song = convertChordPro("{start_of_verse: 1}\n[Am]Hello\n{end_of_verse}")
        assertEquals("[tab]1. {ch:Am}Hello[/tab]", song.content)
    }

    @Test
    fun chorusAndBridgeOpenTheirOwnSections() {
        val song = convertChordPro(
            "{start_of_chorus}\n[G]La la\n{end_of_chorus}\n{start_of_bridge}\n[D]Bridge\n{end_of_bridge}"
        )
        assertEquals("[tab]R: {ch:G}La la[/tab]\n[tab]B: {ch:D}Bridge[/tab]", song.content)
    }

    @Test
    fun namedSectionsKeepTheirNameWithAColon() {
        val song = convertChordPro("{soc: Refrain}\n[Am]Hello\n{eoc}")
        assertEquals("[tab]Refrain: {ch:Am}Hello[/tab]", song.content)
    }

    @Test
    fun commentsBecomePlainTextLines() {
        val song = convertChordPro("{comment: Slowly}")
        assertEquals("Slowly", song.content)
    }

    @Test
    fun tabSectionsAreKeptVerbatim() {
        val song = convertChordPro("{start_of_tab}\nE|--[Am]--|\n{end_of_tab}")
        assertEquals("E|--[Am]--|", song.content)
    }

    @Test
    fun bracketedNotationStaysPlainTextAndUnusuallySpelledChordsAreStillTagged() {
        val song = convertChordPro("[x2] [|] [Cmi#]")
        assertEquals("x2 | {ch:Cmi#}", song.content)
    }

    @Test
    fun unknownDirectivesStayAsText() {
        assertEquals("{weird: thing}", convertChordPro("{weird: thing}").content)
    }
}
