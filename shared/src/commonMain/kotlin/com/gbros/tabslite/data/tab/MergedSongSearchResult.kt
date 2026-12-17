package com.gbros.tabslite.data.tab

import com.gbros.tabslite.utilities.foldForSearch

/** What versions of the same song share, regardless of case, diacritics, and punctuation. */
fun songKey(songName: String, artistName: String): Pair<String, String> =
    foldForSearch(songName) to foldForSearch(artistName)

/** A result standing for every row sharing one [songKey]. */
data class MergedSongSearchResult(val tab: Tab, val origins: List<TabOrigin>, val versionCount: Int) {
    companion object {
        /** Retains the first result for each song along with all its origins in first appearance order. */
        fun merge(results: List<Tab>): List<MergedSongSearchResult> = results
            .groupBy { songKey(it.songName, it.artistName) }
            .values
            .map { rows ->
                MergedSongSearchResult(
                    tab = rows.first(),
                    origins = rows.map { it.origin }.distinct(),
                    // Each catalogue song's version total is doubled on the wire and repeated per row.
                    versionCount = rows.groupBy { it.songId }.values.sumOf { maxOf(1, it.maxOf { tab -> tab.versionsCount } / 2) },
                )
            }
    }
}
