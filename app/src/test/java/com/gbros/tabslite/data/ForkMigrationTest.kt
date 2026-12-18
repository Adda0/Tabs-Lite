package com.gbros.tabslite.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gbros.tabslite.data.chord.Instrument
import com.gbros.tabslite.data.playlist.Playlist
import com.gbros.tabslite.data.sync.PlaylistSync
import com.gbros.tabslite.data.tab.TabDraft
import com.gbros.tabslite.data.tab.TabLocalDataTable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The tables of this fork's version 29, the last before it followed upstream's versions: version
 * 16's, with the fork's per-song columns on `tabs` and its play history
 */
internal fun SQLiteDatabase.createForkVersion29Tables() {
    execSQL(
        "CREATE TABLE tabs (id TEXT PRIMARY KEY NOT NULL, song_id TEXT NOT NULL DEFAULT '', song_name TEXT NOT NULL DEFAULT '', " +
            "song_genre TEXT NOT NULL DEFAULT '', artist_name TEXT NOT NULL DEFAULT '', artist_id TEXT NOT NULL DEFAULT '', " +
            "type TEXT NOT NULL DEFAULT '', part TEXT NOT NULL DEFAULT '', version INTEGER NOT NULL DEFAULT 0, " +
            "votes INTEGER NOT NULL DEFAULT 0, rating REAL NOT NULL DEFAULT 0.0, date INTEGER NOT NULL DEFAULT 0, " +
            "status TEXT NOT NULL DEFAULT '', tab_access_type TEXT NOT NULL DEFAULT 'public', tonality_name TEXT NOT NULL DEFAULT '', " +
            "version_description TEXT NOT NULL DEFAULT '', verified INTEGER NOT NULL DEFAULT 0, versions_count INTEGER NOT NULL DEFAULT 1, " +
            "recommended TEXT NOT NULL DEFAULT '', difficulty TEXT NOT NULL DEFAULT 'novice', tuning TEXT NOT NULL DEFAULT 'E A D G B E', " +
            "capo INTEGER NOT NULL DEFAULT 0, contributor_user_id TEXT NOT NULL DEFAULT '', " +
            "contributor_user_name TEXT NOT NULL DEFAULT 'Unregistered', content TEXT NOT NULL DEFAULT '', is_tab_ml INTEGER NOT NULL DEFAULT 0, " +
            "two_column_view INTEGER NOT NULL DEFAULT 0, text_size_sp REAL DEFAULT NULL, default_transpose INTEGER NOT NULL DEFAULT 0, " +
            "favorite_transpose INTEGER DEFAULT NULL, original_transpose INTEGER NOT NULL DEFAULT 0, tempo TEXT NOT NULL DEFAULT '', " +
            "rhythm TEXT NOT NULL DEFAULT '', favorite_transposes TEXT NOT NULL DEFAULT '', current_capo INTEGER DEFAULT NULL, " +
            "autoscroll_slider REAL DEFAULT NULL, tags TEXT NOT NULL DEFAULT '', language TEXT NOT NULL DEFAULT '', " +
            "two_column_view_set INTEGER NOT NULL DEFAULT 0, song_description TEXT NOT NULL DEFAULT '')"
    )
    execSQL(
        "CREATE TABLE chord_variation (id TEXT NOT NULL, chord_id TEXT NOT NULL, note_chord_markers TEXT NOT NULL, " +
            "open_chord_markers TEXT NOT NULL, muted_chord_markers TEXT NOT NULL, bar_chord_markers TEXT NOT NULL, " +
            "instrument TEXT NOT NULL DEFAULT 'Guitar', PRIMARY KEY(id))"
    )
    execSQL(
        "CREATE TABLE playlist (id INTEGER NOT NULL, user_created INTEGER NOT NULL, title TEXT NOT NULL, " +
            "date_created INTEGER NOT NULL, date_modified INTEGER NOT NULL, description TEXT NOT NULL, PRIMARY KEY(id))"
    )
    execSQL(
        "CREATE TABLE playlist_entry (entry_id INTEGER NOT NULL, playlist_id INTEGER NOT NULL, tab_id TEXT NOT NULL, " +
            "next_entry_id INTEGER, prev_entry_id INTEGER, date_added INTEGER NOT NULL, transpose INTEGER NOT NULL, PRIMARY KEY(entry_id))"
    )
    execSQL("CREATE TABLE preferences (name TEXT PRIMARY KEY NOT NULL, value TEXT NOT NULL)")
    execSQL("CREATE TABLE search_suggestions (query TEXT PRIMARY KEY NOT NULL, suggested_searches TEXT NOT NULL)")
    execSQL("CREATE TABLE play_history (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, tab_id TEXT NOT NULL, played_at INTEGER NOT NULL)")
    execSQL("CREATE INDEX index_play_history_tab_id ON play_history (tab_id)")
}

