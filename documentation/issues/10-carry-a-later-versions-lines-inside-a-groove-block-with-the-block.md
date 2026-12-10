<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Carry a later version's lines inside a closed groove block with the block, through every move, copy, and removal

**Kind:** bug (file format) · **Severity:** high · **Platforms:** all
**Files:** `libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/backing/ChordProBacking.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/backing/BackingStyle.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/backing/BackingNormalization.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/backing/CLAUDE.md`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/backing/GrooveBlockTest.kt`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/backing/format/BackingFormatV1.kt`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/backing/format/BackingFormatTest.kt`,
`documentation/BACKING_FORMAT.md`
**Challenged:** amended — step 5 kept a block's old other lines when a style read from another text (a library groove
picked into a song, a song's groove saved over a library file) was written over a block of its name, losing the copy's
lines; such a block is now rewritten whole. A line inside a delegated environment (an `abc` tune's directive) is never a
block's, and the spec text now says how selectors, continued lines, and a comment above the start line are read.

## Problem

The format is frozen once 6.0.0 ships, and its "Rules for writers" invite a later version to add "a new directive name,
which an older reader ignores", and promise that a `requires` groove is kept "exactly as written". But a groove block, as
the code reads it, is only its start line, its track and fill lines, and its end line
(`ChordProBacking.kt`, class `Block`):

```kotlin
/** Every line of the block: its start line, its track and fill lines, and its end line. */
val lines = listOf(styleLine) + trackLines + listOfNotNull(endLine)

/** The block as written, closed by an end line where it was left open. */
val writtenLines = lines.flatMap { it.writtenLines } + listOfNotNull(BackingStyleLines.END_LINE.takeIf { endLine == null })
```

`lines` is what `withGroovesAtTop` (Prettify) moves, what `withoutStyle` and `withNamesMoved` delete, and `writtenLines` is
what a `requires` groove is copied as (`style.copy(writtenLines = writtenLines)`). Any other line between the start and the
end line stays behind. Verified at HEAD with a probe; Prettify on

```
{title: T}

[G]Words

{x_campfire_start_of_groove: label="A" requires="accents"}
{x_campfire_track: kick: x . x .}
{x_campfire_accent: kick 1 3}
{x_campfire_end_of_groove}
```

gives

```
{title: T}
{x_campfire_start_of_groove: label="A" requires="accents"}
{x_campfire_track: kick: x . x .}
{x_campfire_end_of_groove}

[G]Words

{x_campfire_accent: kick 1 3}
```

The later version's line is cut off its groove in the user's own file. `withoutStyle(text, "A")` leaves
`{x_campfire_accent: kick 1 3}` orphaned; `stylesIn(text).single().writtenLines` is the three lines without it, so a copy of
the `requires` groove into another song (`linesOf`, `withStyle`) drops it, breaking "exactly as written". A `# comment`
written inside a block is stranded by Prettify the same way (probed). The 76th sweep left "foreign directive lines do not
travel when a groove is copied into a song" open; this closes it for lines inside a block.

The spec (`documentation/BACKING_FORMAT.md`, the start/end section) defines a block by its track and fill lines alone and
never says what another line between them is.

**Why the reviewer's option (a) is narrowed here.** Option (a) as proposed makes a block "every written line from its
start line to its end line (or to the next start line or the text's end for one left open)". Taken literally that breaks
two things, so the plan narrows it:

- A block left open reaches to the next start line or the text's end, across the song's lyrics (the shape the 77th's F4
  fix handled: an open block at the top, `[G]Words`, then a stray track line). Counting every line of that span as the
  block's would make `withoutStyle` delete lyrics and Prettify move them. So a block left open keeps only its start line
  and its track and fill lines, as now. Writers always write the end line, so a later version's lines live in closed
  blocks.
- Even in a closed block, a lyric line or a standard directive between the start and end lines is the song's (a hand
  edit can put one there); removing the groove must never delete it. And a `{x_campfire_groove}`, `{x_campfire_over}`, or
  `{x_campfire_hidden}` line there is the song's or a section's by where it stands, so moving it would change what plays.
  So a block owns, beyond its tracks, only `x_campfire_` directive lines other than those three, and `#` lines.

