package com.gbros.tabslite.platform

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.room.withTransaction
import com.gbros.tabslite.data.AppDatabase
import com.gbros.tabslite.data.Preference
import com.gbros.tabslite.data.ForkPreference
import com.gbros.tabslite.data.chord.Chord
import com.gbros.tabslite.data.chord.ChordLookup
import com.gbros.tabslite.data.chord.ChordMarker
import com.gbros.tabslite.data.chord.ChordTuning
import com.gbros.tabslite.data.chord.ChordVariation
import com.gbros.tabslite.data.chord.Instrument
import com.gbros.tabslite.data.playlist.Playlist
import com.gbros.tabslite.data.tab.FavoriteKey
import com.gbros.tabslite.data.tab.Tab
import com.gbros.tabslite.data.tab.TabLocalData
import com.gbros.tabslite.data.tab.formatFavoriteKeys
import com.gbros.tabslite.data.tab.toChordSheet
import com.gbros.tabslite.ui.tab.TabFileWriter
import com.gbros.tabslite.utilities.AppLog
import com.gbros.tabslite.utilities.CHORDS_FILE_NAME
import com.gbros.tabslite.utilities.RHYTHMS_FILE_NAME
import com.gbros.tabslite.utilities.formatFavoriteEntry
import com.gbros.tabslite.utilities.formatRhythms
import com.gbros.tabslite.utilities.parseChordFingerings
import com.gbros.tabslite.utilities.parseLocalSongFile
import com.gbros.tabslite.utilities.parseRhythms
import com.gbros.tabslite.utilities.parseTags
import com.gbros.tabslite.utilities.withAutoscrollHeader
import com.gbros.tabslite.utilities.withFavoriteHeader
import com.gbros.tabslite.utilities.withTagsHeader
import java.io.IOException
import java.text.Normalizer
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.time.Clock


private const val STARTUP_PREF = "RESCAN_LOCAL_SONGS_ON_START"
private const val FILE_ACCESS_TYPE = "local_file"
private const val TAG = "LocalSongFiles"
private const val GRANT = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
private val CHILD_COLUMNS = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE)

/** Android document-tree access for the local song library. No remote service reads these files. */
class LocalSongFiles(private val resolver: ContentResolver, private val db: AppDatabase) : TabFileWriter {
    private val dao = db.dataAccess()
    private val local = db.localDataAccess()
    private val documents = ContentResolverDocumentFiles(resolver)
    private val lock = Mutex()

    val folders: Flow<List<Uri>> = dao.observePreferences().map { rows ->
        parseFolders(rows.firstOrNull { it.name == ForkPreference.LOCAL_IMPORT_FOLDER_URIS }?.value)
    }

    val rescansOnStart: Flow<Boolean> = dao.observePreferences().map { rows ->
        rows.firstOrNull { it.name == STARTUP_PREF }?.value.toBoolean()
    }

    suspend fun addFolder(folder: Uri): Int = withContext(Dispatchers.IO) {
        lock.withLock {
            resolver.takePersistableUriPermission(folder, GRANT)
            val updated = (readFolders() + folder).distinct()
            val count = import(updated)
            saveFolders(updated)
            count
        }
    }

    suspend fun removeFolder(folder: Uri): Int = withContext(Dispatchers.IO) {
        lock.withLock {
            val updated = readFolders() - folder
            val count = import(updated)
            saveFolders(updated)
            try {
                resolver.releasePersistableUriPermission(folder, GRANT)
            } catch (_: SecurityException) {
                // This provider didn't grant a lasting permission.
            }
            count
        }
    }

    suspend fun setRescanOnStart(enabled: Boolean) = dao.upsert(Preference(STARTUP_PREF, enabled.toString()))

    suspend fun rescan(): Int = withContext(Dispatchers.IO) { lock.withLock { import(readFolders()) } }

    suspend fun rescanIfEnabled() {
        if (dao.getPreferenceValue(STARTUP_PREF).toBoolean()) rescan()
    }

    private suspend fun readFolders() = parseFolders(dao.getPreferenceValue(ForkPreference.LOCAL_IMPORT_FOLDER_URIS))

