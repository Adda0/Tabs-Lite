package com.gbros.tabslite.data.chord

import com.gbros.tabslite.data.tab.splitChordDecorationPrefix
import com.gbros.tabslite.data.tab.stripChordLookupDecorations

internal object WrittenChord {
    private val czechMinor = Regex("^([A-G][#b♯♭]?)mi(?!n)")

    /** The spelling used for lookup, independently of how the writer decorated the chord. */
    fun englishName(chord: String): String {
        val name = stripChordLookupDecorations(chord.trim()).removePrefix("/")
        return if ('/' in name) name.split('/').joinToString("/", transform = ::englishPart) else englishPart(name)
    }

    private fun englishPart(part: String): String {
        val name = if (part.startsWith('H')) "B" + part.substring(1) else part
        return if ("mi" in name) czechMinor.replaceFirst(name, "$1m") else name
    }

    fun transpose(chord: String, halfSteps: Int, useFlats: Boolean): String =
        if ('/' in chord) chord.split('/').joinToString("/") { transposePart(it, halfSteps, useFlats) }
        else transposePart(chord, halfSteps, useFlats)

    private fun transposePart(part: String, halfSteps: Int, useFlats: Boolean): String {
        val (prefix, name) = splitChordDecorationPrefix(part)
        val shifted = Chord.transposeNote(name, halfSteps, useFlats)
        return prefix + if (name.startsWith('H') && shifted.startsWith('B') && shifted.getOrNull(1) != 'b' && shifted.getOrNull(1) != '#') {
            "H" + shifted.substring(1)
        } else shifted
    }
}
