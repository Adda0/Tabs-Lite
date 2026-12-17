package com.gbros.tabslite.data.tab

import kotlin.test.Test
import kotlin.test.assertEquals

class ChordMarkupTest {
    @Test
    fun bracedChordsWrittenBackToBackAreEachAChord() {
        assertEquals("{ch:[{G}}{ch:{C}]} {ch:D}", convertBareChordLines("[{G}{C}] D"))
    }

    @Test
    fun restWrittenAgainstAChordStaysNotation() {
        assertEquals("({ch:F}- {ch:G}- {ch:D)}", convertBareChordLines("(F- G- D)"))
    }

    @Test
    fun braceGroupSpanningTokensKeepsItsBracesAndColumns() {
        assertEquals("[{{ch:Am} - {ch:G}}]", convertBareChordLines("[{Am - G}]"))
    }

    @Test
    fun wholeLineBraceGroupOfBeatsIsAStrumPattern() {
        assertEquals("{D---}", convertBareChordLines("{D---}"))
    }

    @Test
    fun chordLineWithRestsFloatsAboveTheLyricsWithItsNotation() {
        val merged = convertChordSheet("G   [D - {-}]\nabcdefghijklmn")
        assertEquals("[tab]{ch:G}abcd{ch:[D}efg{nt:-}hi{nt:\\{-\\}]}jklmn[/tab]", merged)
        assertEquals("abcdefghijklmn", stripChordMarkup(merged))
        assertEquals("G   [D - {-}]\nabcdefghijklmn", toChordSheet(merged))
    }

    @Test
    fun chordLineWithEllipsisStaysALineOfItsOwn() {
        assertEquals("{ch:G} {ch:G} ...\nla la", convertChordSheet("G G ...\nla la"))
    }

    @Test
    fun bracedChordsWrittenBackToBackAreWrittenBackTouching() {
        val sheet = "   [A A]      [{G}{C}] [G       D]      G\nThere was al-ways love in Daddy's hands"
        assertEquals(sheet, toChordSheet(convertChordSheet(sheet)))
    }

    @Test
    fun tabStaffLineIsNoChordLine() {
        assertEquals("E-------------------", convertBareChordLines("E-------------------"))
    }

    @Test
    fun notationMarkTextIsUnescaped() {
        assertEquals("{-}]", notationMarkText("\\{-\\}]"))
    }

    @Test
    fun chordLineAboveLyricsIsMergedByColumn() {
        val merged = convertChordSheet("C       G\nHello there world")
        assertEquals("[tab]{ch:C}Hello th{ch:G}ere world[/tab]", merged)
        assertEquals("Hello there world", stripChordMarkup(merged))
        assertEquals("C       G\nHello there world", toChordSheet(merged))
    }

    @Test
    fun chordsPastTheEndOfTheLyricLineKeepTheirSpacing() {
        val merged = convertChordSheet("Em Em\nhi")
        assertEquals("[tab]{ch:Em}hi {ch:Em}[/tab]", merged)
        assertEquals("hi ", stripChordMarkup(merged))
        assertEquals("Em Em\nhi", toChordSheet(merged))
    }

    @Test
    fun aLineMarkedForcedIsAlwaysReadAsChords() {
        // x and y are no chord names; only the markers make this a chord line
        assertEquals("{ch:x} {ch:y}", convertBareChordLines("^x y"))
        assertEquals("{ch:x} {ch:y}", convertBareChordLines("x y$"))
        assertEquals("{ch:x} {ch:y}", convertBareChordLines("^x y$"))
        assertEquals("x y", convertBareChordLines("x y"))
    }

    @Test
    fun forcedChordLineIsMergedIntoTheLyricsBelow() {
        assertEquals("[tab]{ch:x}la{ch:y} la la[/tab]", convertChordSheet("x y$\nla la la"))
    }

    @Test
    fun forcedChordLineRoundTripsWithItsMarker() {
        assertEquals("x y $\nla la la", toChordSheet(convertChordSheet("x y$\nla la la")))
    }

    @Test
    fun chordsWithNotationOfTheirOwnAreTaggedAsWritten() {
        assertEquals("{ch:(D)}  {ch:[Am]}  {ch:(\\Dm(7))}", convertBareChordLines("(D)  [Am]  (\\Dm(7))"))
    }

    @Test
    fun czechAndGermanChordNamesAreRecognized() {
        assertEquals("{ch:Hmi}  {ch:H7}  {ch:C}", convertBareChordLines("Hmi  H7  C"))
    }