    private suspend fun saveFolders(folders: List<Uri>) =
        dao.upsert(Preference(ForkPreference.LOCAL_IMPORT_FOLDER_URIS, folders.joinToString("\n")))

    private fun parseFolders(value: String?): List<Uri> = value.orEmpty().lineSequence()
        .map(String::trim).filter(String::isNotEmpty).map(Uri::parse).distinct().toList()

    private data class Child(val id: String, val name: String, val directory: Boolean, val uri: Uri)

    private fun children(root: Uri, id: String): List<Child> {
        val uri = DocumentsContract.buildChildDocumentsUriUsingTree(root, id)
        return resolver.query(uri, CHILD_COLUMNS, null, null, null)?.use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    val childId = cursor.getString(0)
                    val name = cursor.getString(1) ?: continue
                    add(Child(childId, name, cursor.getString(2) == Document.MIME_TYPE_DIR, DocumentsContract.buildDocumentUriUsingTree(root, childId)))
                }
            }
        } ?: throw IOException("Could not list documents in song folder")
    }

    private data class Scan(val songs: Map<String, Child>, val tables: Map<String, Pair<Int, Child>>)

    private suspend fun scan(folders: List<Uri>): Scan {
        val importedIds = local.getImportedTabIds().toSet()
        val songs = linkedMapOf<String, Child>()
        val tables = mutableMapOf<String, Pair<Int, Child>>()
        for (root in folders) {
            val seen = mutableSetOf<String>()
            fun visit(id: String, prefix: String, depth: Int) {
                if (!seen.add(id)) return
                for (child in children(root, id)) {
                    val path = prefix + child.name
                    val name = child.name.lowercase()
                    when {
                        child.directory -> visit(child.id, "$path/", depth + 1)
                        name == RHYTHMS_FILE_NAME || name == CHORDS_FILE_NAME -> {
                            if (depth < (tables[name]?.first ?: Int.MAX_VALUE)) tables[name] = depth to child
                        }
                        name.endsWith(".song") || name.endsWith(".txt") -> {
                            // Preserve the old ID if this folder previously supplied the duplicate.
                            songs[if (path in songs || tabId("$root/$path") in importedIds) "$root/$path" else path] = child
                        }
                    }
                }
            }
            visit(DocumentsContract.getTreeDocumentId(root), "", 0)
        }
        return Scan(songs, tables)
    }

    private fun Scan.readTable(name: String): String? = tables[name]?.second?.let { file ->
        try {
            documents.readText(file.uri.toString())
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: IOException) {
            AppLog.w(TAG, "Could not read $name", ex)
            null
        } catch (ex: SecurityException) {
            AppLog.w(TAG, "Could not read $name", ex)
            null
        }
    }

    private suspend fun import(folders: List<Uri>): Int {
        // Never prune a previously imported library after an incomplete scan.
        val scan = scan(folders)
        val rhythms = scan.readTable(RHYTHMS_FILE_NAME)?.let(::parseRhythms).orEmpty()
        val chords = scan.readTable(CHORDS_FILE_NAME)?.let(::parseChordFingerings).orEmpty()
        val now = Clock.System.now().toEpochMilliseconds()
        val seen = HashSet<String>(scan.songs.size)
        val imported = buildList {
            for ((path, file) in scan.songs) {
                val id = tabId(path)
                seen.add(id)
                val text = try {
                    documents.readText(file.uri.toString())
                } catch (ex: IOException) {
                    AppLog.w(TAG, "Could not read a song file", ex)
                    null
                } catch (ex: SecurityException) {
                    AppLog.w(TAG, "Could not read a song file", ex)
                    null
                }
                val song = text?.let(::parseLocalSongFile) ?: continue
                add((path to id) to song)
            }
        }
        db.withTransaction {
            dao.insert(Playlist(playlistId = Playlist.LOCAL_FILES_PLAYLIST_ID, userCreated = false, title = "Local Files", dateCreated = now, dateModified = now, description = ""))
            local.deleteLocalShapes()
            val tuning = requireNotNull(ChordTuning.standard(Instrument.Guitar)).notes
            dao.insertAll(chords.groupBy { ChordLookup.lookupName(it.name) }.flatMap { (name, fingerings) ->
                fingerings.mapIndexed { index, fingering ->
                    val notes = arrayListOf<ChordMarker.Note>()
                    val open = arrayListOf<ChordMarker.Open>()
                    val muted = arrayListOf<ChordMarker.Muted>()
                    fingering.frets.forEachIndexed { stringIndex, fret ->
                        val string = 6 - stringIndex
                        when (fret) {
                            null -> muted.add(ChordMarker.Muted(string))
                            0 -> open.add(ChordMarker.Open(string))
                            else -> notes.add(ChordMarker.Note(fret, string))
                        }
                    }
                    ChordVariation("local-$name-$index", name, notes, open, muted, arrayListOf(), Instrument.Guitar, tuning)
                }
            })
            for ((key, song) in imported) {
                val (path, id) = key
                dao.upsert(Tab(
                    tabId = id, songId = idFor("song:$path"), songName = song.songName, artistName = song.artistName,
                    songGenre = song.songGenre, type = "Chords", status = Tab.STATUS_APPROVED, tabAccessType = FILE_ACCESS_TYPE,
                    versionDescription = song.versionDescription, difficulty = song.difficulty, tuning = song.tuning,
                    capo = song.capo, tonalityName = song.key, content = song.content,
                ))
                val best = song.favorites.firstOrNull { it.best }
                val start = best ?: song.favorites.firstOrNull()
                val old = local.getTabLocalData(id) ?: TabLocalData(id, defaultTranspose = start?.transpose ?: 0, currentCapo = start?.capo)
                local.upsert(old.copy(
                    favoriteTranspose = if (song.favorites.isEmpty()) old.favoriteTranspose else best?.transpose,
                    favoriteTransposes = if (song.favorites.isEmpty()) old.favoriteTransposes else formatFavoriteKeys(song.favorites),
                    originalTranspose = song.originalTranspose ?: 0, tempo = song.tempo,
                    rhythm = formatRhythms(song.rhythms, song.tempo, rhythms), tags = song.tags.joinToString(", "),
                    language = song.language, description = song.description,
                ))
                val autoscroll = song.autoscroll
                if (autoscroll != null && dao.getTabSettings(id)?.autoscrollSliderPosition == null) {
                    dao.setTabAutoscrollPosition(id, autoscroll)
                }
                if (!local.hasLocalFileEntry(id)) dao.appendToPlaylist(Playlist.LOCAL_FILES_PLAYLIST_ID, id, old.defaultTranspose)
            }
            for (id in local.getImportedTabIds()) {
                if (id in seen) continue
                dao.deleteTab(id)
                local.deleteTabLocalData(id)
            }
        }
        return imported.size
    }

    override suspend fun writeFavorites(tabId: String, favorites: List<FavoriteKey>) = rewrite(tabId) { raw ->
        val key = parseLocalSongFile(raw)?.key.orEmpty()
        val flats = dao.getPreferenceValue(Preference.USE_FLATS).toBoolean()
        val header = favorites.takeIf { it.isNotEmpty() }?.let { entries ->
            (if (key.isEmpty()) "favorite_transpose" else "favorite_key") to
                entries.joinToString(", ") { favorite -> formatFavoriteEntry(favorite, key, flats) { chord, steps, useFlats -> Chord.transposeChord(chord, steps, useFlats) } }
        }
        withFavoriteHeader(raw, header)
    }

    override suspend fun writeAutoscroll(tabId: String, value: Float) = rewrite(tabId) { withAutoscrollHeader(it, value) }

    override suspend fun writeTags(tabId: String, tags: List<String>) = rewrite(tabId) { withTagsHeader(it, tags) }

    private suspend fun rewrite(tabId: String, change: suspend (String) -> String) = withContext(Dispatchers.IO) {
        lock.withLock {
            if (!local.isImportedTab(tabId)) return@withLock
            val file = scan(readFolders()).songs.entries.firstOrNull { (path, _) -> tabId(path) == tabId }?.value
                ?: throw IOException("The imported song file was moved or removed")
            val raw = documents.readText(file.uri.toString()) ?: throw IOException("Could not read song file")
            val revised = change(raw)
            if (raw != revised) writeText(file.uri, revised)
        }
    }

    data class SavedSongs(val saved: Int, val skipped: Int, val failed: Int)

    suspend fun saveSong(folder: Uri, tab: Tab, source: String): String = withContext(Dispatchers.IO) {
        lock.withLock {
            val chosen = folder.takeUnless { it in readFolders() }
            val name = checkNotNull(writeSong(folder, tab, source, skipExisting = false))
            val updated = readFolders() + listOfNotNull(chosen)
            import(updated)
            if (chosen != null) {
                try {
                    resolver.takePersistableUriPermission(chosen, GRANT)
                    saveFolders(updated)
                } catch (_: SecurityException) {
                    // The document is still saved; this provider can't grant recurring access.
                }
            }
            name
        }
    }

    suspend fun saveSongs(folder: Uri, tabs: List<Tab>, source: (Tab) -> String): SavedSongs = withContext(Dispatchers.IO) {
        lock.withLock {
            var saved = 0
            var skipped = 0
            var failed = 0
            for (tab in tabs) {
                try {
                    when {
                        tab.tabAccessType == FILE_ACCESS_TYPE -> skipped++
                        tab.content.isBlank() -> failed++
                        writeSong(folder, tab, source(tab), skipExisting = true) == null -> skipped++
                        else -> saved++
                    }
                } catch (ex: CancellationException) {
                    throw ex
                } catch (ex: IOException) {
                    AppLog.w(TAG, "Could not save song file", ex)
                    failed++
                } catch (ex: SecurityException) {
                    AppLog.w(TAG, "Could not save song file", ex)
                    failed++
                }
            }
            if (saved > 0) {
                val chosen = folder.takeUnless { it in readFolders() }
                val updated = readFolders() + listOfNotNull(chosen)
                import(updated)
                if (chosen != null) {
                    try {
                        resolver.takePersistableUriPermission(chosen, GRANT)
                        saveFolders(updated)
                    } catch (_: SecurityException) {
                        // Some document providers only grant access to the returned file.
                    }
                }
            }
            SavedSongs(saved, skipped, failed)
        }
    }

    private suspend fun writeSong(folder: Uri, tab: Tab, source: String, skipExisting: Boolean): String? {
        val id = DocumentsContract.getTreeDocumentId(folder)
        val names = children(folder, id).mapTo(HashSet()) { it.name }
        val base = "${fileNameSlug(tab.songName)}-${fileNameSlug(tab.artistName)}"
        if (skipExisting && "$base.song" in names) return null
        val name = generateSequence(1) { it + 1 }.map { if (it == 1) "$base.song" else "$base-$it.song" }.first { it !in names }
        val local = local.getTabLocalData(tab.tabId)
        val text = buildString {
            fun field(key: String, value: String) {
                val line = value.lineSequence().joinToString(" ").trim()
                if (line.isNotEmpty()) append(key).append(": ").appendLine(line)
            }
            field("song_name", tab.songName)
            field("artist_name", tab.artistName)
            field("key", tab.tonalityName)
            if (tab.capo > 0) field("capo", tab.capo.toString())
            if (local != null) {
                field("tempo", local.tempo)
                field("language", local.language)
                field("tags", parseTags(local.tags).joinToString(", "))
                field("description", local.description)
            }
            field("version_description", source)
            appendLine().appendLine(toChordSheet(tab.content).trim('\n'))
        }
        val root = DocumentsContract.buildDocumentUriUsingTree(folder, id)
        val file = DocumentsContract.createDocument(resolver, root, "application/octet-stream", name)
            ?: throw IOException("Could not create song file")
        try {
            writeText(file, text)
        } catch (ex: Exception) {
            DocumentsContract.deleteDocument(resolver, file)
            throw ex
        }
        return name
    }

    private fun writeText(uri: Uri, text: String) {
        // Providers may not truncate with the default "w"; a shorter header would leave stale bytes.
        val stream = resolver.openOutputStream(uri, "wt") ?: throw IOException("Could not write song file")
        stream.bufferedWriter().use { it.write(text) }
    }
}

private fun tabId(path: String) = idFor("tab:$path")
private fun idFor(value: String) = UUID.nameUUIDFromBytes(value.encodeToByteArray()).toString()

internal fun fileNameSlug(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD)
    .replace(Regex("\\p{M}+"), "").lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifEmpty { "song" }
