package com.gbros.tabslite.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.gbros.tabslite.data.tab.Tab
import com.gbros.tabslite.data.tab.TabLocalData
import kotlinx.coroutines.flow.Flow

/** Reads and writes songs, tab settings and choices that only this device owns. */
@Dao
interface LocalDataAccess {
    /** The song identity of every stored version, for folded cross-source grouping. */
    @Query(
        "SELECT id, song_id, song_name, artist_name, " +
            "EXISTS(SELECT 1 FROM playlist_entry WHERE playlist_entry.tab_id = tabs.id) AS in_playlist FROM tabs"
    )
    fun observeTabSongs(): Flow<List<TabSong>>

    /** Downloaded/local rows and their device metadata, with playlist priority for suggestion ties. */
    @Query(
        "SELECT tabs.*, tab_local_data.*, playlist_entry.entry_id, playlist_entry.playlist_id FROM tabs " +
            "LEFT JOIN tab_local_data ON tab_local_data.tab_id = tabs.id " +
            "LEFT JOIN playlist_entry ON playlist_entry.tab_id = tabs.id " +
            "LEFT JOIN playlist ON playlist.id = playlist_entry.playlist_id " +
            "WHERE tabs.content != '' ORDER BY playlist.id DESC, tabs.votes DESC"
    )
    fun observeDownloadedTabsForSearch(): Flow<List<LocalSongSearchRow>>

    @Query("SELECT * FROM tab_local_data WHERE tab_id = :tabId")
    fun observeTabLocalData(tabId: String): Flow<TabLocalData?>

    @Query("SELECT * FROM tab_local_data WHERE tab_id = :tabId")
    suspend fun getTabLocalData(tabId: String): TabLocalData?

    @Query("SELECT tabs.*, MAX(play_history.played_at) AS last_played FROM tabs INNER JOIN play_history ON play_history.tab_id = tabs.id WHERE played_at >= :since GROUP BY tabs.id ORDER BY last_played DESC")
    fun observeTabsPlayedSince(since: Long): Flow<List<TabWithLastPlayed>>

    @Query("SELECT tab_id, MAX(played_at) AS last_played FROM play_history GROUP BY tab_id")
    fun observeLastPlayed(): Flow<List<LastPlayed>>

    @Query("SELECT tab_id, COUNT(id) AS play_count FROM play_history GROUP BY tab_id")
    fun observePlayCounts(): Flow<List<PlayCount>>

    @Query("SELECT * FROM tab_local_data")
    fun observeAllTabLocalData(): Flow<List<TabLocalData>>

    @Insert
    suspend fun insert(play: PlayHistory)

    @Query("SELECT tags FROM tab_local_data WHERE tags != ''")
    fun observeAllTagLists(): Flow<List<String>>

    @Query("SELECT * FROM tab_local_data WHERE tab_id IN (:tabIds)")
    suspend fun getTabLocalData(tabIds: List<String>): List<TabLocalData>

    @Upsert
    suspend fun upsert(data: TabLocalData)

    @Upsert
    suspend fun upsertAll(data: List<TabLocalData>)

    @Query("UPDATE tab_local_data SET tempo = :tempo WHERE tab_id = :tabId")
    suspend fun updateTempo(tabId: String, tempo: String)

