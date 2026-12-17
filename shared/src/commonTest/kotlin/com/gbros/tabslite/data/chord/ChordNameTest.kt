package com.gbros.tabslite.data.chord

import kotlin.test.Test
import kotlin.test.assertEquals

class ChordNameTest {
    @Test
    fun decoratedChordsFindShapesAndPianoVoicingsByTheirEnglishName() {
        assertEquals("Bm7/F#", ChordLookup.lookupName("(Hmi7/F#)"))
        assertEquals(PianoChord.voicings("Bm7"), PianoChord.voicings(WrittenChord.englishName("(Hmi7)")))
    }

    @Test
    fun decoratedChordsAreLookedUpByTheirBareName() {
        assertEquals("D", WrittenChord.englishName("(D)"))
        assertEquals("Am", WrittenChord.englishName("[Am]"))
        assertEquals("Dm7", WrittenChord.englishName("(\\Dm(7))"))
        assertEquals("G", WrittenChord.englishName("{G}"))
        assertEquals("Am7+", WrittenChord.englishName("Am7+"))
    }

    @Test
    fun germanAndCzechNamesAreLookedUpByTheirEnglishName() {
        assertEquals("Bm", WrittenChord.englishName("Hmi"))
        assertEquals("B7", WrittenChord.englishName("H7"))
        assertEquals("B", WrittenChord.englishName("H"))
        assertEquals("F#m7", WrittenChord.englishName("F#mi7"))
        assertEquals("Bm7/F#", WrittenChord.englishName("Hmi7/F#"))
    }

    @Test
    fun englishMinorSuffixesAreLeftAlone() {
        assertEquals("Amin", WrittenChord.englishName("Amin"))
        assertEquals("Am7", WrittenChord.englishName("Am7"))
        assertEquals("Bb", WrittenChord.englishName("Bb"))
    }

    @Test
    fun alternativeChordsAreLookedUpByTheChordTheyName() {
        assertEquals("C", WrittenChord.englishName("/C"))
        assertEquals("C", WrittenChord.englishName("(/C)"))
        assertEquals("F", WrittenChord.englishName("\\F"))
    }

    @Test
    fun transposingKeepsTheChordsOwnNotation() {
        assertEquals("(Bm7)", WrittenChord.transpose("(Am7)", 2, false))
        assertEquals("(\\Cm(7))", WrittenChord.transpose("(\\Dm(7))", -2, false))
    }

    @Test
    fun transposingAGermanRootStaysGermanWhileItIsBNatural() {
        assertEquals("Cmi", WrittenChord.transpose("Hmi", 1, false))
        assertEquals("C#mi", WrittenChord.transpose("Hmi", 2, false))
        assertEquals("Hmi", WrittenChord.transpose("Hmi", 0, false))
        assertEquals("H7", WrittenChord.transpose("H7", 0, true))
        assertEquals("Dbmi", WrittenChord.transpose("Hmi", 2, true))
    }

    @Test
    fun transposingASlashChordMovesRootAndBassNote() {
        assertEquals("E/G#", WrittenChord.transpose("D/F#", 2, false))
        assertEquals("E/Ab", WrittenChord.transpose("D/F#", 2, true))
    }

    @Test
    fun transposingAnAlternativeMovesOnlyTheChordAfterTheMarker() {
        assertEquals("/D", WrittenChord.transpose("/C", 2, false))
        assertEquals("(/D)", WrittenChord.transpose("(/C)", 2, false))
    }

    @Test
    fun accidentalPreferenceIsAppliedWhenTransposing() {
        assertEquals("Bb", WrittenChord.transpose("A#", 0, true))
        assertEquals("A#", WrittenChord.transpose("Bb", 0, false))
    }
}
