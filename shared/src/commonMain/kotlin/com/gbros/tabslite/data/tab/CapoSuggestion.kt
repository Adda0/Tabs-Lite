package com.gbros.tabslite.data.tab

import com.gbros.tabslite.data.chord.WrittenChord

enum class ChordDifficulty { Easy, Medium, Hard }

/** Guitar chord shapes and capo that keep the same sounding key. */
data class CapoSuggestion(val transpose: Int, val capo: Int, val difficulty: Double) {
    val level: ChordDifficulty get() = when {
        difficulty < 0.5 -> ChordDifficulty.Easy
        difficulty < 1.5 -> ChordDifficulty.Medium
        else -> ChordDifficulty.Hard
    }
}

internal fun countChords(content: String): Map<String, Int> = writtenChordTag.findAll(content)
    .groupingBy { WrittenChord.englishName(it.groupValues[1]).replace('♯', '#').replace('♭', 'b') }
    .eachCount()

private val chordShapeDifficulty = listOf("C", "A", "G", "E", "D", "Am", "Em", "Dm").associateWith { 0.0 } +
    listOf(
        "E7", "A7", "D7", "G7", "C7", "Am7", "Em7", "Dm7",
        "Cmaj7", "Fmaj7", "Amaj7", "Dmaj7", "Emaj7", "Gmaj7",
        "Asus2", "Asus4", "Dsus2", "Dsus4", "Esus4", "Gsus4", "Csus2", "Csus4",
        "Cadd9", "Gadd9", "Dadd9", "Eadd9", "Aadd9",
        "A6", "D6", "E6", "G6", "C6", "Am6", "Dm6", "Em6", "Esus2", "E9", "Em9",
    ).associateWith { 0.2 } + mapOf("B7" to 0.5, "F" to 2.0, "Bm" to 2.0, "Bm7" to 1.5, "F7" to 2.0, "Fm" to 2.0)

private val chordRoot = Regex("^([A-Ga-g])([#b]?)(.*)")

internal fun chordDifficulty(chord: String): Double? {
    val (root, accidental, quality) = chordRoot.matchEntire(chord.substringBefore('/').trim())?.destructured ?: return null
    if (accidental.isNotEmpty()) return 3.0
    return chordShapeDifficulty[root.uppercase() + if (quality == "sus") "sus4" else quality] ?: 2.5
}

// Each fret up the neck is slightly less convenient than open position.
private const val CAPO_PENALTY = 0.1

internal fun suggestCapos(chordCounts: Map<String, Int>, soundingSteps: Int, count: Int = 3): List<CapoSuggestion> {
    if (chordCounts.isEmpty()) return emptyList()
    return (0..7).mapNotNull { capo ->
        val steps = (soundingSteps - capo + 6).mod(12) - 6
        var total = 0.0
        var played = 0
        for ((chord, times) in chordCounts) {
            val difficulty = chordDifficulty(WrittenChord.transpose(chord, steps, useFlats = false)) ?: continue
            total += difficulty * times
            played += times
        }
        if (played == 0) null else CapoSuggestion(steps, capo, total / played)
    }.sortedWith(compareBy({ it.difficulty + it.capo * CAPO_PENALTY }, { it.capo })).take(count)
}
