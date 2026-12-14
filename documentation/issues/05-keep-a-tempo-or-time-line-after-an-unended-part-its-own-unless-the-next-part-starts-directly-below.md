<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Keep a `{tempo}` or `{time}` line after the last line of an unended part in that part, unless the next part starts directly below it

**Kind:** bug  ·  **Severity:** low  ·  **Platforms:** all
**Files:** `libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProSongBlocks.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/SongBlock.kt` (KDoc only),
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProBlockChangesTest.kt`
(lane C; `grid/ChordProSungSections.kt` belongs to another lane and is not touched)
**Challenged:** sound

## Problem

The Visual pane's Shortcuts add a tempo or time change after a lyric line with `ChordProBlockChanges.withChangeAdded`,
then open the change's sheet on the `SongBlockContent.Change` found at the written line. After the **last** line of a
part with no end line, the change is written but never found, so it gets no chip and its sheet cannot open. Proven at
`review-80`'s HEAD:

- `{start_of_bridge-piano}` / `[F]Never [C]ended` at the end of the file, tempo added after its line: the text ends
  `[F]Never [C]ended`, `{tempo: 96}`; `blocksOf` gives the bridge `lastLine` = the lyric line, and no block holds a
  `Change` at the tempo line.
- A paragraph `Para one` / `Para two` followed by a blank line and a verse: `{tempo: 96}` is written after `Para two`;
  again no `Change` (it becomes the verse's lead, yet not its own timing either, since a blank line stands between).
- A `{transpose: +1}` added at either place is found (`Change(KEY_CHANGE, …)`).

The difference is `ChordProSongBlocks.lastLineOf`:

```kotlin
/**
 * The last line of a section reading from [firstLine] to [endLine]: a `{tempo}` or `{time}` line ending a section left
 * with no end line stands directly before the next one, so it is that one's ([SongBlock.leadLine]), never this one's.
 */
private fun lastLineOf(lines: List<String>, firstLine: Int, endLine: Int): Int {
    var last = maxOf(endLine, firstLine)
    while (last > firstLine && (ChordProSectionTimings.kindOf(lines[last]) != null || lines[last].isBlank())) last--
    return last
}
```

It trims every trailing `{tempo}` / `{time}` line of an unended section, though its own KDoc's reason holds only where
the next section starts directly below (`leadLineOf` takes only the timing lines directly before a block's first line).
Where a blank line or the file's end follows, the line is nobody's own timing, and `withLeadsAndTail`'s
`contentsBetween` leaves timing lines out of every block's contents, so it is shown nowhere. `{transpose}` is not
trimmed, so it stays the part's content.

The right reading: a timing line directly before a part is that part's (its head shows it, and `ChordProSongBlockTimingsTest`'s
`paragraphBeforeTempo` tests pin it); one followed by a blank line or the file's end is the part above's, a change
within it.

## Fix

In `ChordProSongBlocks.lastLineOf`, trim trailing blank lines always, and trailing timing lines only where the next
section starts directly after `endLine`:

```kotlin
var last = maxOf(endLine, firstLine)
while (last > firstLine && lines[last].isBlank()) last--
// A timing line the next section starts directly under is that one's own; one before a gap or the file's end is a change in this one.
val isNextDirectlyAfter = last == endLine && lines.getOrNull(endLine + 1)?.isNotBlank() == true
if (isNextDirectlyAfter) while (last > firstLine && ChordProSectionTimings.kindOf(lines[last]) != null) last--
return last
```

Update `lastLineOf`'s KDoc to say so, and `SongBlock`'s `@param lastLine` ("else the last line of it that is neither
blank nor a `{tempo}` or `{time}` line standing directly before the next block, which is that one's"). A prototype of
exactly this passed every `:libs:chordpro:desktopTest` (the existing `a paragraph ends before the tempo line of the
block after it` and the move, copy, and rename tests around it keep the directly-before case) and made both probe
cases find the `Change`.

Effect on existing files: a `{tempo}` between an unended part and a blank line now moves with the part above instead
of the part below; `withTimingsKept` keeps every part in the tempo it played in either way, so nothing heard changes.
An unended part directly followed by the next part's start line still gives a change added after its last line to that
next part, where it shows as the next part's own tempo on its head (the format cannot tell the two apart there); no
change for that case.

## Tests

In `ChordProBlockChangesTest.kt`, new: `a tempo added after the last line of a part with no end line is its change`:
for `text("{title: Song}", "", "{start_of_verse}", "One", "{end_of_verse}", "", "{start_of_bridge}", "[F]Never")` and
for `text("{title: Song}", "", "Para one", "Para two", "", "{start_of_verse}", "Three", "{end_of_verse}")`, add
`Setting.TEMPO` after the part's last line and assert the edited text's blocks hold
`Change(Setting.TEMPO, "<songValue>", line, line)` at `edit.lines.single()`, and that `ChordProBlockTimings.timingsOf`
gives the next part (in the second song) `hasOwnTempo = false`.
