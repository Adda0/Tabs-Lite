package com.gbros.tabslite.utilities

import com.gbros.tabslite.data.chord.ChordLookup
import com.gbros.tabslite.data.tab.RhythmRow
import com.gbros.tabslite.data.tab.parseRhythmRows
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.Test

/** `tabslite-rhythms/1` and `tabslite-chords/1` as specified in docs/formats/song-folder-tables-1.md */
class SongFolderTablesTest {
    // Rhythms

    private val specRhythms = """
        # comments start with #
        4/4

          | 1 & | 2 & | 3 & | 4 &
        3 | D - | D U | - U | D U (klasický táborák)
        3u| D - | - U | - U | D U
    """.trimIndent()

    @Test
    fun specExampleRhythmsAreGroupedByTimeSignatureWithTheirBeatHeader() {
        assertEquals(
            mapOf(
                "4/4" to RhythmGroup(
                    "| 1 & | 2 & | 3 & | 4 &",
                    mapOf(
                        "3" to Rhythm("3", "| D - | D U | - U | D U (klasický táborák)"),
                        "3u" to Rhythm("3u", "| D - | - U | - U | D U"),
                    ),
                ),
            ),
            parseRhythms(specRhythms),
        )
    }

    @Test
    fun eachTimeSignatureLineStartsItsOwnGroup() {
        val groups = parseRhythms("4/4\n|1 2 3 4\n1 | D D D D\n3/4\n| 1 2 3\n1 | D U U\n")
        assertEquals(listOf("4/4", "3/4"), groups.keys.toList())
        assertEquals("| D D D D", groups.getValue("4/4").rhythms.getValue("1").pattern)
        assertEquals("| D U U", groups.getValue("3/4").rhythms.getValue("1").pattern)
        assertEquals("| 1 2 3", groups.getValue("3/4").beats)
    }

    @Test
    fun linesBeforeTheFirstGroupCommentsAndProseAreIgnored() {
        val groups = parseRhythms(
            "Rytmy\n1 | D D D D\n4/4\n   # 2 | U U U U\nklasický rytmus\n9d | d - d -   \nd9 | D D D D\n"
        )
        assertEquals(listOf("9d"), groups.getValue("4/4").rhythms.keys.toList())
        assertEquals("| d - d -", groups.getValue("4/4").rhythms.getValue("9d").pattern)
        assertEquals("", groups.getValue("4/4").beats)
    }

    @Test
    fun repeatedIdInOneGroupKeepsTheLast() {
        assertEquals("| U U", parseRhythms("2/4\n1 | D D\n1 | U U").getValue("2/4").rhythms.getValue("1").pattern)
    }

    @Test
    fun timeSignatureIsTheFirstFractionOfTheTempo() {
        assertEquals("3/4", timeSignatureOf("3/4 (~90 BPM)"))
        assertEquals("6/8", timeSignatureOf("~70 BPM, 6/8, later 4/4"))
        assertNull(timeSignatureOf("pomalu"))
    }

    @Test
    fun referencedRhythmsAreListedUnderTheBeatHeaderOfTheSongsTimeSignature() {
        val table = formatRhythms(
            listOf(RhythmReference("verse", "3"), RhythmReference("r", "3u")),
            tempo = "4/4 (~68 BPM)",
            rhythms = parseRhythms(specRhythms),
        )
        assertEquals(
            "         | 1 & | 2 & | 3 & | 4 &\n" +
                "verse: 3 | D - | D U | - U | D U (klasický táborák)\n" +
                "r: 3u    | D - | - U | - U | D U",
            table,
        )
    }

    @Test
    fun unknownIdOrMissingTempoStillListsTheReference() {
        val rhythms = parseRhythms(specRhythms)
        assertEquals("verse: 3\n7", formatRhythms(listOf(RhythmReference("verse", "3"), RhythmReference("", "7")), "", rhythms))
        assertEquals(
            listOf(RhythmRow("", listOf(listOf("1", "&"), listOf("2", "&"), listOf("3", "&"), listOf("4", "&"))), RhythmRow("7", emptyList())),
            parseRhythmRows(formatRhythms(listOf(RhythmReference("", "7")), "4/4", rhythms)),
        )
    }

    @Test
    fun rhythmCellsSplitIntoStrumsWithoutTheTrailingNote() {
        val rows = parseRhythmRows(formatRhythms(listOf(RhythmReference("", "3")), "4/4", parseRhythms(specRhythms)))
        assertEquals("3", rows[1].name)
        assertEquals(listOf(listOf("D", "-"), listOf("D", "U"), listOf("-", "U"), listOf("D", "U")), rows[1].cells)
    }

    @Test
    fun unknownStrumTokensAreKeptAsWritten() {
        val rows = parseRhythmRows(formatRhythms(listOf(RhythmReference("", "1")), "4/4", parseRhythms("4/4\n1 | vvv - | d u")))
        assertEquals(listOf(listOf("vvv", "-"), listOf("d", "u")), rows.single().cells)
    }

    // Chords

    @Test
    fun specExampleChordsAreRowsOfSixFretsFromLowE() {
        val text = """
            chord |E|A|D|G|B|e|
            –––––––––––––––––––
            C     |x|3|2|0|1|0|
            A4    |0|0|2|2|3|0|
        """.trimIndent()
        assertEquals(
            listOf(
                ChordFingering("C", listOf(null, 3, 2, 0, 1, 0)),
                ChordFingering("A4", listOf(0, 0, 2, 2, 3, 0)),
            ),
            parseChordFingerings(text),
        )
    }

    @Test
    fun cellsAllowSpacesUppercaseMutesAndTwoDigitFrets() {
        assertEquals(
            listOf(ChordFingering("D", listOf(null, null, 0, 2, 3, 2)), ChordFingering("Bb", listOf(null, 1, 3, 3, 3, 1))),
            parseChordFingerings("  D | X | x | 0 | 2 | 3 | 2 |\nBb|x|1|3|3|3|1|"),
        )
        assertEquals(listOf(12, 12, 14, 14, 13, 12), parseChordFingerings("E |12|12|14|14|13|12|").single().frets)
    }

    @Test
    fun linesWithoutSixFretCellsAreIgnored() {
        assertEquals(
            emptyList<ChordFingering>(),
            parseChordFingerings("# my chords\nC |x|3|2|0|1|\nG |3|2|0|0|3|o|\nAkordy pro kytaru\n\n|x|3|2|0|1|0|"),
        )
    }

    @Test
    fun rowsWithMoreThanSixCellsAreIgnored() {
        assertEquals(emptyList<ChordFingering>(), parseChordFingerings("B |x|2|4|4|4|2|2|"))
    }

    @Test
    fun aNameListedAgainAddsAnotherFingering() {
        assertEquals(
            listOf(ChordFingering("G", listOf(3, 2, 0, 0, 0, 3)), ChordFingering("G", listOf(3, 2, 0, 0, 3, 3))),
            parseChordFingerings("G|3|2|0|0|0|3|\nG|3|2|0|0|3|3|"),
        )
    }

    @Test
    fun chordNamesAreLookedUpLikeChordsInSongs() {
        assertEquals(ChordLookup.lookupName("Bm"), ChordLookup.lookupName("Hm"))
        assertEquals(ChordLookup.lookupName("B7"), ChordLookup.lookupName("H7"))
    }
}
