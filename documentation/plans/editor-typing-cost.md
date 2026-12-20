<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: a letter typed in a long song costs about what it costs in a short one

**Status:** partly done. Written on 2026-12-20 against `main` at `bbd89aff34`, from the 86th review's plan and what
carrying it out found. Done: the Visual pane's write no longer clears the bar's summary cache ("Keep a letter typed
on the song editor's Visual pane from reading the whole song again for the bar's summary.", its test seen failing
first). Two other items were dropped after their proving tests failed, and their sound replacements are below. The
measuring step was not run. `editor/` is
`presentation/feature-editor/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songEditor/`.

## Measured

**Desktop** (the release app of `bef08fa93d` on a Windows 11 laptop at 200 % scaling; 40 letters sent back to back,
the time to the first redraw after the burst divided by 40):

| Song (lines, shape) | Visual pane, ms a letter | Text pane, ms a letter |
|---|---|---|
| 200, verses | 11.2 | 4.2 |
| 500, verses | 10.3 | |
| 1,000, verses | 14.9 | |
| 2,000, verses | 25.9 | 37.3 (at the end), 38.0 (at the start) |
| 200 / 500 / 1,000 / 2,000, one block | 12.5 / 12.2 / 13.4 / 26.1 | |

**Web** (the production build of `bef08fa93d`, headless Chrome on the same laptop; each letter typed once the one
before was drawn; main-thread work per letter / median latency from key to frame, in ms):

| Song | Text pane, 1x | Text pane, 6x |
|---|---|---|
| 200, verses | 15.2 / 32 | 22.7 / 58 |
| 2,000, verses | 41.8 / 43 | 67.7 / 269 |
| 2,000, one block | 51.5 / 52 | 86.3 / 360 |

On the Visual pane a 200-line song in verses costs 61 / 29 at 1x and 104 / 42 at 6x. At 2,000 lines it costs 160 to 590
/ 117 to 135 at 1x, and a one-block song at 6x costs 4,000 to 8,000 / about 940.

On the web, the Visual pane's work per letter grows 6 times from 200 to 2,000 lines in verses and 7 to 13 times in one
block, and a block costs 2.2 to 3.6 times verses of the same length. The Text pane follows the desktop's curve, which is
Compose laying out the whole text on every letter (by design, `ui/chordProField/CLAUDE.md`, "Highlighting"). Opening a
2,000-line one-block song on the Visual pane draws no frame for 0.53 s at 1x and 6.8 s at 6x (0.21 / 1.95 s in verses,
0.10 / 1.36 s on the Text pane).

Parse costs on the laptop's JVM: one `ChordProTextReading` with its `blocks` takes 1.0 ms at 500 lines, 1.2 ms at 1,000,
and 2.4 ms at 2,000 (122,000 characters).

## What a letter costs on the Visual pane (read in the code)

Per letter, all on the main thread:

1. `BackingDraft.readingOf(new text)`, the parse the page draws from (needed);
2. `EditorBackingField.write` → `fieldTextOf`:

   ```kotlin
   fun fieldTextOf(text: String): String {
       val copies = SongBackingText.builtInCopiesOf(songRenderer.fileTextOf(textFieldState.text.toString(), notation), builtIns)
       return songRenderer.editorTextOf(SongBackingText.savedTextOf(text, builtIns, copies), notation)
   }
   ```

   `builtInCopiesOf` parses for itself (`BackingDraftReading(text)`), and `editorTextOf` is
   `ChordProNotation.convertText`, which parses the whole text whatever the notation;
3. the field's change comes back through `FollowFieldAndStopWithEditor` → `EditorBacking.follow(typed)` →
   `field.draftTextOf(text)` = `SongBackingText.openedTextOf(standardTextOf(text), builtIns)`: another `convertText`
   and a third `builtInCopiesOf`, for the very text the pane has just written.

That makes about four whole-song parses a letter where one is needed. `SongRenderer`'s two memos hold one entry each,
and `EditorSession.isUnsaved`, run on every letter, shares `lastEditorText` with `fieldTextOf`, so they evict each
other.

## What was tried and dropped (do not try again as written)

