<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Turn a written line into an offset one way, a lone carriage return included, through one public helper in `ChordProLines`

**Challenged:** amended — a CR-only text never reaches most of these offsets: `ChordProCaretDirectives.at` / `onLine` (and `ChordProCaretSections`, and the rest of `edit/Caret*`) read `\n` only, so `trackAdded` and `fillOf` return null on a CR-only text before any line offset is taken. The CR-only claims and tests are narrowed to the helper and `grooveLineFor` (which does not go through `at`), and the CRLF bug the plan undersold is made the main one (`grooveLineFor` puts the caret between `\r` and `\n`). `EditOnText`'s `lineCountOf` is kept apart from `lineStartOffsets(text).size`, which differ for a text ending in a line break.

**Kind:** bug (editing)  ·  **Severity:** low  ·  **Platforms:** all
**Files:** `libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/syntax/ChordProLines.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/edit/ChordProCaretTracks.kt`,
`presentation/feature-editor/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songEditor/EditOnText.kt`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/edit/ChordProCaretTracksTest.kt`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/syntax/` (a `ChordProLinesTest.kt`, new or existing),
`presentation/feature-editor/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songEditor/EditOnTextTest.kt`

## Problem

Three helpers turn a written line number into a character offset, and they disagree on a lone `\r`:

- `libs/chordpro/.../syntax/ChordProLines.kt`, `lineStartOffsets` (internal): `\r\n`, `\n`, and a lone `\r` each end
  a line. This is what the scanner's line indexes mean (`splitLines` folds all three).
- `presentation/feature-editor/.../songEditor/EditOnText.kt`, `lineStartOf`: the same three. It is a copy:

  ```kotlin
  when (text[offset]) {
      '\n' -> counted++
      '\r' -> if (text.getOrNull(offset + 1) != '\n') counted++
  }
  ```
- `libs/chordpro/.../edit/ChordProCaretTracks.kt`, private `lineStartOf`, and its neighbours: only `\n`.

  ```kotlin
  private fun lineStartOf(text: String, line: Int): Int {
      var offset = 0
      repeat(line) {
          val next = text.indexOf('\n', offset)
          if (next < 0) return text.length
          offset = next + 1
      }
      return offset
  }
  ```

  The same file's `grooveLineFor` counts the caret's line with `count { it == '\n' }` and finds a line's end with
  `indexOf('\n', start)`. `lineAt` does the same. `lineAdded` writes a new track line with a bare `"\n"`.

**The editor's text can hold a lone `\r`.** The field is the file's text, converted only for notation
(`SongRenderer.editorTextOf`, `ChordProNotation.convertText`). Nothing normalizes line breaks on the way in, and
`ChordProLines.lineSeparatorOf` deliberately keeps a CR-only file ("an old Mac export") byte for byte through edits. Such
a file reaches the library through sync, which never looks inside files, or through any import that keeps bytes.

**In a CRLF song** (any file written on Windows) the start offsets agree, but:

- `grooveLineFor` returns `text.indexOf('\n', start)`, the offset *between* the groove line's `\r` and `\n`. The Backing
  menu's Add track puts the caret there (`EditorBackingWrites.kt`), so whatever is typed next splits the CRLF.
- `lineAt` keeps the `\r`, and `lineAdded` writes a lone `\n` into a CRLF file. That leaves it mixed, and
  `lineSeparatorOf` then answers for the whole file.

**In a CR-only song** `grooveLineFor` takes line indexes from `ChordProLineScanner` (three-way), then turns them into
offsets counting `\n` only: it counts the caret's line as 0 and lands at the text's end. `trackAdded` and `fillOf` have
the same mismatch, but they never reach it: they start at `ChordProCaretDirectives.at`, which (with `onLine`,
`ChordProCaretSections`, and the rest of `edit/Caret*`) reads lines by `\n` alone and finds no directive in a CR-only
text, so they return null. Making the whole caret family three-way is out of scope here (a CR-only file is an old Mac
export, rare); this plan makes the offset rule one and correct, so that such a change later has one helper to use.

## Fix

1. In `ChordProLines` add one public helper, KDoc'd, with the three-way rule `lineStartOffsets` already has:
   `public fun lineStartOf(text: CharSequence, line: Int): Int` (the text's end past its last line). Add
   `public fun lineEndOf(text: CharSequence, start: Int): Int` too (the offset of the break ending the line that starts
   at `start`), which `ChordProCaretTracks` needs. `ChordProLines` is `internal object`. Either make the object
   `public` with only these two members public (the rest marked `internal`), or put the two functions in a small public
   object beside it in `syntax/` (`ChordProLineOffsets`). Recommended: the second, which leaves `ChordProLines`'s
   internal surface untouched. Express `lineStartOffsets` and the new helpers through one scan, so there is one rule.
2. `ChordProCaretTracks`:
   - `lineStartOf` becomes the helper.
   - `lineAt` and `grooveLineFor`'s line end become `lineEndOf`.
   - `grooveLineFor`'s caret line is counted with the same rule (the number of line starts at or before the caret).
   - `lineAdded` writes `ChordProLines.lineSeparatorOf(text)` instead of `"\n"`, both before and after, and its
     `endsWith('\n')` check becomes "ends with a line break" (`ChordProLines.endsWithLineBreak`, already there).
3. `EditOnText.kt`'s `lineStartOf` is deleted, and its callers (`editOnText`, `fieldLineOf` if it uses it) call the public
   helper. Its line counter (the function under "How many lines [text] has, counted as [lineStartOf] counts them") is
   rewritten over the same rule. It is **not** `lineStartOffsets(text).size`: `lineCountOf("a\n")` is 2 (the empty line
   after the break counts) while `lineStartOffsets` drops the start past a final break and gives 1. `fieldLineOf`
   subtracts two counts, so either rule works only if both texts use the same one; keep `lineCountOf`'s own (a break
   always starts one more line), written with the helper's break rule, and say so in its KDoc. `EditOnTextTest` keeps
   its cases against the helper.
4. `ChordProCaretTracks` and `EditOnText.kt` are the only callers changed. `BackingDraftAreas.lineStartsOf` (`:presentation:music`)
   counts over already-split lines joined by `\n` and is not one of these; leave it.

## Tests

- **`ChordProLines`:** `lineStartOf` on `"a\rb\r\nc\nd"` gives 0, 2, 5, and 7 for lines 0 to 3, and the length for
  line 9. `lineEndOf` gives each line's break.
- **`ChordProCaretTracksTest`:** a groove written with CRLF breaks. `trackAdded` (through its public entry), `fillOf`,
  and `grooveLineFor` give the same result as for the `\n` text, with every `\n` replaced by `\r\n` and caret offsets
  moved by the same amount; the result holds no lone `\n`, and `grooveLineFor`'s offset is the `\r`'s, never the `\n`'s.
  The same groove with CR-only breaks: `grooveLineFor` gives the offset of the groove line's `\r` (not the text's end)
  for a caret on a later line of that groove. Do not assert `trackAdded` or `fillOf` on CR-only text (see Problem).
- **`EditOnTextTest`:** still passes through the shared helper. Add a CR-only case if it has none.
