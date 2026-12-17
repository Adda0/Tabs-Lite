package com.gbros.tabslite.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "local_song")
data class LocalSong(
    @PrimaryKey @ColumnInfo(name = "song_id") val songId: String,
    @ColumnInfo(name = "song_name") val songName: String,
    @ColumnInfo(name = "artist_id") val artistId: String,
    @ColumnInfo(name = "artist_name") val artistName: String,
    @ColumnInfo(name = "song_genre") val genre: String,
)

@Entity(tableName = "local_tab_personal_data")
data class LocalTabPersonalData(
    @PrimaryKey @ColumnInfo(name = "tab_id") val tabId: String,
    val note: String? = null,
    val stars: Int? = null,
)