- **The built-in copies kept, keyed by the text's directive lines.** Wrong in two cases. First, deleting a grid's only
  bar line (`| G . . . |`) changes the copies: an empty grid is no grid span, so its section's style is no longer
  played, and that line is no directive. Second, a directive broken over lines with a trailing backslash is another
  kind of line the key misses. The fallback (handing `builtInCopiesOf` the draft's reading) reads a different text,
  the opened draft rather than the field's, so it is not equal either.
- **The field's own write not followed back.** The round trip `draftTextOf(fieldTextOf(draft)) == draft` fails for a
  section's style picked as a built-in by its id: `EditorStyleWrites` → `withSectionStyle` writes the id, and the field
  read back opens it as a copy. So today's follow does move the draft, and skipping it would leave draft and field
  apart. Save writes the field.

## Steps

### 1. Measure before designing

Time 40 letters typed one at a time (from `performTextInput("a")` to the end of `waitForIdle()`) on both panes. Use a
temporary test on the `EditorTypingCostTest` harness in `tools/screenshots`
(`runAppTest(window = TestWindow.DESKTOP, libraryFiles = …)`), with nanoTime accumulators around each suspect below.
Both are scratch edits, deleted before any commit and never named in docs. The songs: the longest demo song
(`tools/screenshots/library/library/songs/tina_turner-proud_mary.cho`), the demo songs joined to past 2,000 lines (each
without its title, artist, and cover lines, built by the probe), and, where `local.properties` names the private
corpus, its longest song. Run one song per launch with nothing else running, before any fix and after the last.

Suspects on the Text pane, most likely first: Compose's own layout of the whole text (the floor: a bare
`BasicTextField` with the same text and style, and the editor's field with `outputTransformation = null`);
`FieldFontStyles.transformOutput` → `ChordProTokenCache.tokensOf` (two whole-text compares, `highlight`, and
`keptFontStyles` over every token, the compare also on every drawing of the lines); `FieldProblems.problemsIn` (a
whole-text common prefix and suffix whenever a problem exists); `ChordProSummaryCache.summaryOf` on a chord line; and
`EditorSession.onEditorTextChanged`'s `isUnsaved` with `SongRenderer`'s evicted memo (count `convertText` calls). On the
Visual pane: `fieldTextOf`, `draftTextOf`, `builtInCopiesOf`, `convertText`, and `visualPartsOf`.

A suspect that grows with the song and costs more than 1 ms a letter at 2,000 lines gets a fix at its cause, one commit
each. If Compose's layout is most of the Text pane's cost, it is Compose's, and that is said rather than worked around.

### 2. The Visual pane reads each text once

- **Keep the copies across edits that provably change nothing they read.** `ChordProSummaryCache` already knows which
  edits are harmless (a plain lyric edit outside tabs and grids, through `ChordProTextChange.between`). Expose that rule
  from `:libs:chordpro` and keep the built-in copies across exactly those edits, recomputing on any other. The same rule
  then serves the summary and the copies, and its tests cover both. `SongBackingText.openedTextOf` takes the copies as
  a parameter for `draftTextOf` (keep the old overload for the Backing screen).
- **The follow back**: make the round trip hold instead of skipping it. Either the field's write of a built-in section
  style is read back as the id it wrote, or the draft takes the copy. Pick by which one `EditorStyleWrites` and Save
  mean, then skip the follow of the field's own write only once the round-trip test passes for every text below.
- **`convertText`** is the one conversion left per write. Leave it unless step 1 shows it above 1 ms a letter at 2,000
  lines. In that case, convert only the stretch `replaceChanged` writes. Notation conversion works line by line, so
  that is lossless.

### 3. One-block songs on the Visual pane (the web's worst case)

A part is composed whole (`ui/visual/WindowedPart.kt`: `if (isComposed) { content() } else { PartPlaceholder(…) }`), so
a 2,000-line block is composed, measured, and drawn at once, when opened and again as it is typed into. The fix is to
window the rows inside a part (`ui/visual/PartLines.kt`), as the parts are windowed already. It is measured by step 1's
probe on the web build before it is designed.

## Tests

No timed UI assertion. Their signal (1.4 to 2.4 times) sits inside this laptop's noise, and a fix leaves one reading and
one conversion per letter, both linear. What the fixes change is how many times a text is read per letter, and that is
counted exactly:

- `EditorBackingFieldTest`: the copies are worked out again only for an edit the harmless-edit rule does not cover
  (counted). For a set of texts and every edit kind, kept copies equal a fresh `builtInCopiesOf`. The texts: the demo
  "House of the Rising Sun", a song naming a built-in by its song line, one naming built-ins by two sections, one with
  a block of its own named as a built-in, one with a broken track line, one with an `abc` block holding a line starting
  with `{`, a grid whose only bar line is deleted, and a directive continued with a backslash.
- The round trip, `draftTextOf(fieldTextOf(draft)) == draft`, after each edit the Visual pane makes (a lyric letter, a
  chord, a bar added, a section's style picked as a built-in), in the standard and the German notation.
- Each Text pane fix gets a counting unit test of its own class, seen failing first.
- Step 3: the editor opened on a one-block song of 2,000 lines composes only the rows near the screen (counted).
