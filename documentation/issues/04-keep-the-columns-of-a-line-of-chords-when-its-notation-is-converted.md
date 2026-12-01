<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Keep each bracket's column in a placed row of chords when its names are rewritten

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** all
**Challenged:** amended — Option A kept (the owner's standing rule: a chord stays over its column through import,
transposition, and notation conversion, spacing may change, never alignment), with three fixes: the one-space floor
turned placed rows into instrumental bars (`[G]  [Am]` → `[Sol] [Lam]`, saved back as `[G] [Am]`; the plan's table had
`[G]   [Am]`, which its own rule cannot give), so a row keeps its placement; the editor's caret mapping after a
transposition (`ChordProOffsetMapping.transposedColumn`) assumed gaps never change and is updated; the one-time import
difference and the German reader's Save are named. The preamble line above the title is removed. Plan 03 (same lane,
before this) no longer changes `isPlacedChordLine`, so the shared test is today's.
**Files:** `libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/syntax/ChordProChordRewriter.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/syntax/ChordProOffsetMapping.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/edit/ChordProChordLinesAbove.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/chords/ChordProNotation.kt` (KDoc of `convertText`),
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/ChordProSplitter.kt` (KDoc of `comparable`),
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/chords/ChordProNotationTest.kt`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/chords/ChordProLatinNotationTest.kt`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/chords/ChordProTransposerTest.kt`,
`libs/chordpro/CLAUDE.md`, `libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/chords/CLAUDE.md`,
`presentation/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songEditor/CLAUDE.md`

## Problem

A file whose chords are in Latin names, opened in the editor with the standard notation set (`SongRenderer.editorTextOf`
→ `ChordProNotation.convertText(fileText, STANDARD, STANDARD)`):

```
   [do]     [sol]   [lam]   [fa]
No te preocupes mi amor dulce
```

becomes, in the field, `   [C]     [G]   [Am]   [F]` (every later chord slides left by what the names before it lost),
so the editor's Move into lyrics (`ChordProChordLinesAbove.merged`) gives `No [C]te preocu[G]pes mi[Am] amor [F]dulce`,
where the file's own columns give `No [do]te preocup[sol]es mi am[lam]or dulce [fa]`.

Cause: every path that renames chords in a raw text goes through `ChordProChordRewriter.rewriteChordNamesInText`, whose
lyrics branch rewrites brackets in place and lets the rest of the line slide:

```kotlin
environment == TAB -> tabLineIndices += index
environment == GRID -> lines[index] = rewriteGridLine(rawLine, line.trimmed, rename)
environment in ChordProEnvironments.delegateEnvironments -> Unit
else -> lines[index] = rewriteLyricsLineChords(rawLine, rename)
```

Only a tab keeps columns (`ChordProTabTransposer.rewriteChordLine` pads an unbracketed chord row,
`ChordProTabColumns` widens fret columns). Paths, all through that function, for the row
`   [C]      [G]     [Am]    [F]` or the Latin one above:

| Path | Call | Bracketed chord-only row today |
|---|---|---|
| Editor field from the file | `SongRenderer.editorTextOf` → `convertText(file, STANDARD, reader's)` | slides (`[sol]`→`[G]`; to Latin `[G]`→`[Sol]` pushes the rest right: `   [Do]      [Sol]     [Lam]    [Fa]`) |
| Save, stored draft | `SongRenderer.fileTextOf` → `convertText(field, reader's, STANDARD)` | slides back |
| Editor transposition | `SongRenderer.transposeText` → `ChordProTransposer.transposeText` between two `convertText`s | slides (`   [Db]      [Ab]     [Bbm]    [Gb]`) |
| Import's normalization | `PrepareImportUseCaseImpl.prettified` → `convertText(…, STANDARD, STANDARD)` | slides |
| `ChordProSplitter.comparable` | `convertText(…, STANDARD, STANDARD)` | slides (same text as the import writes) |
| Viewer transposition, capo charts, SongbookPro backups | `SongAsPlayed`, `CapoChart`, `SongbookProBackup` → `transposeText` / `convertText` | slides |

## Fix

A row that is only bracketed chords and whitespace, and is **placed** (the test `ChordProChordLinesAbove` already
makes: indented, or two chords two columns apart, every bracket a chord), keeps each bracket where it stood when a name
changes length, by taking spaces from or adding spaces to the gap after it. Nothing else changes: a line with anything
else on it, an unplaced row (`[Am] [G]`, an instrumental bar), a row whose gaps hold anything but U+0020 (a tab: left
exactly as `rewriteLyricsLineChords` leaves it today), and the whitespace before the first and after the last bracket.

