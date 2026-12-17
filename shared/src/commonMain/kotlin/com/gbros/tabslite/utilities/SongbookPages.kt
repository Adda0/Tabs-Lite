package com.gbros.tabslite.utilities

import com.gbros.tabslite.data.tab.chordTag
import com.gbros.tabslite.data.tab.convertChordPro
import com.gbros.tabslite.data.tab.convertChordSheet
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

internal object SongbookPages {
    private const val MAX_SEARCH_RESULTS = 20
    private val superMusicResult = Regex(
        """<a href="piesen\.php\?id=(\d+)">([\s\S]*?)</a>[\s\S]*?class="result-artist">\s*<a[^>]*>([\s\S]*?)</a>[\s\S]*?class="result-song-type">([\s\S]*?)</span>""",
    )
    private const val SUPERMUSIC_RESULT_MARKER = "class=\"result-item\""
    private val superMusicSearchForm = Regex("""\bname=['"]hladane['"]""")
    private val zpevnikWzResult = Regex("""<li><a href="\?id=(\d+)">(.*?)</a> \(<a href="\?id=\d+">(.*?)</a>\)</li>""")
    private val zpevnikWzSearchForm = Regex("""\bname=['"]nazev['"]""")
    private val tags = Regex("<[^>]*>")
    private val lineBreaks = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE)
    private val entities = Regex("&(#x[0-9a-fA-F]+|#[0-9]+|[a-zA-Z]+);")

    fun searchResults(source: SongSource, body: String): List<SongSearchHit> {
        fun hit(path: String, title: String, artist: String): SongSearchHit? =
            if (path.isBlank() || title.isBlank()) null else SongSearchHit(SongbookSong(source, path), title, artist)

        val hits = when (source) {
            SongSource.PLNY_ZPEVNIK -> jsonResults((parseJson(body) as? JsonObject)?.get("results"), source)
                .filter { it.string("type") == "song" }
                .mapNotNull {
                    val artist = it.string("artistSlug")
                    val song = it.string("songSlug")
                    if (artist.isBlank() || song.isBlank()) null else hit("$artist/$song", it.string("title"), it.string("artist"))
                }
            SongSource.VELKY_ZPEVNIK -> jsonResults(parseJson(body), source)
                .filter { it.string("type") == "song" }
                .mapNotNull { hit(it.string("url").trim('/'), it.string("name"), it.string("interpret")) }
            SongSource.KYTARISTKA -> throw SongPageException("No public search endpoint is supported for ${source.siteName}")
            SongSource.SUPERMUSIC -> {
                val results = body.splitToSequence(SUPERMUSIC_RESULT_MARKER).drop(1).mapNotNull { superMusicResult.find(it) }
                if (SUPERMUSIC_RESULT_MARKER !in body && !superMusicSearchForm.containsMatchIn(body)) unreadableSearch(source)
                results.filter { "akord" in it.groupValues[4] }.mapNotNull {
                    hit(it.groupValues[1], htmlText(it.groupValues[2]).trim(), htmlText(it.groupValues[3]).trim())
                }
            }
            SongSource.ZPEVNIK_WZ -> {
                val results = zpevnikWzResult.findAll(body)
                if (!zpevnikWzSearchForm.containsMatchIn(body) && results.firstOrNull() == null) unreadableSearch(source)
                results.mapNotNull { hit(it.groupValues[1], htmlText(it.groupValues[2]).trim(), zpevnikWzArtist(it.groupValues[3])) }
            }
        }
        return hits.take(MAX_SEARCH_RESULTS).toList()
    }

    private fun jsonResults(element: JsonElement?, source: SongSource): Sequence<JsonObject> =
        (element as? JsonArray ?: unreadableSearch(source)).asSequence().filterIsInstance<JsonObject>()

    private fun unreadableSearch(source: SongSource): Nothing = throw SongPageException("Unreadable ${source.siteName} search response")

    fun versions(page: SongbookSong, html: String): List<DownloadedSong> {
        val songs = when (page.source) {
            SongSource.PLNY_ZPEVNIK -> plnyZpevnikVersions(page, html)
            SongSource.VELKY_ZPEVNIK -> listOf(velkyZpevnikSong(page, html))
            SongSource.KYTARISTKA -> listOf(kytaristkaSong(page, html))
            SongSource.SUPERMUSIC -> listOf(superMusicSong(page, html))
            SongSource.ZPEVNIK_WZ -> listOf(zpevnikWzSong(page, html))
        }
        if (songs.any { it.content.isBlank() }) throw SongPageException("Empty song on ${page.pageUrl}")
        return songs
    }

    private fun plnyZpevnikVersions(page: SongbookSong, html: String): List<DownloadedSong> {
        val payload = quotedLiteralsAfter(html, "self.__next_f.push([1,").joinToString("") {
            (parseJson(it) as? JsonPrimitive)?.contentOrNull ?: unreadableSong(page)
        }
        val rows = parseFlightRows(payload)
        val variants = rows.values.asSequence()
            .filter { "\"variants\"" in it }
            .mapNotNull { parseJson(it)?.let(::findVariants) }
            .firstOrNull() ?: unreadableSong(page)
        val recording = musicRecording(html)
        return variants.sortedBy { (it["order"] as? JsonPrimitive)?.intOrNull ?: 0 }.mapIndexed { index, variant ->
            val chordPro = variant.string("chordpro")
            // A missing reference must not shift the persisted IDs of later versions.
            val text = if (chordPro.startsWith('$')) rows[chordPro.substring(1)] ?: unreadableSong(page) else chordPro
            songFromChordPro(page.copy(version = index), variants.size, text, recording)
        }
    }

    /** The first nested variants array containing ChordPro. */
    internal fun findVariants(element: JsonElement): List<JsonObject>? = when (element) {
        is JsonArray -> element.firstNotNullOfOrNull(::findVariants)
        is JsonObject -> {
            val variants = element["variants"] as? JsonArray
            if (variants != null && variants.any { it is JsonObject && "chordpro" in it }) {
                variants.filterIsInstance<JsonObject>()
            } else {
                element.values.firstNotNullOfOrNull(::findVariants)
            }
        }
        else -> null
    }

    /** Flight text rows use UTF-8 byte lengths; other rows end at a newline. */
    internal fun parseFlightRows(payload: String): Map<String, String> {
        val bytes = payload.encodeToByteArray()
        val rows = mutableMapOf<String, String>()
        var position = 0
        while (position < bytes.size) {
            val colon = bytes.indexOf(':'.code.toByte(), position).takeIf { it >= 0 } ?: break
            val id = bytes.decodeToString(position, colon)
            position = colon + 1
            if (position < bytes.size && bytes[position] == 'T'.code.toByte()) {
                val comma = bytes.indexOf(','.code.toByte(), position + 1).takeIf { it >= 0 } ?: break
                val length = bytes.decodeToString(position + 1, comma).toIntOrNull(16) ?: break
                val start = comma + 1
                if (length !in 0..(bytes.size - start)) break
                position = start + length
                rows[id] = bytes.decodeToString(start, position)
            } else {
                val end = bytes.indexOf('\n'.code.toByte(), position).takeIf { it >= 0 } ?: bytes.size
                rows[id] = bytes.decodeToString(position, end)
                position = end + 1
            }
        }
        return rows
    }

    private fun velkyZpevnikSong(page: SongbookSong, html: String): DownloadedSong {
        val sheet = Regex("""<pre[^>]*id=['"]chordbox['"][^>]*>([\s\S]*?)</pre>""").capture(html) ?: unreadableSong(page)
        val tagged = Regex("""<span[^>]*class=['"]chord['"][^>]*>([\s\S]*?)</span>""")
            .replace(sheet) { chordTag(htmlText(it.groupValues[1]).trim()) }
        return DownloadedSong(
            song = page,
            versionCount = 1,
            songName = Regex("""<h1[^>]*>([\s\S]*?)</h1>""").capture(html)?.let { htmlText(it).trim() }.orEmpty(),
            artistName = Regex("""title="Detail interpreta"[^>]*>([\s\S]*?)</a>""").capture(html)?.let { htmlText(it).trim() }.orEmpty(),
            content = chordSheet(tagged),
            key = Regex("""[?&;]tune=([^&"]+)&amp;do=print""").capture(html).orEmpty(),
        )
    }

    private fun kytaristkaSong(page: SongbookSong, html: String): DownloadedSong {
        val literal = quotedLiteralsAfter(html, "chordpro:").firstOrNull() ?: unreadableSong(page)
        return songFromChordPro(page, 1, unescapeJavaScript(literal.substring(1, literal.length - 1)), musicRecording(html))
    }

    private fun superMusicSong(page: SongbookSong, html: String): DownloadedSong {
        val text = Regex("""<div class="chord-text" id="chordText">([\s\S]*?)</div>""").capture(html) ?: unreadableSong(page)
        val tagged = Regex("""<sup>\s*<a[^>]*class="chord"[^>]*>([\s\S]*?)</a>\s*</sup>""")
            .replace(text) { chordTag(htmlText(it.groupValues[1]).trim()) }
        val (title, artist) = musicRecording(html) ?: unreadableSong(page)
        return DownloadedSong(page, 1, title, artist, chordSheet(tagged))
    }

    private fun zpevnikWzSong(page: SongbookSong, html: String): DownloadedSong {
        val title = Regex("""<h1>([\s\S]*?)\(<a href="\?id_a=\d+">([\s\S]*?)</a>\)</h1>""").find(html) ?: unreadableSong(page)
        val sheet = Regex("""<div class="song">([\s\S]*?)</div>""").capture(html) ?: unreadableSong(page)
        return DownloadedSong(page, 1, htmlText(title.groupValues[1]).trim(), zpevnikWzArtist(title.groupValues[2]), chordSheet(sheet))
    }

    /** The site marks categories for songs without an artist with a dash. */
    internal fun zpevnikWzArtist(html: String): String = htmlText(html).trim().removePrefix("-").trim()

    private fun chordSheet(html: String): String = convertChordSheet(htmlText(lineBreaks.replace(html, "\n")).replace("\r\n", "\n").trimEnd())

    private fun songFromChordPro(song: SongbookSong, versionCount: Int, chordPro: String, recording: Pair<String, String>?): DownloadedSong {
        val converted = convertChordPro(chordPro)
        return DownloadedSong(
            song = song,
            versionCount = versionCount,
            songName = recording?.first?.ifEmpty { converted.title } ?: converted.title,
            artistName = recording?.second?.ifEmpty { converted.artist } ?: converted.artist,
            content = converted.content,
            key = converted.key,
            capo = converted.capo,
            tempo = converted.tempo,
        )
    }

    private fun unreadableSong(page: SongbookSong): Nothing = throw SongPageException("No readable song found on ${page.pageUrl}")

    /** Scan rather than match a regex: the literals can be much longer than a song. */
    internal fun quotedLiteralsAfter(text: String, marker: String): List<String> {
        val literals = mutableListOf<String>()
        var from = 0
        while (true) {
            val start = text.indexOf(marker, from).takeIf { it >= 0 }?.plus(marker.length) ?: return literals
            from = start
            if (start >= text.length || text[start] != '"') continue
            var end = start + 1
            while (end < text.length && text[end] != '"') end += if (text[end] == '\\') 2 else 1
            if (end >= text.length) return literals
            literals.add(text.substring(start, end + 1))
            from = end + 1
        }
    }

    /** Recording metadata, falling back to the last two breadcrumbs (artist, song). */
    internal fun musicRecording(html: String): Pair<String, String>? {
        val descriptions = Regex("""<script[^>]*type=['"]application/ld\+json['"][^>]*>([\s\S]*?)</script>""").findAll(html)
            .mapNotNull { parseJson(it.groupValues[1]) }
            .flatMap { if (it is JsonArray) it.asSequence() else sequenceOf(it) }
            .filterIsInstance<JsonObject>()
            .toList()
        descriptions.firstOrNull { it.string("@type") == "MusicRecording" }?.let {
            return it.string("name") to (it["byArtist"] as? JsonObject)?.string("name").orEmpty()
        }
        val steps = (descriptions.firstOrNull { it.string("@type") == "BreadcrumbList" }?.get("itemListElement") as? JsonArray)
            ?.filterIsInstance<JsonObject>()?.sortedBy { (it["position"] as? JsonPrimitive)?.intOrNull ?: 0 }
        if (steps == null || steps.size < 4) return null
        fun name(step: JsonObject): String = step.string("name").ifEmpty { (step["item"] as? JsonObject)?.string("name").orEmpty() }
        return name(steps.last()) to name(steps[steps.lastIndex - 1])
    }

    private fun parseJson(text: String): JsonElement? = try {
        Json.parseToJsonElement(text)
    } catch (_: SerializationException) {
        null
    }

    private fun JsonObject.string(member: String): String = (get(member) as? JsonPrimitive)?.contentOrNull.orEmpty()

    internal fun htmlText(html: String): String = entities.replace(tags.replace(html, "")) { entity ->
        val name = entity.groupValues[1]
        when (name) {
            "amp" -> "&"
            "lt" -> "<"
            "gt" -> ">"
            "quot" -> "\""
            "apos" -> "'"
            "nbsp" -> "\u00A0"
            else -> when {
                name.startsWith("#x") -> name.substring(2).toIntOrNull(16)?.let(::codePointText)
                name.startsWith('#') -> name.substring(1).toIntOrNull()?.let(::codePointText)
                else -> null
            }
        } ?: entity.value
    }

    private fun codePointText(codePoint: Int): String? = when (codePoint) {
        in 0..0xD7FF, in 0xE000..0xFFFF -> codePoint.toChar().toString()
        in 0x10000..0x10FFFF -> {
            val supplementary = codePoint - 0x10000
            "${(0xD800 + (supplementary shr 10)).toChar()}${(0xDC00 + (supplementary and 0x3FF)).toChar()}"
        }
        else -> null
    }

    /** The value of the body of a double-quoted JavaScript string literal. */
    internal fun unescapeJavaScript(literal: String): String = buildString(literal.length) {
        var i = 0
        while (i < literal.length) {
            val c = literal[i++]
            if (c != '\\' || i == literal.length) {
                append(c)
                continue
            }
            val escaped = literal[i++]
            when (escaped) {
                'n' -> append('\n')
                'r' -> append('\r')
                't' -> append('\t')
                'b' -> append('\b')
                'f' -> append('\u000C')
                'u', 'x' -> {
                    val end = i + if (escaped == 'u') 4 else 2
                    val code = if (end <= literal.length) literal.substring(i, end).toIntOrNull(16) else null
                    if (code == null) append(escaped) else {
                        append(code.toChar())
                        i = end
                    }
                }
                else -> append(escaped)
            }
        }
    }

    private fun Regex.capture(text: String): String? = find(text)?.groupValues?.get(1)

    private fun ByteArray.indexOf(byte: Byte, from: Int): Int {
        for (i in from until size) if (this[i] == byte) return i
        return -1
    }
}
