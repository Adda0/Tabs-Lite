package com.gbros.tabslite.data.tab

import kotlin.test.assertEquals
import kotlin.test.Test

class SongSectionsTest {
    private fun song(vararg lines: String) = lines.joinToString("\n")

    private fun displayed(content: String, hints: Boolean, expand: Boolean = true) =
        displayedContent(content, expandReferences = expand, chordHints = hints)

    private val verseAndChorus = song(
        "[tab]1. {ch:G}Verse line[/tab]",
        "",
        "[tab]R: {ch:C}Chorus one[/tab]",
        "[tab]{ch:D}Chorus two[/tab]",
        "",
    )

    @Test
    fun lyricsOnlyDropsNotationShownWithTheChords() {
        assertEquals("abcd", lyricsOnly("[tab]{ch:G}ab{nt:-\\}]}cd[/tab]"))
    }

    // region expandSectionReferences

    @Test
    fun bareLabelRepeatsTheFirstSectionOfItsKindWithItsChords() {
        assertEquals(
            verseAndChorus + "\n" + song("[tab]R: {ch:C}Chorus one[/tab]", "[tab]{ch:D}Chorus two[/tab]"),
            expandSectionReferences(verseAndChorus + "\nR:")
        )
    }

    @Test
    fun repeatedSectionWithoutChordsKeepsNoChordRows() {
        assertEquals(
            verseAndChorus + "\n" + song("R: Chorus one", "Chorus two"),
            expandSectionReferences(verseAndChorus + "\nR:", includeChords = false)
        )
    }

    @Test
    fun labelWithRepeatCountStaysAndTheCopyFollowsWithItsLabelBlanked() {
        assertEquals(
            verseAndChorus + "\n" + song("R: 2x", "[tab]   {ch:C}Chorus one[/tab]", "[tab]{ch:D}Chorus two[/tab]"),
            expandSectionReferences(verseAndChorus + "\nR: 2x")
        )
        assertEquals(
            verseAndChorus + "\n" + song("R: 2x", "   Chorus one", "Chorus two"),
            expandSectionReferences(verseAndChorus + "\nR: 2x", includeChords = false)
        )
    }

    @Test
    fun refLabelWithParenthesisedCountRepeatsTheChorus() {
        assertEquals(
            verseAndChorus + "\n" + song("Ref: (3×)", "[tab]   {ch:C}Chorus one[/tab]", "[tab]{ch:D}Chorus two[/tab]"),
            expandSectionReferences(verseAndChorus + "\nRef: (3×)")
        )
    }

    @Test
    fun labelWithLyricsOfItsOwnIsNotARepeat() {
        val content = verseAndChorus + "\n[tab]R: New words[/tab]"
        assertEquals(content, expandSectionReferences(content))
    }

    @Test
    fun bareLabelWithoutAnEarlierSectionOfItsKindStaysAsWritten() {
        val content = verseAndChorus + "\nB:"
        assertEquals(content, expandSectionReferences(content))
    }

    @Test
    fun referencesInsideAMultilineTabKeepItsOriginalChordsAboveTheLyrics() {
        val content = "[tab]R: {ch:C}Chorus one\n{ch:D}Chorus two\n\nR:[/tab]"
        val shown = TabContent(displayed(content, hints = false)).contentBlocks
        assertEquals(listOf(true, false), shown.map { it.tab })
        assertEquals(listOf("C", "D"), shown.first().content.chords.map { it.chord })
        assertEquals("R: Chorus one\nChorus two", shown.last().content.text)
    }

    @Test
    fun hintsFromAMultilineTabStayAboveEveryCopiedLine() {
        val content = "[tab]1. {ch:C}First line\n{ch:D}Second line[/tab]\n\n2. Third line\nFourth line"
        val shown = TabContent(displayed(content, hints = true)).contentBlocks
        val copied = shown.last()
        assertEquals(true, copied.tab)
        assertEquals(listOf("C", "D"), copied.content.chords.filter { it.hint }.map { it.chord })
    }

    // endregion

    // region addChordHints

