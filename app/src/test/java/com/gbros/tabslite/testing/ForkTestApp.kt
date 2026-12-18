package com.gbros.tabslite.testing

import com.gbros.tabslite.data.SongbookClient
import com.gbros.tabslite.data.tab.Tab
import com.gbros.tabslite.data.tab.TabLocalData
import com.gbros.tabslite.utilities.DownloadedSong
import com.gbros.tabslite.utilities.NotFoundException
import com.gbros.tabslite.utilities.SongSearchHit
import com.gbros.tabslite.utilities.SongSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope

/** The fork's part of [TestApp]: the songbook sites, and whether [TestApp.settle] fires timers */
class ForkTestState {
    /** Songbook responses, replacing real site requests in search/source scenarios. */
    var songbookSearch: suspend (SongSource, String) -> List<SongSearchHit> = { _, _ -> emptyList() }
    var songbookDownload: suspend (String) -> List<DownloadedSong> = { id -> throw NotFoundException("No fake songbook $id") }
    internal val songbooks = SongbookClient(
        searchSource = { source, query -> songbookSearch(source, query) },
        downloadPage = { id -> songbookDownload(id) },
    )

    /** False leaves timers (e.g. the play history's) pending */
    internal var advanceTime = true
}

var TestApp.songbookSearch: suspend (SongSource, String) -> List<SongSearchHit>
    get() = fork.songbookSearch
    set(value) { fork.songbookSearch = value }

var TestApp.songbookDownload: suspend (String) -> List<DownloadedSong>
    get() = fork.songbookDownload
    set(value) { fork.songbookDownload = value }

/** Finish pending work; with [advanceTime] false, leave timers pending */
fun TestApp.settle(advanceTime: Boolean) = advancingTime(advanceTime) { settle() }

/** Open the tab as from search results or a link. Leave timers pending with [advanceTime] false. */
fun TestApp.newTabScreen(tabId: String, advanceTime: Boolean): TestTabScreen = advancingTime(advanceTime) { newTabScreen(tabId) }

private inline fun <T> TestApp.advancingTime(advanceTime: Boolean, block: () -> T): T {
    val before = fork.advanceTime
    fork.advanceTime = advanceTime
    try {
        return block()
    } finally {
        fork.advanceTime = before
    }
}

/** Store a downloaded/local row directly, including its device-owned search metadata. */
fun TestApp.storeDownloaded(tab: Tab, localData: TabLocalData? = null) {
    TestScope(dispatcher).launch {
        dataAccess.upsert(tab)
        if (localData != null) database.localDataAccess().upsert(localData)
    }
    settle()
}

@OptIn(ExperimentalCoroutinesApi::class)
fun TestApp.storedTabs(songId: String): List<Tab> {
    val result = TestScope(dispatcher).async { dataAccess.getTabsBySongId(songId).first() }
    settle()
    return result.getCompleted()
}

@OptIn(ExperimentalCoroutinesApi::class)
fun TestApp.storedLocalData(tabId: String): TabLocalData? {
    val result = TestScope(dispatcher).async { database.localDataAccess().getTabLocalData(tabId) }
    settle()
    return result.getCompleted()
}

fun TestApp.storeSongHeaders(data: TabLocalData) {
    TestScope(dispatcher).launch { database.localDataAccess().upsert(data) }
    settle()
}
