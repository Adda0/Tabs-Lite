package com.gbros.tabslite.utilities

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SongTagsTest {
    @Test
    fun tagListsKeepFirstSpellingAndDropBlankDuplicates() {
        assertEquals(listOf("Táborák", "easy"), parseTags(" Táborák, , taborak, easy, EASY "))
        assertTrue(parseTags(" , ,").isEmpty())
        assertEquals("na tabor", tagKey("na-tábor"))
        assertEquals("na tabor", tagKey("Na ta\u0301bor"))
    }

    @Test
    fun nestedTagsMatchParentsButAllRequestedKeysMustMatch() {
        assertTrue(hasAllTags("rock.balady, Vánoční", listOf("rock", "vanocni")))
        assertTrue(hasAllTags("rock.balady", listOf("rock balady")))
        assertFalse(hasAllTags("rock.balady", listOf("rock", "vanocni")))
        assertFalse(hasAllTags("rock", listOf("rock balady")))
        assertFalse(hasAllTags("rockabilly", listOf("rock")))
        assertTrue(hasAllTags("", emptyList()))
    }

    @Test
    fun allTagsSortsTheFirstSpellingsByCanonicalKey() {
        assertEquals(
            listOf("easy", "Táborák", "Vánoční"),
            allTags(listOf("Táborák, easy", "taborak, Vánoční", "EASY")),
        )
    }
}
