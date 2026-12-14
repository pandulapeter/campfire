<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Read and write a lyric part's own tempo and time signature anywhere in its lead, and take back the restoring line a set wrote when it is cleared

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** all
**Files:** `libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProBlockTimings.kt`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProSongBlockTimingsTest.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProSectionTimings.kt` and
`GridSectionTiming.kt` (step 6 and KDoc), the grid timings test beside them
(lane C; `grid/ChordProSungSections.kt` belongs to another lane and is not touched)
**Challenged:** amended — the new test's verse A must be closed (else the lines are A's own contents); `GridSectionTiming`'s
KDoc added to step 5; step 6 gives grids (`ChordProSectionTimings`) the same restoring-line drop on a clear, so a grid's
reset and a lyric part's reset leave the same text.

## Problem

The part sheet's tempo and time controls on the editor's Visual pane (`PartTimingControls.kt`) call
`ChordProBlockTimings.withTempo` / `withTime` and read `timingOf(...).hasOwnTempo` / `hasOwnTime`. Two readings of
"the part's own line" disagree in `ChordProBlockTimings.kt`:

```kotlin
/** The `{tempo}` and `{time}` lines standing before [block]'s first line, after anything else of its lead. */
private fun ownLinesOf(lines: List<String>, block: SongBlock): List<Int> {
    var first = block.firstLine
    while (first > block.leadLine && ChordProSectionTimings.kindOf(lines[first - 1]) != null) first--
    return (first until block.firstLine).toList()
}
```

counts only an unbroken run directly before the start line, while `withOwnLine` replaces the first one anywhere in the
lead:

```kotlin
val existing = (block.leadLine until block.firstLine).firstOrNull { ChordProSectionTimings.kindOf(lines[it]) == field }
```

The lead (`SongBlock.leadLine`, extended by `ChordProSongBlocks.withLeadsAndTail`) is everything between the block
before and this one, and moves with the part; `withLeadsAndTail`'s KDoc already says "A `{tempo}` or `{time}` line there
is the block's timing, shown on its head". Proven with a probe test at `review-80`'s HEAD on

```
{tempo: 120}
{time: 3/4}
{key: A}
{textcolour: red}
{start_of_verse: B}
Two
{end_of_verse}
```

(between a verse A and a verse C, song tempo 96): `timingOf` reads `hasOwnTempo=false, hasOwnTime=false`; setting 140
rewrites `{tempo: 120}` to `{tempo: 140}` and writes `{tempo: 120}` before C; clearing (`tempo = null`) then returns the
text unchanged, because `ownLinesOf` finds no line to take away. The sheet shows the song's tempo and its reset does
nothing.

Second, on a part with nothing before it (`twoVerses`-like, song tempo 96, parts A, B, C), setting B to 140 writes
`{tempo: 140}` before B and `{tempo: 96}` before C (correct: C keeps its tempo); clearing B removes `{tempo: 140}` but
leaves `{tempo: 96}` before C, a line the original never had, repeating the value already in force there. The existing
test `a lyric part’s tempo set is a line of its own before it which the part after it does not take` papers over this
with `.replace("{tempo: 90}\n{start_of_chorus}", "{start_of_chorus}")`.

The opening part (part 0 in the tester's report) is not affected: its tempo is the song's, the sheet offers no reset
for it (`SectionTimingControls.kt`: `onReset = if (timing.isOpening) null`), so its "set and cleared" difference is no
bug.

## Fix

Steps 1 to 5 in `ChordProBlockTimings.kt` (a prototype of exactly these passed every `:libs:chordpro:desktopTest`);
step 6 in `ChordProSectionTimings.kt`.

1. `ownLinesOf` reads the whole lead:

   ```kotlin
   /** The `{tempo}` and `{time}` lines of [block]'s lead (what stands between it and the block before), which move with it. */
   private fun ownLinesOf(lines: List<String>, block: SongBlock): List<Int> =
       (block.leadLine until block.firstLine).filter { ChordProSectionTimings.kindOf(lines[it]) != null }
   ```

2. Every lookup of "the own line of `field`" takes the **last** one of the lead (the one in force at the part): in
   `withValue` `ownLinesOf(written, …).lastOrNull { … == field }` (was `firstOrNull`), and `withOwnLine` uses
   `ownLinesOf(lines, block).lastOrNull { … == field }` instead of its own range search, so both read one range.

3. Setting a value where an own line exists rewrites that line in place instead of removing it and inserting a new one
   before the start line (which would move it below `{key}` and `{textcolour}`): in `withValue`'s `when`,

   ```kotlin
   val edited = when {
       value == null || field.isSame(inForceOf(without).getOrNull(block)?.of(field), value) -> without
       existing != null -> withOwnLine(before, ChordProSongBlocks.blocksOf(before)[block], field, value)
       else -> withOwnLine(without, ChordProSongBlocks.blocksOf(without)[block], field, value)
   }
   ```

4. Clearing takes back the restoring line: after `withTimingsKept`, when `value == null` and an own line was removed,
   drop the next block's own line of `field` if the next block plays that value without it (it then only repeats what
   is in force, so no block's tempo or time changes):

   ```kotlin
   if (edited == text) return text
   val kept = withTimingsKept(before, edited, others)
   return if (value == null && existing != null) withRestoringLineDropped(kept, block + 1, field) else kept
   ```

   ```kotlin
   /**
    * [text] without the own line of [field] of the block [block] where it plays that value without it: the line a set
    * wrote so that the block kept its value, which a clear leaves repeating what is in force.
    */
   private fun withRestoringLineDropped(text: String, block: Int, field: Field): String {
       val target = ChordProSongBlocks.blocksOf(text).getOrNull(block) ?: return text
       val lines = ChordProLines.splitLines(text)
       val own = ownLinesOf(lines, target).lastOrNull { ChordProSectionTimings.kindOf(lines[it]) == field } ?: return text
       val value = ChordProSectionTimings.valueOf(lines[own]) ?: return text
       val without = ChordProLines.joinLines(lines.filterIndexed { index, _ -> index != own }, text)
       return if (field.isSame(inForceOf(without).getOrNull(block)?.of(field), value)) without else text
   }
   ```

   Only the next block, only on a clear, and only a line that changes nothing: a redundant line the player wrote there
   by hand goes too, which matches `grid/CLAUDE.md`'s "A value the section would play anyway takes its line away".

5. Update the object's KDoc ("a block's own are the `{tempo}` and `{time}` lines standing directly before it") to "the
   `{tempo}` and `{time}` lines of its lead", and `GridSectionTiming`'s `@param hasOwnTempo` ("directly before its
   start line") to say a grid's are the lines directly before its start line and a lyric part's those of its lead. No
   `CLAUDE.md` change: `grid/CLAUDE.md` already says a block's lead, its `{tempo}` and `{time}` included, moves with it.

6. `ChordProSectionTimings` (a chart's grids: the Backing screen's and the chord lane's tempo reset, `ChordLane.kt`)
   has the same restoring-line leftover: setting grid B writes the song's value before grid C, and clearing B leaves it.
   Its own-line reading is already consistent (directly before the start line in both `ownLinesOf` and `withOwnLine`),
   so only step 4 applies: in its `withValue`, after `withTimingsKept`, when `value == null && existing != null`, drop
   the next grid's own line of `field` where that grid plays its value without it, as `withRestoringLineDropped` does
   (by `GridEnvironmentSpan.spansOf(text).getOrNull(environment + 1)`, its `ownLinesOf`, and `inForceOf(without)`). No
   other lane touches this file.

## Tests

In `ChordProSongBlockTimingsTest.kt`:

- Drop the `.replace("{tempo: 90}\n{start_of_chorus}", "{start_of_chorus}")` from `a lyric part’s tempo set is a line
  of its own before it which the part after it does not take`, so a set then clear is exactly `twoVerses`.
- New: `a lyric part’s tempo and time anywhere in its lead are its own and are cleared`: the song above (verse A closed
  by its `{end_of_verse}` and a blank line, then
  `{tempo: 120}`, `{time: 3/4}`, `{key: A}`, `{textcolour: red}`, verse B, `{textcolour}`, verse C; header tempo 96,
  time 4/4). Assert `timingOf(song, 1)` has `hasOwnTempo` and `hasOwnTime` true; `withTempo(song, 1, "140", "96")` is
  the song with `{tempo: 120}` replaced by `{tempo: 140}` in place and `{tempo: 120}` written before C; clearing that is
  the song without B's tempo line and with `{tempo: 120}` before C (C keeps 120), and `timingOf(…, 1)` then reads tempo
  96, `hasOwnTempo` false.

In the grid timings test (`ChordProSectionTimings`): a chart of three grids, the middle one's tempo set and cleared
through `withTempo`, gives the chart back exactly.
