# `tabslite-song/1`: song file

A plain-text chord sheet with a short `key: value` header. Written to be typed by hand and read
on any device without the app: chords sit on their own line above the lyrics, aligned by column.

Reference implementation: `parseLocalSongFile` (`utilities/LocalSongFileParser.kt`) for the
header, `convertChordSheet` (`utilities/ChordMarkup.kt`) for the body.

```
song_name: Bones In The Ocean
artist_name: The Longest Johns
language: en
capo: 1
tempo: 3/4
key: C
favorite_key: *C@1, D

       C         C           F            C
1. Oh, I bid farewell to the port and the land
         Am      Am             G               G
   And I paddle away from Brave England's white sands

R: As the souls of the dead fill the space of my mind
```

## File

- Extension `.song` (preferred) or `.txt`. Created files are named
  `<song_name>-<artist_name>.song`, each part folded to ASCII lowercase with runs of anything else
  turned into `_` (`zvlastni_znameni_touha-hoboes.song`); a taken name gets `-2`, `-3`, ….
- UTF-8, any line ending.

## Structure

```
file   = header [blank-line] body
header = *( header-line )
header-line = *WSP name *WSP ":" *WSP value      ; name = 1*( ALPHA / "_" / "-" )
```

- The header is every line from the top that matches `header-line`. It ends at the **first line
  that doesn't**, which already belongs to the body. One blank line right after the header is
  dropped; anything further is body.
- **Pitfall:** a body that starts with a section label (`I: D Bm A`, `R: …`) directly under the
  header, with no blank line between, is read as header lines. Always put a blank line after the
  header.
