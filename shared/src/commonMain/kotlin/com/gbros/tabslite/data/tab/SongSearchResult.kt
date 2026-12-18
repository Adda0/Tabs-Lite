package com.gbros.tabslite.data.tab

/**
 * One song in search results
 *
 * @property song a version of the song, for its name, artist and ID
 * @property typeCounts how many versions of each type the results so far include, in [TabType] order
 */
data class SongSearchResult(
    val song: Tab,
    val typeCounts: Map<TabType, Int>,
    val origins: List<TabOrigin> = listOf(song.origin),
    val versionCount: Int = song.versionsCount,
) {
    /**
     * The type to open the song's versions at: the first type it has
     */
    val firstType: TabType? get() = typeCounts.keys.firstOrNull()

    companion object {
        /**
         * Group search results by song, keeping the order songs first appear in. Tabs of types the
         * app can't show are left out, and so is a song with none it can show.
         */
        fun groupBySong(tabs: List<Tab>): List<SongSearchResult> {
            val distinct = tabs.filter { it.tabType != null }.distinctBy { it.tabId }
            val merged = MergedSongSearchResult.merge(distinct).associateBy { songKey(it.tab.songName, it.tab.artistName) }
            return distinct.groupBy { songKey(it.songName, it.artistName) }.map { (key, versions) ->
                val counts = versions.groupingBy { it.tabType!! }.eachCount()
                val summary = merged.getValue(key)
                SongSearchResult(
                    song = summary.tab,
                    typeCounts = TabType.entries.filter { it in counts }.associateWith { counts.getValue(it) },
                    origins = summary.origins,
                    versionCount = maxOf(counts.values.sum(), summary.versionCount),
                )
            }
        }
    }
}
