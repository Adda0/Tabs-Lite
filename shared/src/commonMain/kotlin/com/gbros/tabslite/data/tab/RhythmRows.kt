package com.gbros.tabslite.data.tab

data class RhythmRow(val name: String, val cells: List<List<String>>)

private val CELL_WHITESPACE = Regex("\\s+")
private val RHYTHM_NOTE_REGEX = Regex("\\s*\\(.*\\)\\s*$")

/** [formatted] (the output of `formatRhythms`) split into its rows */
fun parseRhythmRows(formatted: String): List<RhythmRow> = formatted.lines().filter { it.isNotBlank() }.map { line ->
    val bar = line.indexOf('|')
    if (bar == -1) return@map RhythmRow(line.trim(), emptyList())
    val cells = RHYTHM_NOTE_REGEX.replace(line.substring(bar + 1), "").split("|")
        .map { cell -> cell.trim().split(CELL_WHITESPACE).filter { it.isNotEmpty() } }
    RhythmRow(line.substring(0, bar).trim(), cells)
}