    @Test
    fun laterVerseWithoutChordsGetsTheFirstVersesChordsLineByLineAsHints() {
        val content = song(
            "[tab]1. {ch:G}Hello {ch:C}world[/tab]",
            "[tab]{ch:D}Second line[/tab]",
            "",
            "[tab]2. Goodbye moon[/tab]",
            "[tab]Other line[/tab]",
        )
        assertEquals(
            song(
                "[tab]1. {ch:G}Hello {ch:C}world[/tab]",
                "[tab]{ch:D}Second line[/tab]",
                "",
                "[tab]2. {ch~:G}Goodby{ch~:C}e moon[/tab]",
                "[tab]{ch~:D}Other line[/tab]",
            ),
            addChordHints(content)
        )
    }

    @Test
    fun versesWithoutChordsFallBackToTheChorus() {
        val content = song(
            "[tab]1. Verse words here[/tab]",
            "",
            "[tab]R: {ch:Am}Chorus {ch:E}line[/tab]",
        )
        assertEquals(
            song(
                "[tab]1. {ch~:Am}Verse w{ch~:E}ords here[/tab]",
                "",
                "[tab]R: {ch:Am}Chorus {ch:E}line[/tab]",
            ),
            addChordHints(content)
        )
    }

    @Test
    fun chorusWithoutChordsFallsBackToTheVerse() {
        val content = song(
            "[tab]1. {ch:G}Verse {ch:D}line[/tab]",
            "",
            "[tab]R: Chorus words[/tab]",
        )
        assertEquals(
            song(
                "[tab]1. {ch:G}Verse {ch:D}line[/tab]",
                "",
                "[tab]R: {ch~:G}Chorus{ch~:D} words[/tab]",
            ),
            addChordHints(content)
        )
    }

    @Test
    fun firstChordedVerseCountsEvenWhenItComesLater() {
        val content = song(
            "[tab]1. First verse[/tab]",
            "",
            "[tab]2. {ch:G}Second {ch:D}verse[/tab]",
        )
        assertEquals(
            song(
                "[tab]1. {ch~:G}First v{ch~:D}erse[/tab]",
                "",
                "[tab]2. {ch:G}Second {ch:D}verse[/tab]",
            ),
            addChordHints(content)
        )
    }

    @Test
    fun hintsFillLinesWithoutChordsAndKeepTheChordsWrittenOnOthers() {
        val content = song(
            "[tab]1. {ch:G}Aaaa[/tab]",
            "[tab]{ch:C}Bbbb[/tab]",
            "",
            "[tab]2. Cccc[/tab]",
            "[tab]{ch:Em}Dddd[/tab]",
        )
        assertEquals(
            song(
                "[tab]1. {ch:G}Aaaa[/tab]",
                "[tab]{ch:C}Bbbb[/tab]",
                "",
                "[tab]2. {ch~:G}Cccc[/tab]",
                "[tab]{ch:Em}Dddd[/tab]",
            ),
            addChordHints(content)
        )
    }

    @Test
    fun hintsSkipBracedInstructionLinesAndStayAligned() {
        val content = song(
            "[tab]1. {ch:G}One[/tab]",
            "{strum down}",
            "[tab]{ch:C}Two[/tab]",
            "",
            "[tab]2. Uno[/tab]",
            "{strum down}",
            "[tab]Dos[/tab]",
        )
        assertEquals(
            song(
                "[tab]1. {ch:G}One[/tab]",
                "{strum down}",
                "[tab]{ch:C}Two[/tab]",
                "",
                "[tab]2. {ch~:G}Uno[/tab]",
                "{strum down}",
                "[tab]{ch~:C}Dos[/tab]",
            ),
            addChordHints(content)
        )
    }

    @Test
    fun sectionWithChordsAboveItsLyricsIsLeftAsWritten() {
        val content = song(
            "[tab]R: {ch:G}Chorus {ch:D}one[/tab]",
            "",
            "R: {ch:G} {ch:D}",
            "[tab]Chorus words[/tab]",
        )
        assertEquals(content, addChordHints(content))
    }

    @Test
    fun laterBareLabelRepeatsTheSectionWithItsChordsWhenHintsAreOn() {
        assertEquals(
            verseAndChorus + "\n" + song("[tab]R: {ch:C}Chorus one[/tab]", "[tab]{ch:D}Chorus two[/tab]"),
            displayed(verseAndChorus + "\nR:", hints = true)
        )
    }

