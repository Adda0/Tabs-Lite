# Song folder tables: `tabslite-rhythms/1`, `tabslite-chords/1`

Two shared plain-text tables kept next to the songs. Read on every scan of the folders; never
written by the app. A table that fails to read is skipped and logged; songs still import.
Reference implementation: `utilities/SongFolderTables.kt`.

## Rhythms

File `rhythms.txt`. Strumming patterns, numbered per time signature, referenced from a song's
`rhythm` header.

```
# comments start with #
4/4

  | 1 & | 2 & | 3 & | 4 &
3 | D - | D U | - U | D U (klasický táborák)
3u| D - | - U | - U | D U
```

Line by line, after stripping trailing whitespace:

| Line | Meaning |
|---|---|
| starts with `#` (after indentation) | comment |
| `N/M` alone | starts the group for that time signature |
| starts with `\|` | the current group's beat header |
| `<id> \| <cells>` | a rhythm: id = digits then optional letters (`3`, `3v`, `9d`); the rest of the line, trimmed, is its pattern |
| anything else, or before the first group | ignored |

Cells are separated by `|`; strums within a cell by spaces. `D`/`U` strong down/up, `d`/`u` light,
`-` no strum; other tokens (`vvv`) are shown as written. A trailing `(note)` is kept with the
pattern but not drawn as a cell. A repeated id in one group: the last wins.

A song's `rhythm: verse: 8, r: 4` looks up ids `8` and `4` in the group named by the first `N/M` in
its `tempo`. An unknown id or missing tempo still lists the reference, without a pattern.

## Chords

File `chords.txt`. Guitar fingerings shown before any fetched online.

```
chord |E|A|D|G|B|e|
–––––––––––––––––––
C     |x|3|2|0|1|0|
A4    |0|0|2|2|3|0|
```

- A row is `<name> |` followed by exactly six `<fret>|` cells, low E to high e. A fret is a number
  (`0` open) or `x`/`X` (muted). Whitespace around cells is free.
- Every other line (header, separator, comments, prose) is ignored, since its cells aren't frets.
- A name listed again adds another fingering. Names are matched the way chords in songs are
  looked up, so Czech/German spellings work (`Hm` serves `Bm`).
- Each scan replaces all fingerings previously imported from this file.