- Names are case-insensitive; `-` and `_` are interchangeable; `favourite` = `favorite`.
- The value is trimmed. A repeated name: the last line wins.
- Unknown names are ignored (and preserved on write-back). `format` is reserved
  (see [README](README.md#adding-a-format)).

## Validity

A file is a valid song iff `song_name` and `artist_name` are both present and non-blank. No other
error makes a file invalid: an unparsable optional value is treated as absent.

## Header fields

| Name | Value | Default | Meaning |
|---|---|---|---|
| `song_name` | text | required | Title. |
| `artist_name` | text | required | Artist; use a placeholder such as `neznámý` when unknown. |
| `language` | `cz` \| `en` (case-insensitive) | unset | Language of the lyrics. Anything else reads as unset. |
| `key` | key name: `C`, `F#m`, `Bb`, `Hmi` | unset | Key the chords **as written** are in (not the sounding key). Enables `original_key` and chord-name `favorite_key`. When unset, the app shows the first chord's key. |
| `capo` | integer | `0` | Capo fret the written chords are meant for. |
| `original_key` | key name | `key` + `capo` | Sounding key of the original recording, when it differs from the written chords played at the written capo. Needs `key`. |
| `favorite_key` | list, see below | none | Preferred ways to play it, as chord shapes. Needs `key`. |
| `favorite_transpose` | list, see below | none | Same as `favorite_key` but in half steps from the written chords; for files without `key`. |
| `tempo` | text containing a time signature: `4/4`, `3/4 (~90 BPM)` | unset | Shown as written. Its first `N/M` selects the group in `rhythms.txt`. |
| `rhythm` (or `rhythms`) | `label: id, …` or bare `id` | none | Strumming patterns from `rhythms.txt`: `verse: 8, r: 4`, or `3u`. Label is text up to the last `:`. |
| `tags` (or `tag`) | comma-separated | none | Free tags. Matching ignores case, diacritics and punctuation (`Táborák` = `taborak`); duplicates dropped. A dot nests: `rock.balady` also matches filter `rock`. |
| `autoscroll` | decimal `0`..`1` | unset | Autoscroll slider position; clamped. |
| `tuning` | text | `E A D G B E` | Display only. |
| `difficulty` | text | `novice` | Display only. |
| `song_genre` | text | empty | Display only. |
| `version_description` | text | empty | About **this version** of the song: what sets it apart from other versions (chords, arrangement, capo, source). Shown with the version. |
| `description` | text | empty | About **the song itself**, whatever the version: history, origin, authors (`Irish rebel song written by Dominic Behan`). Shown at the top of the song, collapsed to 3 lines until tapped. |

### Keys and transposition

A key name is a root `A`–`H` (case-insensitive; `H` = B natural, Czech/German), optional `#` or
`b`, then anything (minor suffix etc., ignored for interval maths). Intervals between keys are
taken the short way round (−5..+6 half steps).

The written chords at fret `capo` sound in `key` + `capo`. Without `original_key` that is taken
to be the original. Example: chords in `Am`, `capo: 0`, `original_key: Dm` → the original is 5
half steps higher than written.

### Favourite list

```
favorite-list  = entry *( "," entry )
entry          = [ "*" ] shapes [ "@" capo ]
shapes         = key name          ; in favorite_key
               / ["+" / "-"] digits ; in favorite_transpose, half steps from written
```

- `@capo` omitted means no capo. `*` marks the one that suits the singer best; it is the one the
  song opens in. Without `*`, the first entry.
- `favorite_key: Am@5` with `key: Am` = written shapes at capo 5. `favorite_key: D@1, *D@2, E` with
  `key: C` = D shapes (+2) at capo 1, D shapes at capo 2 (best), E shapes (+4) without capo.
- Entries that don't parse, or chord names when `key` is missing, are skipped individually.
- If both fields are present, their entries are concatenated (`favorite_key` first).

## Body

Everything after the header. Kept verbatim except for chord recognition: no reflowing, no
spelling fixes. Columns matter, so use spaces, not tabs.

### Chords

Three notations are accepted and may be mixed:

1. **Chord line above lyrics** (the native one). A line whose every token is a chord or chord
   notation is a chord line. Each chord applies to the lyric character in the same column on
   the next line; with no lyric line under it, the chords render on their own.
2. `[ch]C[/ch]`: Ultimate Guitar's wire format, same placement rules.
3. `{ch:C}` inline: the app's internal format, placed exactly where written.

A **chord** is a root `A`–`H` with optional `#`/`b`, optional quality/extension built from known
vocabulary (`m`, `mi`, `maj`, `min`, `dim`, `aug`, `sus`, `add`, digits, `#5`/`b9` style
alterations, `+`), optional `/bass`. `Em7`, `Hmi`, `Dsus4`, `D/F#`, `Cmaj7`. Repeated `m`
(`Hmm`) is not a chord; ordinary capitalised words aren't either, since the *whole* line must fit.

**Notation allowed on a chord line** (shown above the lyrics with the chords, never transposed or
looked up):

| Notation | Example | Meaning |
|---|---|---|
| Brackets around a chord | `(D)`, `[Am7]`, `{G}`, `<D>`, `\Dm` | Writer's own marks (optional, grouping, single strum…). Kept as typed; the chord inside is still a chord. |
| Group of chords in one beat | `[Am Am Em]`, `[{G}{C}]` | Several chords over one syllable/bar. |
| Alternative | `D (/C)`, `G\E`, `Dm(\F)` | Play D or C instead. `/` between two plain chords is a slash bass (`D/F#`), not an alternative. |
| Rest | `-`, `- -`, `F-`, `{Am-}` | Beats without a new chord. |
| Bar lines, repeats | `\|`, `[:`, `:]`, `\|:`, `:\|`, `2x`, `(3x)`, `x4` | Structure. |
| Continuation | `...`, `…`, `[D ...` | The run continues on the next chord line. |
| Aside at end | `G D A D (R: + D)` | Note for the whole line, moved behind the lyrics. |

A chord line may be **forced** with a leading `^` and/or trailing `$` (removed on read) when the
heuristic would miss it. Prefer `$`: it doesn't shift columns.

**Not chord lines:** a tab staff (`E-------`), a strumming pattern in braces (`{D - D -}`,
`{D---}`), any line with a non-chord word.

### Sections

A label at line start opens a section that runs to the next blank line or label:

| Label | Section |
|---|---|
| `1.` … `99.` | verse (all numbered verses are one kind) |
| `R:` `Ref:` | chorus (refrain) |
| `B:` | bridge |
| `I:` | intro |
| `O:` | outro |
| `M:` `C:` `Rec:` `Coda:` | other kinds |

Letter labels may carry one digit (`R2:`, `B1:`) and are case-insensitive. Behaviour on display:

- **Reference.** A label with nothing after it, or only a repeat count (`R:`, `R: 2x`, `B: (3x)`),
  repeats the first section of that kind written out earlier. Unless the user turns it off, the
  app expands it in place. `R` and `R2` are distinct kinds; `R:` and `Ref:` are the same.
- **Chord line as section.** `I: Am Am`, `B: Am F [Am Am Em] Am` carry chords with no lyrics.
- **Chord hints.** A later verse written without chords may borrow, line by line, the chords of
  the first verse with chords (choruses: of the first chorus) as hints.
- **`C ...` continuation.** A chord line `C ...` means: the lyric lines below continue the chord
  pattern of the nearest earlier block that starts with `C`.

### Annotations

- `{text}` on a lyric/own line (`{slower}`, `{pick}`) is a performance note, shown as written.
- `N. verze: [D]` lines and other prose are plain text.

## Write-back

The app changes song files only in these ways:

| User action | Header line written | Removed when |
|---|---|---|
| Save favourite keys | `favorite_key: …` if the file has `key`, else `favorite_transpose: …` | list empty |
| Change autoscroll speed | `autoscroll: 0.42` (2 decimals, `.` separator) | — |
| Edit tags | `tags: a, b` | no tags |

Guarantees: only that header line changes. An existing line of the same field (any spelling,
including `tag`, `favourite_key`) is replaced in place and duplicates removed; otherwise the line is
appended to the end of the header. Body, other headers, unknown headers and line endings are
untouched.

**Save as song file** writes a new file: `song_name`, `artist_name`, then each of `key`, `capo`
(if > 0), `tempo`, `language`, `tags`, `description` when set, then `version_description` naming the source;
blank line; body converted back to chord lines above lyrics; trailing newline.

## Not stored in the file

Per-song view state lives in the app database and is exported by *Settings → export app data*
(JSON): column count, text size, current transposition and capo, play history, playlists,
favourites. Fields that *are* in the file are re-read on every rescan; app-side values only
override them where listed above.

## Known gaps

- A section label directly after the header is swallowed by it (see *Structure*).
- `language` accepts only `cz` and `en`.
- `chords.txt` fingerings are guitar-only (6 strings).