    /** Refresh downloaded headers without resetting tags, transposes or other device choices. */
    @Transaction
    suspend fun saveDownloadedMetadata(data: List<TabLocalData>) {
        for (row in data) {
            insertIfMissing(row)
            updateTempo(row.tabId, row.tempo)
        }
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfMissing(data: TabLocalData)

    @Query("UPDATE tab_local_data SET column_count = :count, column_count_set = 1 WHERE tab_id = :tabId")
    suspend fun updateColumnCount(tabId: String, count: Int)

    @Transaction
    suspend fun setColumnCount(tabId: String, count: Int) {
        insertIfMissing(TabLocalData(tabId))
        updateColumnCount(tabId, count.coerceAtLeast(ForkPreference.DEFAULT_COLUMN_COUNT))
    }

    @Query("UPDATE tab_local_data SET column_count_set = 0 WHERE column_count_set = 1")
    suspend fun clearColumnCountChoices()

    @Query("UPDATE tab_local_data SET default_transpose = COALESCE(:transpose, default_transpose), current_capo = COALESCE(:capo, current_capo) WHERE tab_id = :tabId")
    suspend fun updatePlayingKey(tabId: String, transpose: Int?, capo: Int?)

    @Query("UPDATE playlist_entry SET transpose = :transpose WHERE tab_id = :tabId")
    suspend fun updateAllEntriesTransposition(tabId: String, transpose: Int)

    @Transaction
    suspend fun setPlayingKey(tabId: String, transpose: Int?, capo: Int?, updatePlaylistEntries: Boolean) {
        insertIfMissing(TabLocalData(tabId))
        updatePlayingKey(tabId, transpose, capo)
        if (transpose != null && updatePlaylistEntries) updateAllEntriesTransposition(tabId, transpose)
    }

    @Query("UPDATE tab_local_data SET favorite_transposes = :keys, favorite_transpose = :best WHERE tab_id = :tabId")
    suspend fun updateFavoriteKeys(tabId: String, keys: String, best: Int?)

    @Transaction
    suspend fun setFavoriteKeys(tabId: String, keys: String, best: Int?) {
        insertIfMissing(TabLocalData(tabId))
        updateFavoriteKeys(tabId, keys, best)
    }

    @Query("DELETE FROM tab_local_data WHERE tab_id = :tabId")
    suspend fun deleteTabLocalData(tabId: String)

    @Query("SELECT * FROM local_song WHERE song_id = :songId")
    suspend fun getLocalSong(songId: String): LocalSong?

    @Query("SELECT song_id FROM local_song WHERE song_name = :name COLLATE NOCASE AND artist_id = :artistId AND song_genre = :genre LIMIT 1")
    suspend fun findLocalSong(name: String, artistId: String, genre: String): String?

    @Insert
    suspend fun insertLocalSong(song: LocalSong)

    @Query("SELECT artist_id FROM local_song WHERE artist_name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findLocalArtist(name: String): String?

    @Query("SELECT artist_id FROM tabs WHERE artist_name = :name COLLATE NOCASE AND artist_id != '' LIMIT 1")
    suspend fun findStoredArtist(name: String): String?

    @Query("SELECT * FROM tabs WHERE song_id = :songId LIMIT 1")
    suspend fun getStoredSongTab(songId: String): Tab?

    @Query("SELECT * FROM tabs WHERE song_name = :name COLLATE NOCASE AND tab_access_type = '${Tab.LOCAL_AUTHOR_ACCESS_TYPE}'")
    suspend fun getAuthoredTabsBySongName(name: String): List<Tab>

    @Query("SELECT * FROM tabs WHERE song_id = :songId AND tab_access_type = '${Tab.LOCAL_AUTHOR_ACCESS_TYPE}'")
    suspend fun getAuthoredTabsBySongId(songId: String): List<Tab>

    @Query("SELECT note FROM local_tab_personal_data WHERE tab_id = :tabId")
    suspend fun getLocalNote(tabId: String): String?

    @Query("SELECT stars FROM local_tab_personal_data WHERE tab_id = :tabId")
    suspend fun getLocalRating(tabId: String): Int?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun ensurePersonalData(data: LocalTabPersonalData)

    @Query("UPDATE local_tab_personal_data SET note = :note WHERE tab_id = :tabId")
    suspend fun setLocalNote(tabId: String, note: String?)

    @Query("UPDATE local_tab_personal_data SET stars = :stars WHERE tab_id = :tabId")
    suspend fun setLocalRating(tabId: String, stars: Int)

    @Query("DELETE FROM local_tab_personal_data WHERE tab_id = :tabId")
    suspend fun deletePersonalData(tabId: String)

    @Query("SELECT id FROM tabs WHERE tab_access_type = 'local_file'")
    suspend fun getImportedTabIds(): List<String>

    @Query("SELECT EXISTS(SELECT 1 FROM tabs WHERE id = :tabId AND tab_access_type = 'local_file')")
    suspend fun isImportedTab(tabId: String): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM playlist_entry WHERE playlist_id = -3 AND tab_id = :tabId)")
    suspend fun hasLocalFileEntry(tabId: String): Boolean

    @Query("DELETE FROM chord_variation WHERE id LIKE 'local-%'")
    suspend fun deleteLocalShapes()

    @Query("SELECT * FROM preferences ORDER BY name")
    suspend fun getAllPreferences(): List<Preference>

    @Query("SELECT play_history.tab_id AS tabId, play_history.played_at AS playedAt, tabs.song_name AS songName, tabs.artist_name AS artistName FROM play_history LEFT JOIN tabs ON tabs.id = play_history.tab_id ORDER BY play_history.played_at, play_history.id")
    suspend fun getPlayHistoryExport(): List<PlayHistoryExport>

    @Query("""
        SELECT tab_local_data.tab_id AS tabId, COALESCE(tabs.song_id, '') AS songId,
            COALESCE(tabs.song_name, '') AS songName, COALESCE(tabs.artist_name, '') AS artistName,
            tab_local_data.column_count AS columnCount,
            tab_local_data.column_count_set AS columnCountSet, tab_settings.font_size_sp AS textSizeSp,
            tab_local_data.default_transpose AS defaultTranspose, tab_local_data.favorite_transpose AS favoriteTranspose,
            tab_local_data.favorite_transposes AS favoriteTransposes, tab_local_data.current_capo AS currentCapo,
            tab_local_data.original_transpose AS originalTranspose, tab_local_data.tempo AS tempo,
            tab_local_data.rhythm AS rhythm, tab_settings.autoscroll_slider_position AS autoscrollSlider,
            tab_local_data.tags AS tags, tab_local_data.language AS language, tab_local_data.song_description AS description
        FROM tab_local_data
        LEFT JOIN tabs ON tabs.id = tab_local_data.tab_id
        LEFT JOIN tab_settings ON tab_settings.tab_id = tab_local_data.tab_id
        WHERE tab_local_data.column_count_set != 0 OR tab_local_data.default_transpose != 0
            OR tab_local_data.favorite_transpose IS NOT NULL OR tab_local_data.favorite_transposes != ''
            OR tab_local_data.current_capo IS NOT NULL OR tab_local_data.original_transpose != 0
            OR tab_local_data.tempo != '' OR tab_local_data.rhythm != '' OR tab_local_data.tags != ''
            OR tab_local_data.language != '' OR tab_local_data.song_description != ''
            OR tab_settings.font_size_sp IS NOT NULL OR tab_settings.autoscroll_slider_position IS NOT NULL
        UNION ALL
        SELECT tab_settings.tab_id AS tabId, COALESCE(tabs.song_id, '') AS songId,
            COALESCE(tabs.song_name, '') AS songName, COALESCE(tabs.artist_name, '') AS artistName,
            1 AS columnCount, 0 AS columnCountSet,
            tab_settings.font_size_sp AS textSizeSp, 0 AS defaultTranspose, NULL AS favoriteTranspose,
            '' AS favoriteTransposes, NULL AS currentCapo, 0 AS originalTranspose, '' AS tempo, '' AS rhythm,
            tab_settings.autoscroll_slider_position AS autoscrollSlider, '' AS tags, '' AS language, '' AS description
        FROM tab_settings
        LEFT JOIN tabs ON tabs.id = tab_settings.tab_id
        LEFT JOIN tab_local_data ON tab_local_data.tab_id = tab_settings.tab_id
        WHERE tab_local_data.tab_id IS NULL AND (tab_settings.font_size_sp IS NOT NULL OR tab_settings.autoscroll_slider_position IS NOT NULL)
        ORDER BY songName, artistName, tabId
    """)
    suspend fun getSongSettingsExportRows(): List<SongSettingsExportRow>

    @Transaction
    suspend fun getSongSettingsExport(): List<SongSettingsExport> =
        getSongSettingsExportRows().map { it.toExport() }

    @Query("SELECT tab_id AS tabId, note, stars FROM local_tab_personal_data ORDER BY tab_id")
    suspend fun getPersonalDataExport(): List<PersonalDataExport>

    @Query("""
        SELECT tabs.id AS tabId, tabs.song_id AS songId, tabs.song_name AS songName,
            tabs.song_genre AS songGenre, tabs.artist_name AS artistName, tabs.artist_id AS artistId,
            tabs.type AS type, tabs.part AS part, tabs.version AS version, tabs.tonality_name AS tonalityName,
            tabs.version_description AS versionDescription, tabs.difficulty AS difficulty, tabs.tuning AS tuning,
            tabs.capo AS capo, tabs.contributor_user_name AS contributorUserName, tabs.content AS content,
            COALESCE(tab_local_data.song_description, '') AS description
        FROM tabs LEFT JOIN tab_local_data ON tab_local_data.tab_id = tabs.id
        WHERE tab_access_type IN ('${Tab.LOCAL_AUTHOR_ACCESS_TYPE}', 'local_file', 'local_edit')
        ORDER BY song_name, artist_name, id
    """)
    suspend fun getAuthoredTabsExport(): List<AuthoredTabExport>
}

/** Projection used to match versions by folded title and artist without changing the tabs schema. */
data class TabSong(
    @ColumnInfo(name = "id") val tabId: String,
    @ColumnInfo(name = "song_id") val songId: String,
    @ColumnInfo(name = "song_name") val songName: String,
    @ColumnInfo(name = "artist_name") val artistName: String,
    @ColumnInfo(name = "in_playlist") val inPlaylist: Boolean,
)

/** A downloaded tab with its local search metadata and optional playlist membership. */
data class LocalSongSearchRow(
    @Embedded val tab: Tab,
    @Embedded val localData: TabLocalData?,
    @ColumnInfo(name = "entry_id") val entryId: Int?,
    @ColumnInfo(name = "playlist_id") val playlistId: Int?,
)
