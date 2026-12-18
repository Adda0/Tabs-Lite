package com.gbros.tabslite.data

import com.gbros.tabslite.data.servertypes.SongRequestType
import com.gbros.tabslite.data.servertypes.TabEditRequestType
import com.gbros.tabslite.data.servertypes.TabRequestType
import com.gbros.tabslite.data.tab.Tab
import com.gbros.tabslite.utilities.AccessDeniedException
import com.gbros.tabslite.utilities.NotFoundException
import com.gbros.tabslite.utilities.RatingResult
import com.gbros.tabslite.utilities.SongSources
import com.gbros.tabslite.utilities.TabsBackend
import kotlin.time.Clock
import kotlin.uuid.Uuid

/** Keeps the device's writes in Room and delegates public reads to the proxy. */
class LocalTabsBackend(
    private val proxy: TabsBackend,
    database: AppDatabase,
    private val clock: Clock = Clock.System,
    private val songbooks: SongbookClient = SongbookClient(),
) : TabsBackend by proxy {
    private val tabs = database.dataAccess()
    private val local = database.localDataAccess()

    override suspend fun fetchTab(tabId: String): Tab {
        if (SongSources.sourceOf(tabId) != null) return downloadSongbook(tabId).tabs.first { it.tabId == tabId }
        if (tabId.startsWith(TAB_PREFIX)) return ownedTab(tabId)
        if (looksLikeLegacyId(tabId)) {
            tabs.getTabs(listOf(tabId)).firstOrNull(::isOwned)?.let { return it }
        }
        return proxy.fetchTab(tabId)
    }

    override suspend fun fetchTabs(tabIds: List<String>): List<Tab> {
        val songbookTabs = tabIds.filter { SongSources.sourceOf(it) != null }.flatMap { downloadSongbook(it).tabs }
        val ownIds = tabIds.filter { it.startsWith(TAB_PREFIX) || looksLikeLegacyId(it) }
        val own = if (ownIds.isEmpty()) emptyList() else tabs.getTabs(ownIds).filter(::isOwned)
        val publicIds = tabIds.filterNot { id -> SongSources.sourceOf(id) != null || id.startsWith(TAB_PREFIX) || own.any { it.tabId == id } }
        return withPublicTabs(own + songbookTabs) { if (publicIds.isEmpty()) emptyList() else proxy.fetchTabs(publicIds) }
            .ifEmpty { throw NotFoundException("No matching tabs") }
    }

    override suspend fun fetchTabsBySongId(songId: String): List<Tab> {
        if (SongSources.sourceOf(songId) != null) return downloadSongbook(songId).tabs
        val own = local.getAuthoredTabsBySongId(songId)
        return if (songId.startsWith(SONG_PREFIX) || (looksLikeLegacyId(songId) && own.isNotEmpty())) {
            own
        } else {
            withPublicTabs(own) { proxy.fetchTabsBySongId(songId) }
        }
    }

    override suspend fun fetchTabsBySongName(songName: String, allowPending: Boolean): List<Tab> =
        withPublicTabs(local.getAuthoredTabsBySongName(songName)) { proxy.fetchTabsBySongName(songName, allowPending) }

    private suspend fun downloadSongbook(tabId: String): SongbookDownload {
        val downloaded = songbooks.download(tabId)
        tabs.upsertAll(downloaded.tabs)
        local.saveDownloadedMetadata(downloaded.localData)
        return downloaded
    }

    private suspend fun withPublicTabs(own: List<Tab>, fetch: suspend () -> List<Tab>): List<Tab> {
        val public = try {
            fetch()
        } catch (ex: NotFoundException) {
            return own.ifEmpty { throw ex }
        } catch (ex: TabsBackend.NoInternetException) {
            return own.ifEmpty { throw ex }
        }
        return if (own.isEmpty()) public else own + public
    }

    override suspend fun createSong(song: SongRequestType): String {
        require(song.song_name.isNotBlank() && song.artist_name.isNotBlank() && song.artist_id.isNotBlank())
        local.findLocalSong(song.song_name, song.artist_id, song.song_genre)?.let { return it }
        val id = SONG_PREFIX + Uuid.random().toHexString()
        local.insertLocalSong(LocalSong(id, song.song_name, song.artist_id, song.artist_name, song.song_genre))
        return id
    }

    override suspend fun fetchSongDetails(songId: String): SongRequestType? {
        local.getLocalSong(songId)?.let {
            return SongRequestType(it.songId, it.songName, it.artistName, it.artistId, it.genre)
        }
        if (songId.startsWith(SONG_PREFIX)) return null
        local.getStoredSongTab(songId)?.let {
            return SongRequestType(it.songId, it.songName, it.artistName, it.artistId, it.songGenre)
        }
        return proxy.fetchSongDetails(songId)
    }

    override suspend fun fetchArtistId(artistName: String): String =
        local.findLocalArtist(artistName.trim()) ?: local.findStoredArtist(artistName.trim())
        ?: throw NotFoundException("No stored artist named $artistName")

    override suspend fun createArtist(artistName: String): String = "device-artist-${Uuid.random().toHexString()}"

    override suspend fun createTab(tab: TabRequestType, isPrivate: Boolean): Tab {
        val song = fetchSongDetails(tab.song_id) ?: throw NotFoundException("No song ${tab.song_id}")
        val saved = tab.toTab().copy(
            tabId = TAB_PREFIX + Uuid.random().toHexString(),
            songName = song.song_name,
            songGenre = song.song_genre,
            artistName = song.artist_name,
            artistId = song.artist_id,
            status = Tab.STATUS_PRIVATE,
            tabAccessType = Tab.LOCAL_AUTHOR_ACCESS_TYPE,
            date = clock.now().toEpochMilliseconds(),
            contributorUserId = LocalAccountAuth.UID,
            readers = listOf(LocalAccountAuth.UID),
            difficulty = tab.difficulty,
            tuning = tab.tuning,
            isTabMl = tab.is_tab_ml,
        )
        tabs.upsert(saved)
        return saved
    }

    override suspend fun updateOwnTab(update: TabEditRequestType) {
        val tab = ownedTab(update.tab_id)
        tabs.upsert(tab.copy(
            content = update.content,
            versionDescription = update.version_description,
            difficulty = update.difficulty,
            tuning = update.tuning,
            capo = update.capo,
        ))
    }

    override suspend fun deleteOwnTab(tabId: String) {
        ownedTab(tabId)
        tabs.deleteTab(tabId)
        local.deletePersonalData(tabId)
    }

    private suspend fun ownedTab(tabId: String): Tab {
        val tab = tabs.getTabs(listOf(tabId)).firstOrNull() ?: throw NotFoundException("No tab $tabId")
        if (!isOwned(tab)) throw AccessDeniedException("Not a tab owned by this device")
        return tab
    }

    private fun isOwned(tab: Tab) = tab.tabAccessType == Tab.LOCAL_AUTHOR_ACCESS_TYPE && tab.isWrittenBy(LocalAccountAuth.UID)

    private fun looksLikeLegacyId(id: String) = id.length == 36 && id[8] == '-' && id[13] == '-' && id[18] == '-' && id[23] == '-'

    override suspend fun fetchMyRating(tabId: String): Int? = local.getLocalRating(tabId)

    override suspend fun rateTab(tabId: String, stars: Int): RatingResult {
        require(stars in 1..5)
        val tab = tabs.getTabInstance(tabId)
        local.ensurePersonalData(LocalTabPersonalData(tabId))
        local.setLocalRating(tabId, stars)
        return RatingResult(tab.rating, tab.votes, stars)
    }

    override suspend fun fetchMyNote(tabId: String): String? = local.getLocalNote(tabId)

    override suspend fun saveMyNote(tabId: String, text: String) {
        if (text.isNotBlank()) local.ensurePersonalData(LocalTabPersonalData(tabId))
        local.setLocalNote(tabId, text.takeUnless(String::isBlank))
    }

    private companion object {
        const val TAB_PREFIX = "device-tab-"
        const val SONG_PREFIX = "device-song-"
    }
}
