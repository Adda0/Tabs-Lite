package com.gbros.tabslite.utilities

import io.ktor.http.encodeURLParameter
import kotlinx.io.IOException

/** Public songbook sites, with the prefixes used in stored tab IDs. */
enum class SongSource(val prefix: String, val siteName: String) {
    PLNY_ZPEVNIK("plnyzpevnik", "plnyzpevnik.cz"),
    VELKY_ZPEVNIK("velkyzpevnik", "velkyzpevnik.cz"),
    KYTARISTKA("kytaristka", "kytaristka.cz"),
    SUPERMUSIC("supermusic", "supermusic.cz"),
    ZPEVNIK_WZ("zpevnikwz", "zpevnik.wz.cz"),
}

/** A songbook page and a zero-based version on that page. */
data class SongbookSong(val source: SongSource, val path: String, val version: Int = 0) {
    val tabId: String get() = "${source.prefix}:${path.replace('/', ':')}" + if (version > 0) "@$version" else ""
    val pageUrl: String get() = when (source) {
        SongSource.PLNY_ZPEVNIK -> "https://plnyzpevnik.cz/zpevnik/$path"
        SongSource.VELKY_ZPEVNIK -> "https://www.velkyzpevnik.cz/$path"
        SongSource.KYTARISTKA -> "https://kytaristka.cz/zpevnik/$path"
        SongSource.SUPERMUSIC -> "https://www.supermusic.cz/piesen.php?idpiesne=$path"
        SongSource.ZPEVNIK_WZ -> "https://www.zpevnik.wz.cz/index.php?id=$path"
    }
}

data class SongSearchHit(val song: SongbookSong, val songName: String, val artistName: String)

/** One of [versionCount] versions on a page, with [content] in the app's internal format. */
data class DownloadedSong(
    val song: SongbookSong,
    val versionCount: Int,
    val songName: String,
    val artistName: String,
    val content: String,
    val key: String = "",
    val capo: Int = 0,
    val tempo: String = "",
)

/** A songbook does not expose the requested operation or did not return usable content. */
class SongPageException(message: String) : IOException(message)

object SongSources {
    private val TAB_ID_VERSION_REGEX = Regex("@([0-9]+)$")

    /** The songbook song represented by [tabId], or null if it is not a valid songbook ID. */
    fun sourceOf(tabId: String): SongbookSong? {
        val prefix = tabId.substringBefore(':')
        val source = SongSource.entries.firstOrNull { it.prefix == prefix } ?: return null
        val rest = tabId.substringAfter(':', "")
        val suffix = TAB_ID_VERSION_REGEX.find(rest)
        val version = if (suffix == null) 0 else suffix.groupValues[1].toIntOrNull() ?: return null
        val path = (if (suffix == null) rest else rest.substring(0, suffix.range.first)).replace(':', '/')
        return if (path.isEmpty()) null else SongbookSong(source, path, version)
    }

    fun pageUrl(tabId: String): String? = sourceOf(tabId)?.pageUrl

    /**
     * Up to 20 matches on [source], each represented by its page's first version.
     *
     * @throws SongPageException if search is unavailable or the response cannot be read
     * @throws NotFoundException if the server responds with 404
     * @throws IOException if the request fails
     */
    suspend fun search(source: SongSource, query: String): List<SongSearchHit> {
        val encoded = query.encodeURLParameter()
        val url = when (source) {
            SongSource.PLNY_ZPEVNIK -> "https://plnyzpevnik.cz/api/search?q=$encoded"
            SongSource.VELKY_ZPEVNIK -> "https://www.velkyzpevnik.cz/?q=$encoded&do=typeaheadSongInterpret"
            SongSource.KYTARISTKA -> throw SongPageException("No public search endpoint is supported for ${source.siteName}")
            SongSource.SUPERMUSIC -> "https://www.supermusic.cz/najdi.php?hladane=$encoded"
            SongSource.ZPEVNIK_WZ -> "https://www.zpevnik.wz.cz/index.php?pg=vysledky_vyhledavani&nazev=$encoded&slova=&autor="
        }
        return SongbookPages.searchResults(source, get(url))
    }

    /**
     * Every available version on the page referred to by [tabId], in page version order.
     * The requested version may no longer be on the page; callers can match it by ID.
     *
     * @throws IllegalArgumentException if [tabId] is not a songbook ID
     * @throws SongPageException if the response does not contain a readable song
     * @throws NotFoundException if the server responds with 404
     * @throws IOException if the request fails
     */
    suspend fun download(tabId: String): List<DownloadedSong> {
        val page = requireNotNull(sourceOf(tabId)) { "$tabId is not a songbook ID" }.copy(version = 0)
        return SongbookPages.versions(page, get(page.pageUrl))
    }

    private suspend fun get(url: String): String {
        val response = UgHttp.get(url, headers = mapOf("Accept-Language" to "cs"), connectTimeoutMs = 5_000, readTimeoutMs = 8_000)
        return when (response.status) {
            in 200..299 -> response.body
            404 -> throw NotFoundException("$url: not found (404)")
            else -> throw IOException("$url: HTTP ${response.status}")
        }
    }
}
