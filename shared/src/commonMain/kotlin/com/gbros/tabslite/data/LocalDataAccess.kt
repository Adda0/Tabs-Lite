package com.gbros.tabslite.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.gbros.tabslite.data.tab.TabLocalData
import kotlinx.coroutines.flow.Flow

/**
 * Reads and writes the data only this device has about songs: [TabLocalData] and [PlayHistory].
 * Kept apart from [DataAccess] so upstream's DAO stays as upstream has it.
 */
@Dao
interface LocalDataAccess {
    @Query("SELECT * FROM tab_local_data WHERE tab_id = :tabId")
    fun observeTabLocalData(tabId: String): Flow<TabLocalData?>

    @Query("SELECT * FROM tab_local_data WHERE tab_id = :tabId")
    suspend fun getTabLocalData(tabId: String): TabLocalData?

    @Query("SELECT * FROM tab_local_data WHERE tab_id IN (:tabIds)")
    suspend fun getTabLocalData(tabIds: List<String>): List<TabLocalData>

    @Upsert
    suspend fun upsert(data: TabLocalData)

    @Upsert
    suspend fun upsertAll(data: List<TabLocalData>)

    @Query("DELETE FROM tab_local_data WHERE tab_id = :tabId")
    suspend fun deleteTabLocalData(tabId: String)
}
