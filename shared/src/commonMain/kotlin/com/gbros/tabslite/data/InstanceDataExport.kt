package com.gbros.tabslite.data

import com.gbros.tabslite.data.playlist.Playlist
import com.gbros.tabslite.data.playlist.SelfContainedPlaylist
import kotlin.time.Clock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The data this device keeps beside downloaded songs, with song IDs and names as references. */
@Serializable
data class InstanceDataExport(
    val formatVersion: Int,
    /** Unix time in milliseconds. */
    val exportedAt: Long,
    /** Every stored preference by its stored name and value. */
    val preferences: Map<String, String>,
    /** Every recorded play, oldest first. */
    val playHistory: List<PlayHistoryExport>,
    /** Every tab with a per-song choice or local song file header. */
    val songSettings: List<SongSettingsExport>,
    /** Favorites, then the user's playlists, in their stored order. */
    val playlists: List<SelfContainedPlaylist>,
    /** Notes and personal ratings, kept separately from the original songSettings shape. */
    val personalData: List<PersonalDataExport>,
    /** Only content authored on this device, never downloaded tab content. */
    val authoredTabs: List<AuthoredTabExport>,
) {
    fun encode(): String = json.encodeToString(this)

    companion object {
        const val FORMAT_VERSION = 1
        const val FILE_NAME = "tabslite_app_data.json"

        private val json = Json { prettyPrint = true }

        suspend fun fromDatabase(database: AppDatabase, exportedAt: Long = Clock.System.now().toEpochMilliseconds()) = InstanceDataExport(
            formatVersion = FORMAT_VERSION,
            exportedAt = exportedAt,
            preferences = database.localDataAccess().getAllPreferences().associate { it.name to it.value },
            playHistory = database.localDataAccess().getPlayHistoryExport(),
            songSettings = database.localDataAccess().getSongSettingsExport(),
            playlists = database.playlistsForExport(),
            personalData = database.localDataAccess().getPersonalDataExport(),
            authoredTabs = database.localDataAccess().getAuthoredTabsExport(),
        )
    }
}

/** One play; song name and artist are null when the song is no longer in the database. */
@Serializable
data class PlayHistoryExport(
    val tabId: String,
    val playedAt: Long,
    val songName: String?,
    val artistName: String?,
)

/** One tab's settings, combining TabLocalData with upstream's TabSettings. */
@Serializable
data class SongSettingsExport(
    val tabId: String,
    val songId: String,
    val songName: String,
    val artistName: String,
    val columnCount: Int,
    val columnCountSet: Boolean,
    val textSizeSp: Float?,
    val defaultTranspose: Int,
    val favoriteTranspose: Int?,
    val favoriteTransposes: String,
    val currentCapo: Int?,
    val originalTranspose: Int,
    val tempo: String,
    val rhythm: String,
    val autoscrollSlider: Float?,
    val tags: String,
    val language: String,
    /** The song's description from its local file, blank if none. */
    val description: String = "",
)

@Serializable
data class PersonalDataExport(
    val tabId: String,
    val note: String?,
    val stars: Int?,
)

@Serializable
data class AuthoredTabExport(
    val tabId: String,
    val songId: String,
    val songName: String,
    val songGenre: String,
    val artistName: String,
    val artistId: String,
    val type: String,
    val part: String,
    val version: Int,
    val tonalityName: String,
    val versionDescription: String,
    val difficulty: String,
    val tuning: String,
    val capo: Int,
    val contributorUserName: String,
    val content: String,
    /** The description header of a local song file, blank if none. */
    val description: String,
)

/** Row produced by a LEFT JOIN of TabLocalData with a tab's saved and display settings. */
data class SongSettingsExportRow(
    val tabId: String,
    val songId: String,
    val songName: String,
    val artistName: String,
    val columnCount: Int,
    val columnCountSet: Boolean,
    val textSizeSp: Float?,
    val defaultTranspose: Int,
    val favoriteTranspose: Int?,
    val favoriteTransposes: String,
    val currentCapo: Int?,
    val originalTranspose: Int,
    val tempo: String,
    val rhythm: String,
    val autoscrollSlider: Float?,
    val tags: String,
    val language: String,
    val description: String,
)

fun SongSettingsExportRow.toExport() = SongSettingsExport(
    tabId, songId, songName, artistName, columnCount, columnCountSet, textSizeSp,
    defaultTranspose, favoriteTranspose, favoriteTransposes, currentCapo, originalTranspose,
    tempo, rhythm, autoscrollSlider, tags, language, description,
)

/** Favorites followed by the user's playlists, with linked entries in playlist order. */
internal suspend fun AppDatabase.playlistsForExport(): List<SelfContainedPlaylist> {
    val favorites = Playlist(
        playlistId = Playlist.FAVORITES_PLAYLIST_ID,
        userCreated = false,
        title = DefaultData.FAVORITES_TITLE,
        dateCreated = 0,
        dateModified = 0,
        description = "",
    )
    return (listOf(favorites) + dataAccess().getPlaylists()).map { playlist ->
        val entries = dataAccess().getOrderedEntriesInPlaylist(playlist.playlistId).map {
            SelfContainedPlaylist.Entry(it.tabId, it.transpose)
        }
        SelfContainedPlaylist(playlist, entries)
    }
}
