package com.gbros.tabslite.data

import androidx.room.Dao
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

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfMissing(data: TabLocalData)

    @Query("UPDATE tab_local_data SET column_count = :count, column_count_set = 1 WHERE tab_id = :tabId")
    suspend fun updateColumnCount(tabId: String, count: Int)

    @Transaction
    suspend fun setColumnCount(tabId: String, count: Int) {
        insertIfMissing(TabLocalData(tabId))
        updateColumnCount(tabId, count.coerceAtLeast(Preference.DEFAULT_COLUMN_COUNT))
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
}
