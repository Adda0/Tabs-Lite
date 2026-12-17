# Local file formats

Tabs Lite reads songs from folders the user picks (Settings → local songs folders) and writes
songs back into them. This directory specifies every on-disk format involved. Each format has its
own document and a stable **format id**; a reader picks the format per file, so several formats can
live side by side in one folder.

| Format id | Files | Document | Status |
|---|---|---|---|
| `tabslite-song/1` | `*.song`, `*.txt` | [tabslite-song-1.md](tabslite-song-1.md) | read + write |
| `tabslite-rhythms/1` | `rhythms.txt` | [song-folder-tables-1.md](song-folder-tables-1.md#rhythms) | read |
| `tabslite-chords/1` | `chords.txt` | [song-folder-tables-1.md](song-folder-tables-1.md#chords) | read |

The ChordPro converter (`convertChordPro` in `utilities/ChordMarkup.kt`) is used only for songs
downloaded from songbook sites; ChordPro files in a song folder are not read.

## Folder layout

- Every chosen folder is scanned recursively. Subfolders are only for the user's own
  organisation: all songs land flat in one "Local Files" playlist.
- `rhythms.txt` and `chords.txt` (in any letter case) are shared tables, never songs. If several
  copies exist, the one closest to a chosen folder's root wins.
- Any other file whose name ends in `.song` or `.txt` (case-insensitive) is a song candidate.
  A candidate that fails to parse (see the format's *Validity* section) is skipped and logged,
  not an error.
- A song's identity is its path relative to the chosen folder (`folder/sub/name.song`). Rescans
  update the song in place; a song whose file is gone is removed from the app. Renaming or moving
  a file therefore makes it a new song and drops its per-song app settings.
- Encoding: UTF-8. Line endings: LF, CRLF or CR; writers keep a file's existing line ending.

## Adding a format

Rules every future format must follow:

1. **Own document, own id.** `<name>/<major>`, e.g. `chordpro/1`. A change that makes valid
   old files read differently bumps the major; adding optional fields does not.
2. **Deterministic detection, before parsing.** The reader decides the format of a file from its
   extension and, only when the extension is shared, from its first non-blank line. Detection
   order, first match wins:
   1. a format-specific extension (`.cho`, `.chordpro`, `.crd` would be ChordPro's);
   2. `.song` / `.txt` whose first line is a `key: value` header → `tabslite-song/1`;
   3. otherwise the file is skipped.

   A new format sharing `.song`/`.txt` must be recognisable by a first line `tabslite-song/1`
   could never accept as valid (it requires `song_name` and `artist_name` headers), or must declare
   itself with a `format: <id>` header line, which `tabslite-song/1` reserves for this purpose.
3. **Same app model.** Every format maps onto the fields of `LocalSongFile`
   (`utilities/LocalSongFileParser.kt`). Fields a format can't express take that model's defaults.
4. **Write-back.** The app edits files in place (favourite keys, autoscroll speed, tags) and creates
   new ones ("Save as song file"). A format either supports these edits with the same guarantee as
   `tabslite-song/1` (only the touched header line changes) or is declared read-only, in which case
   the app keeps such edits in its database only.
5. **Shared tables are format-independent.** Rhythm and chord references resolve against the same
   `rhythms.txt` / `chords.txt`, whatever format the song is in.