    @Test
    fun chordsWithATrailingPlusAreRecognized() {
        assertEquals("{ch:Am7+}  {ch:A5+}", convertBareChordLines("Am7+  A5+"))
        assertEquals("[tab]{ch:Am7+}la la {ch:A5+}la[/tab]", convertChordSheet("Am7+  A5+\nla la la"))
    }

    @Test
    fun loneBackslashBetweenChordRunsStaysAChordLine() {
        assertEquals("{ch:(C} {ch:C} {ch:C)} \\ {ch:(D} {ch:D} {ch:D)}", convertBareChordLines("(C C C) \\ (D D D)"))
        val merged = convertChordSheet("(C C C) \\ (D D D)\nla la la la la la la")
        assertEquals("(C C C) \\ (D D D)\nla la la la la la la", toChordSheet(merged))
        assertEquals("la la la la la la la", stripChordMarkup(merged))
    }

    @Test
    fun alternativeChordsAreTaggedAsTheTwoChordsTheyName() {
        assertEquals("{ch:Dm}{ch:(\\F)}  {ch:G}{ch:\\E}", convertBareChordLines("Dm(\\F)  G\\E"))
        assertEquals("{ch:Dm}{ch:(/F)}", convertBareChordLines("Dm(/F)"))
    }

    @Test
    fun plainSlashStaysTheBassNoteOfASlashChord() {
        assertEquals("{ch:D/F#}", convertBareChordLines("D/F#"))
        assertEquals("{ch:C} {ch:D/F#} {ch:G/B}", convertBareChordLines("C D/F# G/B"))
    }

    @Test
    fun tokenOpeningWithSlashIsAnAlternativeToTheChordBeforeIt() {
        assertEquals("{ch:D} {ch:(/C)}", convertBareChordLines("D (/C)"))
        assertEquals("[tab]{ch:D}la{ch:(/C)} la la[/tab]", convertChordSheet("D (/C)\nla la la"))
    }

    @Test
    fun barLinesAndRepeatCountsStayPlainNotation() {
        assertEquals("[: {ch:Em} {ch:D} :] 3x", convertBareChordLines("[: Em D :] 3x"))
        assertEquals("|: {ch:Em} {ch:D} :| 2x", convertBareChordLines("|: Em D :| 2x"))
        assertEquals("{ch:G} | {ch:Em} {ch:D} :]", convertBareChordLines("G | Em D :]"))
    }

    @Test
    fun repeatBracketsAndCountsFloatAboveTheLyrics() {
        val merged = convertChordSheet("[: Em D :] 3x\nla la la la la la")
        assertEquals("[tab]{nt:[:}la {ch:Em}la {ch:D}la{nt::]} la{nt:3x} la la[/tab]", merged)
        assertEquals("[: Em D :] 3x\nla la la la la la", toChordSheet(merged))
    }

    @Test
    fun angleBracketsGroupingChordsAreKept() {
        assertEquals("{ch:<C} {ch:Cmaj7>}", convertBareChordLines("<C Cmaj7>"))
    }

    @Test
    fun trailingAsideForAnotherSectionHasItsChordsTagged() {
        assertEquals("{ch:G} {ch:D} {ch:A} {ch:D} (R: + {ch:D})", convertBareChordLines("G D A D (R: + D)"))
    }

    @Test
    fun trailingAsideIsMovedBehindTheLyricsWhenMerged() {
        val merged = convertChordSheet("G D A D (R: + D)\nla la la la la la la")
        assertEquals("[tab]{ch:G}la{ch:D} l{ch:A}a {ch:D}la la la la la  (R: + {ch:D})[/tab]", merged)
    }

    @Test
    fun dashesOnAChordLineCountAsRests() {
        assertEquals("{ch:[Am} - -]", convertBareChordLines("[Am - -]"))
        assertEquals("{ch:[Am} – –]", convertBareChordLines("[Am – –]"))
        assertEquals("{ch:[Am} — —]", convertBareChordLines("[Am — —]"))
    }

    @Test
    fun restsRoundTripWithTheirBrackets() {
        assertEquals("[Am - -]\nla la la la", toChordSheet(convertChordSheet("[Am - -]\nla la la la")))
    }

    @Test
    fun oneBracedGroupOfBeatsIsAStrumPattern() {
        assertEquals("{D – D –}", convertBareChordLines("{D – D –}"))
        assertEquals("{D - - -}", convertBareChordLines("{D - - -}"))
    }