    @Test
    fun laterBareLabelRepeatsOnlyTheLyricsWhenHintsAreOff() {
        assertEquals(
            verseAndChorus + "\n" + song("R: Chorus one", "Chorus two"),
            displayed(verseAndChorus + "\nR:", hints = false)
        )
    }

    // endregion

    // region continueChords

    @Test
    fun ellipsisGivesTheLinesBelowTheChordsOfTheBlockStartingWithThatChordOverAgain() {
        val content = song(
            "[tab]1. {ch:C}Line one {ch:G}here[/tab]",
            "[tab]{ch:Am}Line two {ch:F}there[/tab]",
            "",
            "2. {ch:C} ...",
            "Third line words",
            "Fourth line words",
            "Fifth line words",
            "",
        )
        assertEquals(
            song(
                "[tab]1. {ch:C}Line one {ch:G}here[/tab]",
                "[tab]{ch:Am}Line two {ch:F}there[/tab]",
                "",
                "2.",
                "[tab]Thi{ch~:C}rd line w{ch~:G}ords[/tab]",
                "[tab]{ch~:Am}Fourth li{ch~:F}ne words[/tab]",
                "[tab]Fif{ch~:C}th line w{ch~:G}ords[/tab]",
                "",
            ),
            continueChords(content)
        )
    }

    @Test
    fun ellipsisUsesTheNearestEarlierBlockStartingWithItsChord() {
        val content = song(
            "[tab]1. {ch:C}Aaaa {ch:G}bbbb[/tab]",
            "",
            "[tab]2. {ch:C}Cccc {ch:F}dddd[/tab]",
            "",
            "[tab]3. {ch:G}Gggg[/tab]",
            "",
            "{ch:C}…",
            "Eeee ffff",
        )
        assertEquals(
            song(
                "[tab]1. {ch:C}Aaaa {ch:G}bbbb[/tab]",
                "",
                "[tab]2. {ch:C}Cccc {ch:F}dddd[/tab]",
                "",
                "[tab]3. {ch:G}Gggg[/tab]",
                "",
                "[tab]Eee{ch~:C}e fff{ch~:F}f[/tab]",
            ),
            continueChords(content)
        )
    }

    @Test
    fun ellipsisKeepsLinesWithTheirOwnChordsAndStopsAtTheNextLabel() {
        val content = song(
            "[tab]1. {ch:C}Aaaa[/tab]",
            "[tab]{ch:D}Bbbb[/tab]",
            "",
            "{ch:C}...",
            "Cccc",
            "[tab]{ch:E}Dddd[/tab]",
            "Eeee",
            "R: Ffff",
        )
        assertEquals(
            song(
                "[tab]1. {ch:C}Aaaa[/tab]",
                "[tab]{ch:D}Bbbb[/tab]",
                "",
                "[tab]Ccc{ch~:C}c[/tab]",
                "[tab]{ch:E}Dddd[/tab]",
                "[tab]Eee{ch~:C}e[/tab]",
                "R: Ffff",
            ),
            continueChords(content)
        )
    }

    @Test
    fun ellipsisWithoutAnEarlierBlockStartingWithItsChordStays() {
        val content = song(
            "[tab]1. {ch:C}Aaaa[/tab]",
            "",
            "{ch:D} ...",
            "Bbbb",
        )
        assertEquals(content, continueChords(content))
    }

    @Test
    fun repeatedSectionCarriesTheChordsItsEllipsisContinued() {
        val content = song(
            "[tab]1. {ch:C}Verse {ch:G}one[/tab]",
            "",
            "R: {ch:C} ...",
            "Chorus words",
            "",
            "R:",
        )
        assertEquals(
            song(
                "[tab]1. {ch:C}Verse {ch:G}one[/tab]",
                "",
                "R:",
                "[tab]Cho{ch~:C}rus wo{ch~:G}rds[/tab]",
                "",
                "R:",
                "[tab]Cho{ch~:C}rus wo{ch~:G}rds[/tab]",
            ),
            displayed(content, hints = true)
        )
    }

