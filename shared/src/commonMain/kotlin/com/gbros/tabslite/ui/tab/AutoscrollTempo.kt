package com.gbros.tabslite.ui.tab

private val bpmPattern = Regex("(\\d+(?:[.,]\\d+)?)\\s*BPM", RegexOption.IGNORE_CASE)
private val timeSignaturePattern = Regex("(\\d+)\\s*/\\s*\\d+")

internal fun parseBpm(tempo: String): Float? = bpmPattern.find(tempo)?.groupValues?.get(1)
    ?.replace(',', '.')?.toFloatOrNull()?.takeIf { it.isFinite() && it > 0f }

/** Estimate a lyric line at eight beats, or twelve in triple/compound time. */
internal fun autoscrollDelayForTempo(tempo: String, linePx: Float): Float? {
    val bpm = parseBpm(tempo) ?: return null
    if (linePx <= 0f) return null
    val beatsPerBar = timeSignaturePattern.find(tempo)?.groupValues?.get(1)?.toIntOrNull()
    val beatsPerLine = if (beatsPerBar != null && beatsPerBar % 3 == 0) 12f else 8f
    return beatsPerLine * 60_000f / bpm / linePx
}

internal fun autoscrollPositionForTempo(tempo: String, linePx: Float): Float? =
    autoscrollDelayForTempo(tempo, linePx)?.let(::autoscrollPositionForDelay)
