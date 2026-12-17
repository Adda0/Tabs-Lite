package com.gbros.tabslite.data.tab

import com.gbros.tabslite.data.chord.NoteNames

/** Whether the two offsets sound the same, even if they differ by whole octaves. */
fun isSameTransposition(a: Int?, b: Int?): Boolean = a != null && b != null && a.mod(12) == b.mod(12)

internal val writtenChordTag = Regex("\\{ch:($CHORD_TAG_NAME)\\}")
private val firstChordKey = Regex("^([A-Ha-h][#b♯♭]?)(m(?!aj))?")

/** The given key, or the root and mode of the first written chord (`{ch:Am7}` → `Am`). */
fun keyOrFirstChord(key: String, content: String): String {
    if (key.isNotBlank()) return key
    return writtenChordTag.findAll(content).firstNotNullOfOrNull { tag ->
        val chord = stripChordLookupDecorations(tag.groupValues[1]).removePrefix("/")
        firstChordKey.find(chord)?.let { it.groupValues[1].replaceFirstChar(Char::uppercaseChar) + it.groupValues[2] }
    }.orEmpty()
}

/** The highest capo fret the capo buttons go to. */
const val MAX_CAPO = 11

/** A song's chord shape offset and capo; it sounds [transpose] + [capo] semitones above the written shapes. */
data class FavoriteKey(val transpose: Int, val capo: Int, val best: Boolean = false) {
    fun sameAs(transpose: Int, capo: Int): Boolean = isSameTransposition(this.transpose, transpose) && this.capo == capo
}

/** Room stores comma-separated `transpose@capo` pairs with a trailing `*` on the best one. */
fun parseFavoriteKeys(text: String, defaultCapo: Int): List<FavoriteKey> = text.split(',').mapNotNull { raw ->
    val entry = raw.trim()
    val pair = entry.removeSuffix("*")
    val transpose = pair.substringBefore('@').toIntOrNull() ?: return@mapNotNull null
    val capo = pair.substringAfter('@', "").toIntOrNull() ?: defaultCapo
    FavoriteKey(transpose, capo, entry.endsWith('*'))
}

fun formatFavoriteKeys(favorites: List<FavoriteKey>): String =
    favorites.joinToString(",") { "${it.transpose}@${it.capo}" + if (it.best) "*" else "" }

internal fun TabLocalData?.favoriteKeys(writtenCapo: Int): List<FavoriteKey> {
    if (this == null) return emptyList()
    val favorites = parseFavoriteKeys(favoriteTransposes, writtenCapo)
    val best = favoriteTranspose ?: return favorites
    if (favorites.any { it.best }) return favorites
    // Early databases stored the best transposition separately and had no capo on the favorite.
    val index = favorites.indexOfFirst { it.sameAs(best, writtenCapo) }
    return if (favorites.isEmpty()) listOf(FavoriteKey(best, writtenCapo, best = true))
    else favorites.mapIndexed { i, key -> if (i == index) key.copy(best = true) else key }
}

private fun keyPitchClass(key: String): Int? {
    val normalized = key.trimStart().replaceFirstChar { if (it.equals('H', ignoreCase = true)) 'B' else it.uppercaseChar() }
    return NoteNames.noteAt(normalized)?.first
}

/** The shorter interval from [fromKey] to [toKey] (-5..+6), or null if either key is unknown. */
fun transposeBetweenKeys(fromKey: String, toKey: String): Int? {
    val from = keyPitchClass(fromKey) ?: return null
    val to = keyPitchClass(toKey) ?: return null
    val up = (to - from).mod(12)
    return if (up > 6) up - 12 else up
}