    // endregion

    // region dropRepeatedChords

    @Test
    fun laterVerseWithTheSameChordsShowsJustItsLyrics() {
        val content = song(
            "[tab]1. {ch:G}Hello {ch:C}world[/tab]",
            "",
            "[tab]2. {ch:G}Goodbye {ch:C}moon[/tab]",
        )
        assertEquals(
            song(
                "[tab]1. {ch:G}Hello {ch:C}world[/tab]",
                "",
                "2. Goodbye moon",
            ),
            dropRepeatedChords(content)
        )
    }

    @Test
    fun differingChordsAreKeptAndBecomeTheNewReference() {
        val content = song(
            "[tab]1. {ch:G}One {ch:C}a[/tab]",
            "",
            "[tab]2. {ch:A}Two {ch:D}b[/tab]",
            "",
            "[tab]3. {ch:A}Three {ch:D}c[/tab]",
            "",
            "[tab]4. {ch:G}Four {ch:C}d[/tab]",
        )
        assertEquals(
            song(
                "[tab]1. {ch:G}One {ch:C}a[/tab]",
                "",
                "[tab]2. {ch:A}Two {ch:D}b[/tab]",
                "",
                "3. Three c",
                "",
                "[tab]4. {ch:G}Four {ch:C}d[/tab]",
            ),
            dropRepeatedChords(content)
        )
    }

    @Test
    fun anAddedChordKeepsTheWholeSectionsChords() {
        val addedLine = song(
            "[tab]1. {ch:G}One {ch:C}a[/tab]",
            "",
            "[tab]2. {ch:G}Two {ch:C}b[/tab]",
            "[tab]{ch:D}Extra line[/tab]",
        )
        assertEquals(addedLine, dropRepeatedChords(addedLine))
        val addedChord = song(
            "[tab]1. {ch:G}One {ch:C}a[/tab]",
            "",
            "[tab]2. {ch:G}Two {ch:C}b {ch:D}c[/tab]",
        )
        assertEquals(addedChord, dropRepeatedChords(addedChord))
    }

    @Test
    fun aChorusIsNotComparedWithTheVerse() {
        val content = song(
            "[tab]1. {ch:G}One {ch:C}a[/tab]",
            "",
            "[tab]R: {ch:G}Two {ch:C}b[/tab]",
        )
        assertEquals(content, dropRepeatedChords(content))
    }

    // endregion

    // region view modes

    @Test
    fun lyricsOnlyTakesChordsOutAndDropsChordOnlyLines() {
        val content = song(
            "[tab]1. {ch:G}Hello {ch:C}world[/tab]",
            "{ch:C} {ch:D}",
            "",
            "[tab]R: {ch:F}Chorus[/tab]",
        )
        assertEquals(song("1. Hello world", "", "R: Chorus"), lyricsOnly(content))
    }

    @Test
    fun lyricsOnlyLeavesNoGapWhereAChordLineWasDropped() {
        assertEquals("1. Words", lyricsOnly(song("{ch:G} {ch:C}", "", "1. Words")))
        assertEquals(song("A", "", "B"), lyricsOnly(song("A", "", "{ch:G}", "", "B")))
    }

    @Test
    fun chordMapShowsEachSectionsLabelAndChordsWithLinesSplitByBars() {
        val content = song(
            "[tab]1. {ch:G}Hello {ch:G}big {ch:C}world[/tab]",
            "[tab]{ch:D}Second[/tab]",
            "",
            "[tab]R: {ch:C}Chorus[/tab]",
            "",
            "Just text",
        )
        assertEquals(song("1. {ch:G} {ch:C} | {ch:D}", "R: {ch:C}"), chordMap(content))
    }

    @Test
    fun viewModesShowTheSongAsTheirFunctionsDo() {
        assertEquals(verseAndChorus, TabViewMode.Normal.apply(verseAndChorus))
        assertEquals(lyricsOnly(verseAndChorus), TabViewMode.LyricsOnly.apply(verseAndChorus))
        assertEquals(chordMap(verseAndChorus), TabViewMode.ChordMap.apply(verseAndChorus))
    }

    // endregion
}
