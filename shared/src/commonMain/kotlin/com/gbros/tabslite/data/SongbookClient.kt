package com.gbros.tabslite.data

import com.gbros.tabslite.data.tab.Tab
import com.gbros.tabslite.data.tab.TabLocalData
import com.gbros.tabslite.utilities.AppLog
import com.gbros.tabslite.utilities.DownloadedSong
import com.gbros.tabslite.utilities.NotFoundException
import com.gbros.tabslite.utilities.SongPageException
import com.gbros.tabslite.utilities.SongSearchHit
import com.gbros.tabslite.utilities.SongSource
import com.gbros.tabslite.utilities.SongSources
import com.gbros.tabslite.utilities.TAG
import com.gbros.tabslite.utilities.TabsBackend
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.supervisorScope
import kotlinx.io.IOException

/** The stored rows produced by downloading every version on one songbook page. */
data class SongbookDownload(val tabs: List<Tab>, val localData: List<TabLocalData>)

/** Public songbook reads, isolated so one unsupported or failing site doesn't hide the others. */
class SongbookClient(
    private val searchSource: suspend (SongSource, String) -> List<SongSearchHit> = SongSources::search,
    private val downloadPage: suspend (String) -> List<DownloadedSong> = SongSources::download,
) {
    suspend fun search(query: String): List<Tab> = supervisorScope {
        SongSource.entries.map { source ->
            async {
                try {
                    searchSource(source, query).map { it.toTab() }
                } catch (ex: CancellationException) {
                    throw ex
                } catch (ex: Exception) {
                    // Kytaristka has no supported search endpoint; other sites can still answer.
                    AppLog.i(TAG, "Songbook search unavailable on ${source.siteName}: ${ex.message}")
                    emptyList()
                }
            }
        }.awaitAll().flatten()
    }

    suspend fun download(tabId: String): SongbookDownload {
        val versions = try {
            downloadPage(tabId)
        } catch (ex: NotFoundException) {
            throw ex
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: SongPageException) {
            throw TabsBackend.TabFetchException("Song $tabId could not be read from its site", ex)
        } catch (ex: IOException) {
            throw TabsBackend.NoInternetException("Could not download song $tabId. ${ex.message}", ex)
        } catch (ex: Exception) {
            throw TabsBackend.TabFetchException("Song $tabId could not be read from its site", ex)
        }
        val tabs = versions.map { it.toTab() }
        if (tabs.none { it.tabId == tabId }) {
            throw NotFoundException("Song $tabId not found on its site: the page has ${tabs.size} versions")
        }
        return SongbookDownload(
            tabs = tabs,
            localData = versions.map { TabLocalData(tabId = it.song.tabId, tempo = it.tempo) },
        )
    }
}

private fun SongSearchHit.toTab(): Tab {
    val page = song.copy(version = 0)
    return Tab(
        tabId = song.tabId,
        songId = page.tabId,
        songName = songName,
        artistName = artistName,
        type = "Chords",
        versionsCount = 2,
        contributorUserName = song.source.siteName,
        versionDescription = song.pageUrl,
    )
}

private fun DownloadedSong.toTab(): Tab = Tab(
    tabId = song.tabId,
    songId = song.copy(version = 0).tabId,
    songName = songName,
    artistName = artistName,
    type = "Chords",
    version = if (versionCount > 1) song.version + 1 else 0,
    versionsCount = 2 * versionCount,
    contributorUserName = song.source.siteName,
    versionDescription = song.pageUrl,
    tonalityName = key,
    capo = capo,
    content = content,
)
