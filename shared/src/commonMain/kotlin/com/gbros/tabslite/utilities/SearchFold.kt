package com.gbros.tabslite.utilities

import kotlin.concurrent.atomics.AtomicIntArray

/** Fold case and diacritics, drop apostrophes, and collapse other punctuation into spaces. */
internal fun foldForSearch(text: String, positions: IntArray? = null): String = buildString(text.length) {
    var pendingSpace = -1
    for (i in text.indices) {
        val c = text[i]
        if (c == '\'' || c == '’' || c.isSearchMark()) continue
        val folded = foldSearchChar(c)
        if (folded.isLetterOrDigit()) {
            if (pendingSpace != -1) {
                positions?.set(length, pendingSpace)
                append(' ')
                pendingSpace = -1
            }
            positions?.set(length, i)
            append(folded)
        } else if (isNotEmpty() && pendingSpace == -1) {
            pendingSpace = i
        }
    }
}

internal fun Char.isSearchMark(): Boolean = code >= 128 && when (category) {
    CharCategory.NON_SPACING_MARK, CharCategory.COMBINING_SPACING_MARK, CharCategory.ENCLOSING_MARK -> true
    else -> false
}

private val foldedChars by lazy { AtomicIntArray(Char.MAX_VALUE.code + 1) }

private fun foldSearchChar(c: Char): Char {
    if (c.code < 128) return c.lowercaseChar()
    val cached = foldedChars.loadAt(c.code)
    if (cached != 0) return cached.toChar()
    val folded = canonicalBase(c).lowercaseChar()
    foldedChars.storeAt(c.code, folded.code)
    return folded
}

/** The first UTF-16 code unit of the canonical decomposition of [c]. */
internal expect fun canonicalBase(c: Char): Char
