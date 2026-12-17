package com.gbros.tabslite.data.tab

import com.gbros.tabslite.utilities.SongSource
import kotlin.test.Test
import kotlin.test.assertEquals

class TabOriginTest {
    @Test
    fun originPreservesStoredAccessTypesAndSongbookIds() {
        assertEquals(TabOrigin.LocalEdit, Tab("dcb3c815-eac4-450a-b1a0-060a6f272a1b", tabAccessType = "local_edit").origin)
        assertEquals(TabOrigin.LocalFile, Tab("5bfe000c-7a8a-354a-a075-0dcd2ce47db1", tabAccessType = "local_file").origin)
        assertEquals(TabOrigin.LocalAuthor, Tab("local", tabAccessType = "local_author").origin)
        assertEquals(TabOrigin.Songbook(SongSource.PLNY_ZPEVNIK), Tab("plnyzpevnik:kabat:colorado@2").origin)
        assertEquals(TabOrigin.Songbook(SongSource.SUPERMUSIC), Tab("supermusic:123").origin)
        assertEquals(TabOrigin.UltimateGuitar, Tab("987654").origin)
        assertEquals(TabOrigin.UltimateGuitar, Tab("7567-987654").origin)
        assertEquals(TabOrigin.LocalFile, Tab("supermusic:123", tabAccessType = "local_file").origin)
    }

    @Test
    fun versionPickerSortsByOriginThenVersion() {
        val file = Tab("file", tabAccessType = LOCAL_FILE_ACCESS_TYPE)
        val edit = Tab("edit", tabAccessType = LOCAL_EDIT_ACCESS_TYPE)
        val authored = Tab("authored", tabAccessType = Tab.LOCAL_AUTHOR_ACCESS_TYPE)
        val ug1 = Tab("ug1", version = 1)
        val ug2 = Tab("ug2", version = 2)
        val plny = Tab("plnyzpevnik:artist:song@2", version = 2)
        val supermusic = Tab("supermusic:123", version = 1)
        assertEquals(
            listOf(edit, authored, file, ug1, ug2, plny, supermusic),
            listOf(ug2, supermusic, plny, file, ug1, authored, edit).sortedAsVersions(),
        )
    }

    @Test
    fun versionListPutsDeviceTabsFirstThenRanksByVotes() {
        val file = Tab("file", tabAccessType = LOCAL_FILE_ACCESS_TYPE, votes = 7)
        val edit = Tab("edit", tabAccessType = LOCAL_EDIT_ACCESS_TYPE)
        val ug1 = Tab("ug1", version = 1, votes = 6)
        val ug2 = Tab("ug2", version = 2, votes = 15)
        val supermusic = Tab("supermusic:123", version = 1, votes = 6)
        assertEquals(listOf(file, edit, ug2, ug1, supermusic), listOf(supermusic, ug1, ug2, edit, file).sortedAsVersionList())
    }

    @Test
    fun repeatedLabelsAreNumberedInDisplayOrder() {
        val versions = listOf(
            Tab("file2", tabAccessType = LOCAL_FILE_ACCESS_TYPE),
            Tab("file1", tabAccessType = LOCAL_FILE_ACCESS_TYPE),
            Tab("ug2", version = 1),
            Tab("ug1", version = 1),
            Tab("ug3", version = 2),
            Tab("plnyzpevnik:artist:song@2", version = 2),
            Tab("edit", tabAccessType = LOCAL_EDIT_ACCESS_TYPE),
        )
        val base = versions.associate { tab ->
            tab.tabId to tabVersionLabel(
                tab,
                localOriginLabel = { if (it == TabOrigin.LocalFile) "Local file" else "Local edit" },
                versionNumberLabel = { "Version $it" },
            )
        }
        assertEquals(
            listOf("Local file 1", "Local file 2", "Version 1 (1)", "Version 1 (2)", "Version 2", "plnyzpevnik.cz 2", "Local edit"),
            tabVersionLabels(base).values.toList(),
        )
    }
}
