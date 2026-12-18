package com.gbros.tabslite.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gbros.tabslite.data.playlist.Playlist
import com.gbros.tabslite.data.tab.Tab
import com.gbros.tabslite.data.tab.TabLocalData
import java.util.concurrent.Executor
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The app data export against the real Room schema and joins. */
@RunWith(RobolectricTestRunner::class)
class InstanceDataExportTest {
    private val inline = Executor { it.run() }
    private val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
        .allowMainThreadQueries()
        .setQueryExecutor(inline)
        .setTransactionExecutor(inline)
        .build()

    @After
    fun close() = database.close()

    @Test
    fun exportsSettingsPlayHistorySongSettingsPlaylistsAndDeviceData() = runBlocking {
        val data = database.dataAccess()
        val local = database.localDataAccess()
        data.upsert(Tab("tuned", songId = "song-tuned", songName = "Fešáci", artistName = "Michal Tučný", content = "[ch]C[/ch] Downloaded"))
        data.upsert(Tab("untouched", songName = "Untouched", content = "[ch]G[/ch] Cached"))
        data.upsert(Tab("tagged", songName = "Tagged", content = "[ch]D[/ch] Cached"))
        data.upsert(Tab("font-only", songName = "Zoomed", content = "[ch]A[/ch] Cached"))
        data.upsert(Tab("device-tab-1", songId = "device-song-1", songName = "Mine", artistName = "Me", songGenre = "Folk", type = "Chords", part = "Verse", version = 2, tonalityName = "Am", versionDescription = "Acoustic", tabAccessType = Tab.LOCAL_AUTHOR_ACCESS_TYPE, difficulty = "intermediate", tuning = "D A D G B E", capo = 2, content = "{ch:Am}Written here"))
        data.upsert(Tab("local-edit-1", songName = "Edited", tabAccessType = "local_edit", content = "Edited here"))
        local.upsert(TabLocalData("tuned", columnCount = 2, columnCountSet = true, defaultTranspose = 1, favoriteTranspose = 2, favoriteTransposes = "2,4", currentCapo = 3, originalTranspose = -1, tempo = "4/4 120", rhythm = "D DU", tags = "camp", language = "cz", description = "A local description"))
        local.upsert(TabLocalData("tagged", tags = "camp"))
        local.upsert(TabLocalData("device-tab-1", description = "Written about this song"))
        data.setTabFontSize("tuned", 18f)
        data.setTabAutoscrollPosition("tuned", 0.4f)
        data.setTabFontSize("font-only", 21f)
        local.ensurePersonalData(LocalTabPersonalData("tuned"))
        local.setLocalNote("tuned", "Play quietly")
        local.setLocalRating("tuned", 5)
        data.upsert(Preference(Preference.APP_THEME, ThemeSelection.ForceDark.name))
        playHistory("untouched", 200)
        playHistory("tuned", 100)
        playHistory("deleted", 300)
        data.appendToPlaylist(Playlist.FAVORITES_PLAYLIST_ID, "tuned", 2)
        val setlistId = data.insert(Playlist(userCreated = true, title = "Setlist", dateCreated = 1, dateModified = 1, description = "")).toInt()
        data.appendToPlaylist(setlistId, "untouched", 0)
        data.appendToPlaylist(setlistId, "tuned", -1)

        val export = InstanceDataExport.fromDatabase(database, exportedAt = 1234)

        assertEquals(mapOf(Preference.APP_THEME to ThemeSelection.ForceDark.name), export.preferences)
        assertEquals(
            listOf(
                PlayHistoryExport("tuned", 100, "Fešáci", "Michal Tučný"),
                PlayHistoryExport("untouched", 200, "Untouched", ""),
                PlayHistoryExport("deleted", 300, null, null),
            ),
            export.playHistory,
        )
        assertEquals(listOf("tuned", "device-tab-1", "tagged", "font-only"), export.songSettings.map { it.tabId })
        val tuned = export.songSettings.first()
        assertEquals(2, tuned.columnCount)
        assertEquals(true, tuned.columnCountSet)
        assertEquals(18f, tuned.textSizeSp)
        assertEquals(1, tuned.defaultTranspose)
        assertEquals(2, tuned.favoriteTranspose)
        assertEquals("2,4", tuned.favoriteTransposes)
        assertEquals(3, tuned.currentCapo)
        assertEquals(-1, tuned.originalTranspose)
        assertEquals("4/4 120", tuned.tempo)
        assertEquals("D DU", tuned.rhythm)
        assertEquals(0.4f, tuned.autoscrollSlider)
        assertEquals("camp", tuned.tags)
        assertEquals("cz", tuned.language)
        val fontOnly = export.songSettings.single { it.tabId == "font-only" }
        assertEquals(21f, fontOnly.textSizeSp)
        assertEquals(1, fontOnly.columnCount)
        assertFalse(fontOnly.columnCountSet)
        assertNull(fontOnly.autoscrollSlider)
        assertEquals(listOf("Favorites", "Setlist"), export.playlists.map { it.title })
        assertEquals(listOf("tuned" to 2), export.playlists[0].entries.map { it.tabId to it.transpose })
        assertEquals(listOf("untouched" to 0, "tuned" to -1), export.playlists[1].entries.map { it.tabId to it.transpose })
        assertEquals(listOf(PersonalDataExport("tuned", "Play quietly", 5)), export.personalData)
        assertEquals(listOf("local-edit-1", "device-tab-1"), export.authoredTabs.map { it.tabId })
        assertEquals("{ch:Am}Written here", export.authoredTabs.single { it.tabId == "device-tab-1" }.content)
        assertEquals("Written about this song", export.authoredTabs.single { it.tabId == "device-tab-1" }.description)

        val encoded = export.encode()
        val json = Json.parseToJsonElement(encoded).jsonObject
        assertEquals(listOf("formatVersion", "exportedAt", "preferences", "playHistory", "songSettings", "playlists", "personalData", "authoredTabs"), json.keys.toList())
        assertEquals(InstanceDataExport.FORMAT_VERSION.toString(), json["formatVersion"]!!.jsonPrimitive.content)
        assertEquals("1234", json["exportedAt"]!!.jsonPrimitive.content)
        assertEquals("null", json["playHistory"]!!.jsonArray[2].jsonObject["songName"].toString())
        assertEquals("tuned", json["playlists"]!!.jsonArray[0].jsonObject["entries"]!!.jsonArray.single().jsonObject["tabId"]!!.jsonPrimitive.content)
        assertFalse(encoded.contains("Downloaded"))
        assertFalse(encoded.contains("Cached"))
        assertEquals("A local description", export.songSettings.single { it.tabId == "tuned" }.description)
        assertEquals("A local description", json["songSettings"]!!.jsonArray[0].jsonObject["description"]!!.jsonPrimitive.content)
    }

    private fun playHistory(tabId: String, playedAt: Long) {
        database.openHelper.writableDatabase.execSQL("INSERT INTO play_history (tab_id, played_at) VALUES (?, ?)", arrayOf<Any>(tabId, playedAt))
    }

    @Test
    fun settingsSurviveAMissingTabOrLocalDataRow() = runBlocking {
        database.dataAccess().setTabFontSize("deleted", 19f)
        database.localDataAccess().upsert(TabLocalData("orphan-local", tags = "keep"))
        database.localDataAccess().upsert(TabLocalData("reset"))
        database.dataAccess().setTabAutoscrollPosition("reset", 0.6f)

        val settings = InstanceDataExport.fromDatabase(database, exportedAt = 0).songSettings.associateBy { it.tabId }

        val setting = settings.getValue("deleted")
        assertEquals("", setting.songName)
        assertEquals(19f, setting.textSizeSp)
        assertEquals(1, setting.columnCount)
        assertFalse(setting.columnCountSet)
        assertEquals(0, setting.defaultTranspose)
        assertEquals("", settings.getValue("orphan-local").songName)
        assertEquals("keep", settings.getValue("orphan-local").tags)
        assertEquals(0.6f, settings.getValue("reset").autoscrollSlider)
    }
}