    @Test
    fun twoBracketedGroupsBackToBackAreReadAsChords() {
        assertEquals("{ch:[Em} {ch:D]}{ch:[G} {ch:C]}", convertBareChordLines("[Em D][G C]"))
    }

    @Test
    fun ellipsisContinuationTagsItsChordsAndKeepsItsOwnLine() {
        assertEquals("{ch:D} ...", convertBareChordLines("D ..."))
        assertEquals("{ch:G}...", convertBareChordLines("G..."))
        assertEquals("{ch:D} ...\nla la la", convertChordSheet("D ...\nla la la"))
        assertEquals("D ...\nla la la", toChordSheet(convertChordSheet("D ...\nla la la")))
    }

    @Test
    fun hummingIsNoChord() {
        assertEquals("Hmm...", convertBareChordLines("Hmm..."))
        assertEquals("Hmm", convertBareChordLines("Hmm"))
        assertEquals("Hmm la la", convertBareChordLines("Hmm la la"))
    }

    @Test
    fun sectionLabelledChordLinesAreReadAsChords() {
        assertEquals("I: {ch:Em} {ch:Em} {ch:Em} {ch:Em}", convertBareChordLines("I: Em Em Em Em"))
        assertEquals("B: {ch:G} {ch:C}", convertBareChordLines("B: G C"))
        assertEquals("O: {ch:D}", convertBareChordLines("O: D"))
        assertEquals("R2: {ch:G} 8x", convertBareChordLines("R2: G 8x"))
    }

    @Test
    fun sectionLabelledChordLineStaysALineOfItsOwn() {
        assertEquals("I: {ch:Em} {ch:Em}", convertChordSheet("I: Em Em"))
        // a labelled line keeps its chords inline even above lyrics
        assertEquals("B: {ch:G} {ch:C}\nla la la", convertChordSheet("B: G C\nla la la"))
    }

    @Test
    fun chordLineAboveALineWithItsOwnChordsStaysALineOfItsOwn() {
        assertEquals("{ch:G} {ch:C}\n[tab]{ch:C}There {ch:D}was[/tab]", convertChordSheet("G C\n{ch:C}There {ch:D}was"))
    }

    @Test
    fun chordSheetsRoundTripThroughTheInternalFormat() {
        for (sheet in listOf(
            "C       G\nHello there world",
            "(D)  [Am]  (\\Dm(7))\nla la la la la la",
            "Hmi  H7  C\nla la la la la",
            "Am7+  A5+\nla la la",
            "(C C C) \\ (D D D)\nla la la la la la la",
            "[: Em D :] 3x\nla la la la la la",
            "<C Cmaj7>\nla la la la",
            "[Am - -]\nla la la la",
            "[Em D][G C]",
            "G...\nla la",
            "I: Em Em Em Em",
            "|: Em D :| 2x",
        )) {
            assertEquals(sheet, toChordSheet(convertChordSheet(sheet)))
        }
    }

    @Test
    fun ugChordTagsAreConvertedToTheAppFormat() {
        assertEquals("{ch:C}hello {ch:G/B}world", convertUgChordTags("[ch]C[/ch]hello [ch]G/B[/ch]world"))
    }

    @Test
    fun strippingMarkupRejoinsWordsSplitByInlineChords() {
        assertEquals("heard", stripChordMarkup("[tab]h{ch:C}eard[/tab]"))
        assertEquals("la la", stripChordMarkup("[tab]{ch:G}la{nt:-} {ch:D}la[/tab]"))
    }

    @Test
    fun chordTagKeepsTagCompatibleNotation() {
        assertEquals("{ch:Am(7)}", chordTag("Am(7)"))
        assertEquals("{ch:D/F#}", chordTag("D/F#"))
    }

    @Test
    fun strippingDecorationsLeavesTheChordName() {
        assertEquals("D", stripChordDecorations("(D)"))
        assertEquals("Am", stripChordDecorations("[Am]"))
        assertEquals("Dm7", stripChordDecorations("(\\Dm(7))"))
        assertEquals("D/F#", stripChordDecorations("D/F#"))
    }

    @Test
    fun splittingTheDecorationPrefixSeparatesTheRoot() {
        assertEquals("" to "Am7", splitChordDecorationPrefix("Am7"))
        assertEquals("(" to "D)", splitChordDecorationPrefix("(D)"))
        assertEquals("(\\" to "Dm(7))", splitChordDecorationPrefix("(\\Dm(7))"))
    }
}
