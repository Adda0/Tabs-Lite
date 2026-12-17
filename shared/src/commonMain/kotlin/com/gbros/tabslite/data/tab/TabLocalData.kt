package com.gbros.tabslite.data.tab

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * What this device keeps about a tab beyond its downloaded fields: the user's per-song choices and
 * the extra headers of a local song file. Stored apart from [Tab], like [TabSettings], so replacing
 * a downloaded tab never resets it. A tab without a row has every default.
 */
@Entity(tableName = TabLocalDataTable.NAME)
data class TabLocalData(
    @PrimaryKey @ColumnInfo(name = "tab_id") val tabId: String,

    /** How many reflowing columns this song uses; only counts when [columnCountSet] */
    @ColumnInfo(name = "column_count") val columnCount: Int = 1,

    /** Whether [columnCount] was chosen for this song itself; otherwise the app-wide default applies */
    @ColumnInfo(name = "column_count_set") val columnCountSet: Boolean = false,

    /** The transposition for when this tab isn't in a playlist or favourited (whose entries keep their own) */
    @ColumnInfo(name = "default_transpose") val defaultTranspose: Int = 0,

    /** Chord shape transposition of the favourite that suits the user's voice best; see [favoriteTransposes] */
    @ColumnInfo(name = "favorite_transpose") val favoriteTranspose: Int? = null,

    /** The user's favourite ways to play this song, as written in a song file's `favorite_key` header */
    @ColumnInfo(name = "favorite_transposes") val favoriteTransposes: String = "",

    /** The capo the user plays with, or null for the written capo; sounds in key + transpose + capo */
    @ColumnInfo(name = "current_capo") val currentCapo: Int? = null,

    /** Chord shape transposition that, with the written capo, sounds in the original recording's key */
    @ColumnInfo(name = "original_transpose") val originalTranspose: Int = 0,

    /** Time signature and/or speed from a local song file's `tempo` header, blank if none */
    @ColumnInfo(name = "tempo") val tempo: String = "",

    /** The song's strumming patterns from its `rhythm` header, blank if none */
    @ColumnInfo(name = "rhythm") val rhythm: String = "",

    /** Tags from a local song file's `tags` header, comma-separated, blank if none */
    @ColumnInfo(name = "tags") val tags: String = "",

    /** The language of the song's words from a local song file's `language` header (`cz`, `en`), blank if none */
    @ColumnInfo(name = "language") val language: String = "",

    /** What a local song file's `description` header says about the song itself (its history, origin), blank if none */
    @ColumnInfo(name = "song_description") val description: String = "",
)

/**
 * The `tab_local_data` table, as Room creates it from [TabLocalData]
 */
object TabLocalDataTable {
    const val NAME = "tab_local_data"

    const val CREATE = "CREATE TABLE IF NOT EXISTS `$NAME` (`tab_id` TEXT NOT NULL, `column_count` INTEGER NOT NULL, " +
        "`column_count_set` INTEGER NOT NULL, `default_transpose` INTEGER NOT NULL, `favorite_transpose` INTEGER, " +
        "`favorite_transposes` TEXT NOT NULL, `current_capo` INTEGER, `original_transpose` INTEGER NOT NULL, " +
        "`tempo` TEXT NOT NULL, `rhythm` TEXT NOT NULL, `tags` TEXT NOT NULL, `language` TEXT NOT NULL, " +
        "`song_description` TEXT NOT NULL, PRIMARY KEY(`tab_id`))"
}