**Share the test.** In `ChordProChordLinesAbove`, make `isPlacedChordLine(line: String): Boolean` `internal` (it is
`private` now; plan 03 leaves its body as it is) and call it from `ChordProChordRewriter` (`syntax/` already imports
`edit/`, in `ChordProHeaderLayout` and `MetadataKind`).

**The rewrite**, in `ChordProChordRewriter`:

```kotlin
/** [rewriteLyricsLineChords], except that a placed row of chords keeps each bracket in its column where its spaces allow. */
private fun rewriteLineChords(rawLine: String, rename: (String) -> String): String {
    val rewritten = rewriteLyricsLineChords(rawLine, rename)
    if (rewritten == rawLine || !ChordProChordLinesAbove.isPlacedChordLine(rawLine)) return rewritten
    return keepingBracketColumns(original = rawLine, rewritten = rewritten)
}
```

`keepingBracketColumns`: take `ChordProDirectives.brackets` of both lines (the same count, since only contents change);
return `rewritten` unchanged if any gap between two brackets holds a character other than `' '`. Otherwise build: the
original's leading whitespace, then for each bracket its rewritten text followed, if another bracket comes after it, by
`max(1, original[next].range.first - built.length)` spaces, and after the last bracket the original's trailing text as
it was. **Then keep the placement**: if the built row is not placed (`isPlacedChordLine` false, which can only happen to
an unindented row whose every gap of two or more was eaten by a longer name), build it again with the first gap that was
two spaces or more in the original given at least two. A placed row must stay placed, or the next rewrite would stop
keeping its columns and Move into lyrics would read it as an instrumental bar. In a row of brackets and spaces an index
is a column (chord names are BMP characters, `♯`/`♭` included).

