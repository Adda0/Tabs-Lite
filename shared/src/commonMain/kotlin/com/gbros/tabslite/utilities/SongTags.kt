package com.gbros.tabslite.utilities

/** The comma-separated tags, trimmed, keeping the first spelling of each nonblank [tagKey]. */
fun parseTags(value: String): List<String> = tagsByKey(value).values.toList()

/** What spellings of a tag have in common, ignoring case, diacritics, and punctuation. */
fun tagKey(tag: String): String = foldForSearch(tag)

/** Whether every requested tag key is present, also matching parents (`rock` matches `rock.balady`). */
fun hasAllTags(tags: String, wantedKeys: Collection<String>): Boolean =
    wantedKeys.isEmpty() || storedTagKeys(tags).containsAllTagKeys(wantedKeys)

/** Every tag once with its first spelling, in canonical key order. */
fun allTags(tagLists: Iterable<String>): List<String> = buildMap {
    for (tags in tagLists) collectTags(tags)
}.toSortedTags()

internal fun storedTagKeys(tags: String): Set<String> = tagsByKey(tags).keys

internal fun Set<String>.containsAllTagKeys(wantedKeys: Collection<String>): Boolean =
    wantedKeys.all { wanted ->
        wanted in this || any { key -> key.length > wanted.length && key[wanted.length] == ' ' && key.startsWith(wanted) }
    }

private fun tagsByKey(tags: String): Map<String, String> = buildMap { collectTags(tags) }

private fun MutableMap<String, String>.collectTags(tags: String) {
    for (raw in tags.splitToSequence(',')) {
        val tag = raw.trim()
        val key = tagKey(tag)
        if (key.isNotEmpty() && key !in this) put(key, tag)
    }
}

private fun Map<String, String>.toSortedTags(): List<String> = entries.sortedBy { it.key }.map { it.value }
