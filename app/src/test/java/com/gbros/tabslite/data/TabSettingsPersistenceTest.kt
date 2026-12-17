package com.gbros.tabslite.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gbros.tabslite.data.tab.TabLocalData
import com.gbros.tabslite.testing.FakeTabsBackend
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TabSettingsPersistenceTest {
    private val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    private val localData = database.localDataAccess()
    private val backend = FakeTabsBackend()
    private val tabs = TabRepository(database.dataAccess(), backend)

    @After
    fun close() = database.close()

    @Test
    fun perSongColumnsAndTextSizeSurviveRefreshes() = runBlocking {
        val downloaded = backend.addTab("Song", content = "Latest lyrics")
        val id = downloaded.tabId
        database.upsertTabs(listOf(downloaded.copy(content = "Old lyrics")))
        localData.setColumnCount(id, 3)
        localData.setPlayingKey(id, transpose = -2, capo = 3, updatePlaylistEntries = false)
        localData.setFavoriteKeys(id, keys = "2@3*", best = 2)
        tabs.saveFontSize(id, 24f)
        tabs.saveAutoscrollPosition(id, 0.6f)

        tabs.load(id, forceDownload = true)
        assertEquals("Latest lyrics", database.dataAccess().getTabInstance(id).content)
        assertEquals(
            TabLocalData(
                id,
                columnCount = 3,
                columnCountSet = true,
                defaultTranspose = -2,
                favoriteTranspose = 2,
                favoriteTransposes = "2@3*",
                currentCapo = 3,
            ),
            localData.getTabLocalData(id),
        )
        assertEquals(24f, requireNotNull(tabs.tabSettings(id)?.fontSizeSp), 0f)
        assertEquals(0.6f, requireNotNull(tabs.tabSettings(id)?.autoscrollSliderPosition), 0f)

        database.upsertTabs(listOf(downloaded.copy(content = "Another refresh")))
        assertEquals("Another refresh", database.dataAccess().getTabInstance(id).content)
        assertEquals(TabLocalData(id, columnCount = 3, columnCountSet = true), localData.getTabLocalData(id))
        assertEquals(24f, requireNotNull(tabs.tabSettings(id)?.fontSizeSp), 0f)
    }

    @Test
    fun resettingColumnChoicesKeepsSongMetadataAndTextSize() = runBlocking {
        val song = backend.addTab("Song")
        tabs.load(song.tabId)
        localData.upsert(TabLocalData(song.tabId, tempo = "4/4"))
        localData.setColumnCount(song.tabId, 4)
        tabs.saveFontSize(song.tabId, 20f)

        localData.clearColumnCountChoices()

        val local = requireNotNull(localData.getTabLocalData(song.tabId))
        assertFalse(local.columnCountSet)
        assertEquals("4/4", local.tempo)
        assertEquals(20f, tabs.tabSettings(song.tabId)?.fontSizeSp)
    }
}