**Decision needed:** what a groove block holds besides its tracks: (a) every other `x_campfire_` directive line (but the
groove, over, and hidden lines) and every `#` line between a closed block's start and end lines, carried with the block
through move, copy, and removal; (b) nothing, and the spec forbids a later version from writing any other line inside a
block (doc only). Recommended: (a), as above; (b) would leave a later version no way to attach anything to a groove but
new attributes on the start line and track attributes.

## Fix

Order: the 77th's simple fix F4 (`9847eea77`, Prettify inserting at `newStyleIndex`) is already in; this plan comes next;
plan 11 (Prettify per song) follows it in the same function. Re-locate the code by the snippets quoted, not by line
numbers.

1. **`BackingStyle`** (`BackingStyle.kt`): add a last constructor field

   ```kotlin
   val otherLines: List<String> = emptyList(),
   ```

   KDoc on the class's `@param` list (or the field): "The lines of its block that are neither its start, track, fill, nor
   end line, as written, in order: a later version's `x_campfire_` directives and `#` lines inside a closed block, which
   every copy writes after its tracks." Make `isFullyRead` false where it holds any:

   ```kotlin
   val isFullyRead: Boolean get() = attributes.isEmpty() && otherLines.isEmpty() && tracks.all { it.isFullyRead }
   ```

   so such a groove is never written as a built-in's id (which would drop the lines) and an import tells it apart.

2. **`BackingNormalization.style`**: pass `otherLines = style.otherLines` into the `BackingStyle(...)` it builds (kept as
   written, not trimmed), so every writer keeps them.

3. **`ChordProBacking.Block`**: take the other lines and make `lines` every line the block owns, in file order:

   ```kotlin
   private class Block(
       val styleLine: ChordProLineScanner.ScannedLine,
       val trackLines: List<ChordProLineScanner.ScannedLine>,
       val otherLines: List<ChordProLineScanner.ScannedLine>,
       val endLine: ChordProLineScanner.ScannedLine?,
       val lastIndex: Int,
   ) {
       /** Every line of the block, in the order written: its start line, its track, fill, and other lines, and its end line. */
       val lines = (listOf(styleLine) + trackLines + otherLines + listOfNotNull(endLine)).sortedBy { it.index }
   ```

   and in `style`, `otherLines = otherLines.flatMap { it.writtenLines }`. `writtenLines` (built from `lines`) then holds
   them in place, so a `requires` groove's copy is the block exactly as written.