Then the `else` branch of `rewriteChordNamesInText` calls `rewriteLineChords` instead of `rewriteLyricsLineChords`.
Leave the other callers of `rewriteLyricsLineChords` (directive values, tab and grid labels,
`ChordProTabTransposer.rewriteChordLine`'s bracketed branch) as they are: a bracketed row inside a tab is out of scope.

It applies to every rewrite (notation conversion both ways, the import, `comparable`, the editor's and the viewer's
transposition, capo charts). Probed with exactly these rules (row → through → back):

| Row | Through | Converted | Back | Exact |
|---|---|---|---|---|
| `   [C]      [G]     [Am]    [F]` | Latin / German / +1−1 | `   [Do]     [Sol]   [Lam]   [Fa]` / unchanged / `   [Db]     [Ab]    [Bbm]   [Gb]` | the row | yes |
| `    [Bb]  [F]   [Bbm7]   [Eb]` | Latin / German / +1−1 | `    [Sib] [Fa]  [Sibm7]  [Mib]` / `    [B]   [F]   [Bm7]    [Eb]` / `    [B]   [Gb]  [Bm7]    [E]` | the row | yes |
| `  [C]\t[G]  [D]` (a tab in a gap) | all three | rewritten as today | the row | yes |
| `[C] [G]` (unplaced) | all three | rewritten as today | the row | yes |
| `[G]  [Am]` | Latin / +1−1 | `[Sol]  [Lam]` / `[Ab]  [Bbm]` | `[G]    [Am]` / `[G]   [Am]` | **no** |
| `[G]  [Am]   [F]` | Latin | `[Sol]  [Lam] [Fa]` | `[G]    [Am]  [F]` | **no** |
| `  [C] [G]` | Latin / +1−1 | `  [Do] [Sol]` / `  [Db] [Ab]` | `  [C]  [G]` | **no** |

Every row stays placed through every step. A row comes back inexact only where a name grows by more than its gap
allows (Latin names, `Sol` two longer than `G`; transposition, `C` → `Db`; German into the file, `B` → `Bb`), which
no rule can undo: `[G]  [Am]` and `[G]   [Am]` convert to the same row. Field → file → field for a **Latin** reader is
exact whatever they typed (into the file names only shrink, so no floor is reached: `[Sol]  [Lam] [Fa]` → `[G]    [Am]  [F]`
→ `[Sol]  [Lam] [Fa]`), so the field never changes under them.

What it costs, all after an edit (Save is enabled only when the field differs from the file, `canSave =
hasUnsavedChanges && !isSaving` in `LoadedSongEditor`, and every unsaved-text and draft comparison is made in the
field's notation with `editorTextOf` on both sides, so an unedited song never reads as unsaved and "a file opened and
saved unedited is byte-for-byte unchanged" holds):

- a Latin reader's Save writes such a row with its later chords a column or two further right than the file had them;
- a German reader who types a placed row where a `B` (B flat) has no room to grow sees it a column wider after Save
  (`EditorSession.writeEditorText` brings the field to what was written, as it does for a `♭` typed), and a draft
  restored after process death likewise;
- an import of a Latin- or German-named source that was imported **before** this change compares as changed once
  (`ChordProSplitter.comparable` of the incoming text keeps columns, the library's copy slid), so the review offers to
  replace it rather than saying it is already there; replacing it writes the columns kept. Standard-notation files
  (every one an import or the editor wrote, and every shared link) are returned unchanged by `convertText`'s early
  return and never compare differently.

**The caret after the editor's transposition.** `ChordProOffsetMapping.transposedColumn` maps a caret between brackets
as `column + shift` (the sum of the earlier names' growth), which is wrong once gaps change: before `  [C]  [G]` with the
caret just before `[G]` (column 7), after `  [Db] [Ab]` it would land at 8, inside `[Ab]`. Map a caret in the gap before
bracket *i* by its distance `d` to that bracket's `[`: `max(newPreviousEnd + 1, newRange.first - d)`, where
`newPreviousEnd` is the new `]` of bracket *i − 1* (or the line start for the first, whose leading text is unchanged).
For a line whose gaps did not change this is exactly today's `column + shift`.

## Tests

In `ChordProLatinNotationTest` (or `ChordProNotationTest`, beside `a shorter chord name keeps the columns of a tab`):

- `a placed row of Latin chords keeps its columns in the standard notation`:
  `convertText("   [do]     [sol]   [lam]   [fa]\nNo te preocupes mi amor dulce", STANDARD, STANDARD)` equals
  `"   [C]      [G]     [Am]    [F]\nNo te preocupes mi amor dulce"`, and `ChordProChordLinesAbove.merged` of it equals
  `"No [C]te preocup[G]es mi am[Am]or dulce [F]"`.
- `a row that is not placed is rewritten in place`: `"[do] [sol]\nNo te preocupes"` gives `"[C] [G]\nNo te preocupes"`;
  a lyric line with chords in it and a row with an annotation (`   [*Intro]   [sol]`) are rewritten as today.
- `a placed row converted to a notation and back is returned as it was`, over the rows marked "yes" above through
  `LATIN` and `GERMAN`, asserting the converted texts given.
- `a placed row stays placed where a longer name eats its gap`: `convertText("[G]  [Am]", STANDARD, LATIN)` equals
  `"[Sol]  [Lam]"`, and `ChordProChordLinesAbove.hasChordLinesAbove` of it over a lyric is still true.
- `a Latin field comes back from the file as it was typed`: `convertText(convertText("[Sol]  [Lam] [Fa]", LATIN,
  STANDARD), STANDARD, LATIN)` equals `"[Sol]  [Lam] [Fa]"`.

In `ChordProTransposerTest`: `transposeText("   [C]      [G]     [Am]    [F]", 1)` equals
`"   [Db]     [Ab]    [Bbm]   [Gb]"`, and `transposeText` of that by −1 returns the original; and
`transposedOffset("  [C]  [G]", "  [Db] [Ab]", 7)` equals `7` (before `[Ab]`), `transposedOffset` of `5` (right after
`[C]`) equals `6` (right after `[Db]`).

Run `./gradlew :libs:chordpro:desktopTest`, then `:libs:chordsheet:desktopTest` and `:domain:implementation:desktopTest`,
whose import and capo-chart tests go through `convertText`/`transposeText` and may hold a placed row.

**Documentation.** Update `convertText`'s KDoc ("leaving every other character where it was" / "Converting a text out of
a notation and back into it returns it, apart from …") to name the row rule and its exception (a row a longer name does
not fit in comes back with its later chords moved), and `comparable`'s ("a German chart imported again is the file it
became the first time": not for one imported before rows kept their columns). Stale lines:

- `libs/chordpro/CLAUDE.md`: "**Text edits keep every other byte.** … transposition, and notation conversion edit the
  text" → add "but a placed row of bracketed chords, whose spaces move so each bracket keeps its column".
- `chordpro/chords/CLAUDE.md`, the `convertText` boundary bullet: add the row rule and "a row a longer name does not fit
  in comes back with its later chords moved, still placed".
- `ui/screens/songEditor/CLAUDE.md`: "Tab string names convert with the chords, columns kept; a file opened and saved
  unedited is byte-for-byte unchanged." → "Tab string names and a placed row of bracketed chords convert with the
  chords, columns kept; …".
