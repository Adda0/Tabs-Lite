package com.gbros.tabslite.utilities

import com.gbros.tabslite.data.tab.Tab
import com.gbros.tabslite.data.tab.TabLocalData
import com.gbros.tabslite.data.tab.stripChordMarkup

private const val MAX_RESULTS = 20
private const val SNIPPET_LEAD = 24

/** A matching lyrics line and the ranges in [text] to highlight. */
data class SearchSnippet(val text: String, val highlights: List<IntRange>)

/** A local search hit, with a [snippet] only when the lyrics matched. */
data class LocalSearchResult(val tab: Tab, val snippet: SearchSnippet? = null, val localData: TabLocalData? = null)

/**
 * Fuzzy full-text search of the supplied tabs (only downloaded and local tabs should be indexed).
 * Query filters (`#tag`, `@artist`, `=title`, `lang:cz`) accept a bare token or a quoted value.
 * Title matches outrank artist matches, then lyrics; in each field a whole phrase outranks
 * individual words. Only the best-scoring version of each song ID is suggested.
 */
class LocalSongSearchIndex(tabs: List<Tab>, localDataByTabId: Map<String, TabLocalData> = emptyMap()) {
    private class Entry(val tab: Tab, val localData: TabLocalData?) {
        val name = foldForSearch(tab.songName)
        val artist = foldForSearch(tab.artistName)
        val heading = "$name $artist"
        val text = foldForSearch(stripChordMarkup(tab.content))
        val tags = localData?.tags?.let(::storedTagKeys).orEmpty()
    }

    private class Ranked(val group: Int, val score: Double, val entry: Entry)

    private val entries = tabs.map { Entry(it, localDataByTabId[it.tabId]) }

    fun search(query: String): List<LocalSearchResult> {
        val tags = mutableListOf<String>()
        val titles = mutableListOf<String>()
        val artists = mutableListOf<String>()
        val languages = mutableListOf<String>()
        val text = filterToken.replace(query) { match ->
            val value = match.groups[2]?.value ?: match.groupValues[3]
            when (match.groupValues[1]) {
                "#" -> tagKey(value).takeIf { it.isNotEmpty() }?.let(tags::add)
                "@" -> foldForSearch(value).takeIf { it.isNotEmpty() }?.let(artists::add)
                "=" -> foldForSearch(value).takeIf { it.isNotEmpty() }?.let(titles::add)
                "lang:" -> value.trim().lowercase().takeIf { it.isNotEmpty() }?.let(languages::add)
            }
            " "
        }
        val phrase = foldForSearch(text)
        if (phrase.isEmpty() && tags.isEmpty() && titles.isEmpty() && artists.isEmpty() && languages.isEmpty()) return emptyList()
        val words = if (phrase.isEmpty()) emptyList() else phrase.split(' ').distinct()
        val id = text.trim()

        return entries.mapNotNull { entry ->
            if (!entry.tags.containsAllTagKeys(tags)) return@mapNotNull null
            if (titles.any { !filterMatches(entry.name, it) }) return@mapNotNull null
            if (artists.any { !filterMatches(entry.artist, it) }) return@mapNotNull null
            if (languages.any { it != entry.localData?.language }) return@mapNotNull null
            if (phrase.isEmpty()) return@mapNotNull Ranked(0, 0.0, entry)
            if (entry.tab.tabId == id) return@mapNotNull Ranked(0, 2.0, entry)
            val nameScore = matchScore(entry.name, words, phrase)
            if (nameScore > 0.0) return@mapNotNull Ranked(0, nameScore, entry)
            val artistScore = matchScore(entry.artist, words, phrase)
            if (artistScore > 0.0) return@mapNotNull Ranked(1, artistScore, entry)
            if (words.all { entry.heading.contains(it) }) {
                return@mapNotNull Ranked(1, matchScore(entry.heading, words, phrase), entry)
            }
            val textScore = matchScore(entry.text, words, phrase)
            if (textScore > 0.0) return@mapNotNull Ranked(2, textScore, entry)
            null
        }.sortedWith(compareBy<Ranked> { it.group }.thenByDescending { it.score })
            .asSequence()
            .distinctBy { it.entry.tab.songId }
            .take(MAX_RESULTS)
            .map { match ->
                val entry = match.entry
                val snippet = if (match.group == 2) findSnippet(entry.tab.content, phrase, words) else null
                LocalSearchResult(entry.tab, snippet, entry.localData)
            }.toList()
    }
}

private val filterToken = Regex("""(?<!\S)([@#=]|lang:)\s*(?:"([^"]*)"|(\S+))""")

private fun filterMatches(text: String, filter: String): Boolean =
    text.contains(filter) || filter.splitToSequence(' ').all { text.contains(it) }

/** Matches letters in order within a word with the same initial, e.g. `tday` in `today`. */
private fun fuzzyWordMatch(text: String, word: String): Boolean =
    word.length > 1 && text.splitToSequence(' ').any { candidate ->
        if (candidate.first() != word.first()) return@any false
        var i = 0
        for (c in candidate) {
            if (c == word[i] && ++i == word.length) return@any true
        }
        false
    }

private fun matchScore(text: String, words: List<String>, phrase: String): Double {
    if (text.isEmpty()) return 0.0
    if (text.contains(phrase)) return 2.0
    return words.count { text.contains(it) || fuzzyWordMatch(text, it) }.toDouble() / words.size
}

/** The lyrics line with the most literal matches, preferring a line with the whole phrase. */
private fun findSnippet(content: String, phrase: String, words: List<String>): SearchSnippet? {
    var best: String? = null
    var bestScore = 0
    for (line in stripChordMarkup(content).lineSequence()) {
        val folded = foldForSearch(line)
        val score = words.count { folded.contains(it) } + if (folded.contains(phrase)) words.size else 0
        if (score > bestScore) {
            best = line
            bestScore = score
        }
    }
    val line = best ?: return null

    val positions = IntArray(line.length)
    val folded = foldForSearch(line, positions)
    val highlights = buildList {
        for (word in words) {
            var start = folded.indexOf(word)
            while (start >= 0) {
                var end = positions[start + word.lastIndex] + 1
                while (end < line.length && line[end].isSearchMark()) end++
                add(positions[start] until end)
                start = folded.indexOf(word, start + 1)
            }
        }
    }.sortedBy { it.first }

    var start = line.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)
    val firstMatch = highlights.firstOrNull()?.first ?: start
    var prefix = ""
    if (firstMatch - start > SNIPPET_LEAD) {
        val wordStart = line.indexOf(' ', firstMatch - SNIPPET_LEAD) + 1
        start = if (wordStart in 1..firstMatch) wordStart else firstMatch
        prefix = "…"
    }
    val shift = prefix.length - start
    return SearchSnippet(
        text = prefix + line.substring(start).trimEnd(),
        highlights = highlights.filter { it.first >= start }.map { (it.first + shift)..(it.last + shift) },
    )
}