4. **`ChordProBacking.blocksIn`**: while a block is open, collect each line read outside a delegated environment
   (`!line.isDelegated`: inside an `abc`, `ly`, `svg`, or `textblock` block a directive written with a colon is that
   tune's text, and moving it would cut the tune) that is a `#` line (`line.isSourceComment`) or a directive whose name
   (as the scanner reads it: lowercased, a selector suffix kept, so `x_campfire_track-guitar` is such a line and a negated
   `x_campfire_groove-piano!` is read as `x_campfire_groove`) starts with `x_campfire_` and is none of `GROOVE`, `OVER`,
   `HIDDEN` (`ChordProVocabulary`) and not a start, end, track, or fill line, into a pending list. A line continued by a
   backslash is one line (the scanner's `read` joins it; its `writtenLines` are kept). On the end line the pending lines
   become the block's `otherLines`; where the block ends open (at the next start line or the text's end) they are
   dropped (`otherLines = emptyList()`), so a block left open owns no line but its start and track lines. Any other line
   (lyrics, a standard directive, `{meta: …}`, a groove, over, or hidden line, a line of a delegated environment)
   belongs to no block, as now. A `#` line directly above a start line stays the song's: the spec makes a block the
   lines between its start and end lines only, and such a comment may as well describe what follows.

5. **`ChordProBacking.withStyle`**, the read-only replacement branch, removes every line but the start line, so the old
   block's other lines go with it:

   ```kotlin
   if (normalized.writtenLines != null) {
       edit.replace(block.styleLine, linesOf(normalized))
       (block.trackLines + listOfNotNull(block.endLine)).forEach { edit.replace(it, newLine = null) }
   ```

   becomes `block.lines.filter { it !== block.styleLine }.forEach { edit.replace(it, newLine = null) }`. Use the same
   whole-block rewrite where the style written carries other lines than the block holds
   (`normalized.otherLines != block.style.otherLines`, the readable branch included): a style read from another text (a
   library groove picked into a song holding a block of its name, `withStyleReplaced`; a song's groove saved over a
   library file of its name, `withStyle` over the file's text) would otherwise keep the old block's lines and drop its
   own, and a block left open would read back none of them, so every later write would add them again. Only where the
   other lines are equal does the in-place rewrite (`writeTracks`) run, touching track lines only, so a block's other
   lines stay where they stand and an unchanged style still leaves the text byte for byte. State both in `withStyle`'s
   KDoc.

6. **`ChordProBacking.linesOf`** for a readable style writes the other lines after the tracks, before the end line:

   ```kotlin
   return listOf(BackingStyleLines.write(normalized)) + normalized.tracks.map { BackingTrackLines.write(it, column) } +
       normalized.otherLines + BackingStyleLines.END_LINE
   ```

7. **`ChordProBacking.grooveLineIndicesIn`** (the Backing screen's Text view splits a draft into its groove and chart areas
   by it, `BackingDraftAreas`): add the indices of every block's `otherLines` (every written line of each), so a later
   version's line inside a block stays in the groove area and is joined back with its block. KDoc: "…each start, end,
   track, and fill line, and the other lines a closed block holds…".

8. **KDoc**: `withGroovesAtTop`, `withoutStyle`, `withNamesMoved`'s and `linesBesideStyles`' KDoc say "start, track, and
   end lines"; make them "every line of the block (its start, track, fill, other, and end lines)". `linesBesideStyles`
   now leaves the other lines out, the model carrying them instead, so an import still tells two such grooves apart
   (`domain/.../importing/GroovePlanner.kt` calls it; nothing there changes).

9. **Spec** (`documentation/BACKING_FORMAT.md`), section `{x_campfire_start_of_groove: <attributes>}` …: replace

   > A groove block: every `{x_campfire_track}` and `{x_campfire_fill}` line between its start line and its end line,
   > wherever it stands, is one of its tracks or fills. A track or fill line outside every block belongs to none and plays
   > nothing. A block left open ends at the next start line or the end of the file; an end line with no block open means
   > nothing. Writers always write the end line.

   with

   > A groove block: every `{x_campfire_track}` and `{x_campfire_fill}` line between its start line and its end line,
   > wherever it stands, is one of its tracks or fills. Every other directive line between them whose name starts with
   > `x_campfire_` (in any case, a selector suffix included: `{x_campfire_accent-guitar: …}`), but a
   > `{x_campfire_groove}`, `{x_campfire_over}`, or `{x_campfire_hidden}` line, which are read by where they stand, and
   > every `#` line belong to the block too, unless they stand inside an environment handed to another program
   > (`{start_of_abc}`, `{start_of_ly}`, `{start_of_svg}`, `{start_of_textblock}`), whose text they are. They are a
   > later version's, kept as written (a line continued by a backslash whole) and carried with the block wherever it is
   > moved, copied, or removed. A copy writes them after its tracks, so a later version never relies on their place
   > among the tracks. Any other line between them (lyrics, a standard directive, `{meta: …}`) is the song's and stays
   > where it is, and so is a line above the start line. A track or fill line outside every block belongs to none and
   > plays nothing. A block left open ends at the next start line or the end of the file, and holds its track and fill
   > lines alone; an end line with no block open means nothing. Writers always write the end line.

   In "Files", replace

   > - A groove of the library (`library/grooves/*.groove`) holds exactly one groove block: its start line, its track and
   >   fill lines, and its end line.

   with

   > - A groove of the library (`library/grooves/*.groove`) holds exactly one groove block: its start line, its track and
   >   fill lines, any other line a later version writes inside it, and its end line.

   In "Rules for writers", first bullet, after "An unknown attribute, step token, instrument, track attribute, or
   directive is kept as written, through every edit, copy, meter change, and rename." add: "A directive inside a groove
   block travels with the block."

10. **`backing/CLAUDE.md`**: in the bullet "A style is a block: …", after "…belong to none and are left alone
    (`ChordProProblems` marks the latter)." add: "Inside a closed block, an `x_campfire_` line that is none of the
    groove, over, and hidden lines, and a `#` line, is the block's too (`BackingStyle.otherLines`): moved, removed, and
    copied with it, written after the tracks by a copy; a block left open owns none." In "Later versions", the bullet "The
    model carries all of it…" add "a line a later version writes inside a block among it (`otherLines`)".

11. **Frozen fixture** (`BackingFormatV1.LATER`): nothing has been released, so changing a fixture now is allowed; this
    plan changes `LATER` explicitly, adding one line inside its block, directly before its end line:

    ```
    {x_campfire_track: bass:  R . . . 5 . . . ; octave="-1" volume="0.8"}
    {x_campfire_accent: kick 1 3}
    {x_campfire_end_of_groove}
    {x_campfire_future: label="Later"}
    ```

    (every other line of `LATER` unchanged; the `{x_campfire_future}` line outside the block stays, as the case of a line
    beside a groove). Its KDoc's list gains "an unknown directive inside the groove's block".

## Tests

In `GrooveBlockTest.kt` (new tests; `block` below is the Problem's input without ` requires="accents"`, `requires` with it):

- `withGroovesAtTop(block).lines().subList(1, 5)` is `{x_campfire_start_of_groove: label="A"}`,
  `{x_campfire_track: kick: x . x .}`, `{x_campfire_accent: kick 1 3}`, `{x_campfire_end_of_groove}`, and the text holds
  `x_campfire_accent` once. The same with `ChordProPrettifier.prettify(block)`, and with `requires`.
- `withoutStyle(block, "A")` holds no `x_campfire_accent`; neither does `withStyleReplaced(block, "A", other)` for another
  style.
- `stylesIn(requires).single().writtenLines` is the four block lines, the accent line third; `linesOf` of it is the same.
- `stylesIn(block).single().otherLines` is `listOf("{x_campfire_accent: kick 1 3}")`, `isFullyRead` is false, and
  `linesOf` of it is the start line, the track line, the accent line, the end line; `withStyle(block, thatStyle)` is
  `block` byte for byte.
- A `# a note` line in place of the accent line moves with the block in `withGroovesAtTop`.
- Lyrics inside a closed block stay: `withoutStyle("{x_campfire_start_of_groove: label=\"A\"}\n{x_campfire_track: kick: x . x .}\n[G]Words\n{x_campfire_end_of_groove}", "A")`
  is `"[G]Words"`.
- A groove line inside a closed block is not the block's: `withoutStyle` of a block holding `{x_campfire_groove: B}`
  keeps that line.
- A block left open owns nothing else: `withoutStyle("{x_campfire_start_of_groove: label=\"A\"}\n{x_campfire_track: kick: x}\n{x_campfire_accent: kick 1}", "A")`
  is `"{x_campfire_accent: kick 1}"`.
- `grooveLineIndicesIn(block)` contains the accent line's index.
- A copy over a block of its name brings its own lines: with `plain` = `block` without the accent line,
  `stylesIn(withStyle(plain, stylesIn(block).single())).single().otherLines` is the accent line alone, and
  `withStyle(block, stylesIn(plain).single())` holds no `x_campfire_accent`; a second `withStyle` of the same style
  changes nothing (byte for byte). The same over a block left open (`plain` without its end line): the result reads
  back the accent line, and a second write changes nothing.
- A directive inside an `abc` tune is never a block's:
  `"{x_campfire_start_of_groove: label=\"A\"}\n{start_of_abc}\n{x_campfire_note: x}\n{end_of_abc}\n{x_campfire_track: kick: x}\n{x_campfire_end_of_groove}"`
  reads `otherLines` empty, and `withoutStyle(…, "A")` keeps the three `abc` lines.

In `BackingFormatTest.kt`, `version 1 groove file and later content read as the format says`: add
`assertEquals(listOf("{x_campfire_accent: kick 1 3}"), later.otherLines)` and that
`ChordProBacking.linesBesideStyles(BackingFormatV1.LATER)` holds `{x_campfire_future: label="Later"}` and not the accent
line. The existing tests over `texts` (unchanged write changes no byte; a one-step edit changes one line) must still pass
with the new `LATER`.