/** The fork's own tables, beside an upstream version's (see ForkMigrations.kt) */
internal fun SQLiteDatabase.createForkTables() {
    execSQL(TabLocalDataTable.CREATE)
    execSQL("CREATE TABLE local_song (song_id TEXT PRIMARY KEY NOT NULL, song_name TEXT NOT NULL, artist_id TEXT NOT NULL, artist_name TEXT NOT NULL, song_genre TEXT NOT NULL)")
    execSQL("CREATE TABLE local_tab_personal_data (tab_id TEXT PRIMARY KEY NOT NULL, note TEXT, stars INTEGER)")
    execSQL("CREATE TABLE play_history (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, tab_id TEXT NOT NULL, played_at INTEGER NOT NULL)")
    execSQL("CREATE INDEX index_play_history_tab_id ON play_history (tab_id)")
}

/**
 * Upgrading a database of this fork's version 29 to upstream's schema plus the fork's tables (see
 * ForkMigrations.kt), the way the app opens it
 */
@RunWith(RobolectricTestRunner::class)
class ForkMigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val file = context.getDatabasePath("fork-migration-test.db")
    private var database: AppDatabase? = null

    @After
    fun close() {
        database?.close()
        context.deleteDatabase(file.name)
    }

    private fun open(): AppDatabase = Room.databaseBuilder(context, AppDatabase::class.java, file.name)
        .addMigrations(*AppDatabase.MIGRATIONS)
        .allowMainThreadQueries()
        .build()
        .also { database = it }

    private fun savedVersion29(fill: SQLiteDatabase.() -> Unit) {
        file.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.createForkVersion29Tables()
            db.fill()
            db.version = 29
        }
    }

    @Test
    fun perSongChoicesAndSongFileHeadersMoveOutOfTheTabsTable() = runBlocking {
        savedVersion29 {
            execSQL(
                "INSERT INTO tabs (id, song_name, recommended, content, tab_access_type, two_column_view, two_column_view_set, text_size_sp, " +
                    "default_transpose, favorite_transpose, favorite_transposes, current_capo, original_transpose, tempo, rhythm, " +
                    "autoscroll_slider, tags, language, song_description) VALUES ('local-1', 'Song', '[]', '{ch:Am}', 'local_edit', 3, 1, 18.5, " +
                    "2, -1, '-1@2,3', 2, 5, '3/4', 'D DU', 0.25, 'folk,camp', 'cz', 'An old one')"
            )
            // a song with nothing of its own keeps no row
            execSQL("INSERT INTO tabs (id, song_name, recommended, two_column_view) VALUES ('7567-2', 'Other', '[]', 1)")
            execSQL("INSERT INTO tabs (id, song_name, tab_access_type, tuning, difficulty, content, two_column_view) VALUES ('local-file-2', 'Local', 'local_file', 'D A D G A D', 'intermediate', '{ch:D}', 1)")
            // the fork's Local Files playlist (-3), below upstream's special playlists
            execSQL("INSERT INTO playlist VALUES (-3, 0, 'Local Files', 1, 1, '')")
            execSQL("INSERT INTO playlist_entry VALUES (1, -3, 'local-1', NULL, NULL, 5, 0)")
            execSQL("INSERT INTO play_history (tab_id, played_at) VALUES ('local-1', 1000)")
        }

        val db = open()
        val local = db.localDataAccess().getTabLocalData("local-1")!!
        assertEquals(3, local.columnCount)
        assertEquals(true, local.columnCountSet)
        assertEquals(2, local.defaultTranspose)
        assertEquals(-1, local.favoriteTranspose)
        assertEquals("-1@2,3", local.favoriteTransposes)
        assertEquals(2, local.currentCapo)
        assertEquals(5, local.originalTranspose)
        assertEquals("3/4", local.tempo)
        assertEquals("D DU", local.rhythm)
        assertEquals("folk,camp", local.tags)
        assertEquals("cz", local.language)
        assertEquals("An old one", local.description)
        assertNull(db.localDataAccess().getTabLocalData("7567-2"))

        val settings = db.dataAccess().getTabSettings("local-1")!!
        assertEquals(18.5f, settings.fontSizeSp)
        assertEquals(0.25f, settings.autoscrollSliderPosition)
        assertNull(db.dataAccess().getTabSettings("7567-2"))

        assertEquals("{ch:Am}", db.dataAccess().getTabInstance("local-1").content)
        assertEquals("E A D G B E", db.dataAccess().getTabInstance("local-1").tuning)
        assertEquals("novice", db.dataAccess().getTabInstance("local-1").difficulty)
        assertEquals("E A D G B E", db.dataAccess().getTabInstance("7567-2").tuning)
        val localFile = db.dataAccess().getTabInstance("local-file-2")
        assertEquals(emptyList<String>(), localFile.recommended)
        assertEquals("D A D G A D", localFile.tuning)
        assertEquals("intermediate", localFile.difficulty)
        assertEquals(listOf(1), db.dataAccess().getAllEntriesInPlaylist(-3).map { it.entryId })
    }

    @Test
    fun authoredTabsFromTheOldEditorAreStillEditableAndNotCleared() = runBlocking {
        val tabId = "b3f42c5f-45d7-4a0d-9c2a-0f47bf35f936"
        savedVersion29 {
            execSQL("INSERT INTO tabs (id, song_name, status, recommended, content) VALUES (?, 'Old Song', 'approved', '[]', '{ch:C}Hello')", arrayOf(tabId))
            execSQL("INSERT INTO tabs (id, song_name, status, recommended, content) VALUES ('7567-2', 'Cached', 'approved', '[]', '{ch:G}Hello')")
        }

        val dao = open().dataAccess()
        assertEquals(1, dao.clearContentOfTabsNotInPlaylists(emptyList()))
        val tab = dao.getTabInstance(tabId)
        assertEquals("{ch:C}Hello", tab.content)
        assertEquals("E A D G B E", tab.tuning)
        assertEquals(true, tab.isEditableBy(LocalAccountAuth.UID))
        assertEquals("", dao.getTabInstance("7567-2").content)
    }

    // replaces upstream MigrationTest.entriesLeftBehindByDeletedPlaylistsAreRemoved: this fork's 29 stands in for upstream's 17 to 22
    @Test
    fun entriesLeftBehindByDeletedPlaylistsAreRemoved() = runBlocking {
        savedVersion29 {
            execSQL("INSERT INTO tabs (id, song_name, recommended, content) VALUES ('7567-1', 'Song', '[]', '[tab]Am[/tab]')")
            execSQL("INSERT INTO playlist VALUES (3, 1, 'Sunday set', 1, 2, '')")
            execSQL("INSERT INTO playlist_entry VALUES (1, 3, '7567-1', NULL, NULL, 5, 0)")
            // playlist 4 was deleted, leaving its entry behind
            execSQL("INSERT INTO playlist_entry VALUES (2, 4, '7567-1', NULL, NULL, 5, 0)")
            // Favorites' and Popular's rows are only created on launch, so their entries stay
            execSQL("INSERT INTO playlist_entry VALUES (3, ${Playlist.FAVORITES_PLAYLIST_ID}, '7567-1', NULL, NULL, 5, 0)")
            execSQL("INSERT INTO playlist_entry VALUES (4, ${Playlist.TOP_TABS_PLAYLIST_ID}, '7567-1', NULL, NULL, 5, 0)")
        }

        val dataAccess = open().dataAccess()

        assertEquals(listOf(1), dataAccess.getAllEntriesInPlaylist(3).map { it.entryId })
        assertEquals(emptyList<Int>(), dataAccess.getAllEntriesInPlaylist(4).map { it.entryId })
        assertEquals(listOf(3), dataAccess.getAllEntriesInPlaylist(Playlist.FAVORITES_PLAYLIST_ID).map { it.entryId })
        assertEquals(listOf(4), dataAccess.getAllEntriesInPlaylist(Playlist.TOP_TABS_PLAYLIST_ID).map { it.entryId })
    }

    // replaces upstream MigrationTest.playlistsFromBeforeSyncGetSyncIds, from this fork's 29
    @Test
    fun playlistsFromBeforeSyncGetSyncIds() = runBlocking {
        savedVersion29 {
            execSQL("INSERT INTO tabs (id, song_name, recommended, content, text_size_sp, autoscroll_slider) VALUES ('7567-1', 'Song', '[]', '[tab]Am[/tab]', 22.5, 0.4)")
            execSQL("INSERT INTO playlist VALUES (-1, 0, 'Favorites', 1, 1, '')")
            execSQL("INSERT INTO playlist VALUES (3, 1, 'Sunday set', 1, 2, 'for church')")
            execSQL("INSERT INTO playlist_entry VALUES (1, 3, '7567-1', NULL, NULL, 5, 2)")
            execSQL("INSERT INTO preferences VALUES ('useFlats', 'true')")
            execSQL("INSERT INTO chord_variation VALUES ('Am-1', 'Am', '[]', '[]', '[]', '[]', 'Guitar')")
            execSQL("INSERT INTO chord_variation VALUES ('Am-2', 'Am', '[]', '[]', '[]', '[]', 'Banjo')")
        }

        val dataAccess = open().dataAccess()

        val playlist = dataAccess.getPlaylist(3)
        assertEquals("Sunday set", playlist.title)
        assertEquals(32, playlist.syncId.length)
        assertEquals(PlaylistSync.FAVORITES_SYNC_ID, dataAccess.getPlaylist(Playlist.FAVORITES_PLAYLIST_ID).syncId)
        assertEquals(listOf("7567-1" to 2), dataAccess.getOrderedEntriesInPlaylist(3).map { it.tabId to it.transpose })
        // the tab keeps its downloaded content and settings
        assertEquals("[tab]Am[/tab]", dataAccess.getTabInstance("7567-1").content)
        // tabs stored before private tabs are public: nobody is listed as a reader
        assertEquals(emptyList<String>(), dataAccess.getTabInstance("7567-1").readers)
        assertEquals(emptyList<String>(), dataAccess.getTabInstance("7567-1").sharedVia)
        assertEquals(22.5f, dataAccess.getTabSettings("7567-1")!!.fontSizeSp)
        // only guitar and ukulele shapes were stored before shapes were kept per tuning, and they were
        // all in standard tuning
        assertEquals(listOf("Am-1"), dataAccess.observeChordVariations("Am", Instrument.Guitar, "E A D G B E").first().map { it.varId })
        assertEquals("true", dataAccess.getPreferenceValue("useFlats"))
        // and unfinished tabs can be saved
        dataAccess.saveTabDraft(TabDraft("new", "{}"))
        assertEquals("{}", dataAccess.getTabDraft("new"))
    }

    // replaces upstream MigrationTest.downloadedTabsForgetTheWrongTuningAndDifficulty, from this fork's 29
    @Test
    fun downloadedTabsForgetTheWrongTuningAndDifficulty() = runBlocking {
        savedVersion29 {
            execSQL("INSERT INTO tabs (id, song_name, recommended, content) VALUES ('7567-1', 'Downloaded', '[]', '[tab]Am[/tab]')")
            execSQL("INSERT INTO tabs (id, song_name, recommended, content) VALUES ('7567-2', 'Search result', '[]', '')")
        }

        val dataAccess = open().dataAccess()

        assertEquals(true, dataAccess.getTabInstance("7567-1").hasUnknownDetails)
        assertEquals("[tab]Am[/tab]", dataAccess.getTabInstance("7567-1").content)
        assertEquals("E A D G B E", dataAccess.getTabInstance("7567-2").tuning)
    }
}
