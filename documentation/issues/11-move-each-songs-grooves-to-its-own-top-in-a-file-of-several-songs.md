<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Move each song's grooves to its own top in a file of several songs, and end a block left open at `{new_song}`

**Kind:** bug · **Severity:** low · **Platforms:** all
**Files:** `libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/backing/ChordProBacking.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/backing/CLAUDE.md`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/edit/ChordProProblems.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/edit/BackingProblems.kt` (KDoc),
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/edit/ChordProCaretTracks.kt`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/backing/GroovePlacementTest.kt`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/edit/ChordProProblemsTest.kt`,
`documentation/BACKING_FORMAT.md`
**Challenged:** amended — the editor's two other block walks (`ChordProProblems`' `BackingProblems` and
`ChordProCaretTracks.blocksOf`) now end a block left open at `{new_song}` too, so a track line there is marked and
edited as the one block reader says; the spec's new "a groove line names a groove of its own song" is replaced by a
writer's rule, since 6.0.0 reads an unsplit `{new_song}` file as one song and finds a groove in any of its songs.

## Problem

Prettify (`ChordProPrettifier.prettify`, through `ChordProBacking.withGroovesAtTop`) counts the songs of a `{new_song}`
file for its own work (`hoistedTimings`), but moves grooves over the whole text: `top` is the first song's header end and
`blocksIn` reads every song.

```kotlin
public fun withGroovesAtTop(text: String): String {
    val top = ChordProHeaderLayout.headerEndIndex(ChordProLines.splitLines(text))
    val blocks = blocksIn(text)
    val moved = blocks.filter { it.styleLine.index >= top && it.styleLine.environment == null }
    if (moved.isEmpty()) return text
    val edit = BackingEdit()
    moved.forEach { block -> block.lines.forEach { edit.replace(it, newLine = null) } }
    edit.insert(newStyleIndex(text, blocks), moved.flatMap { block -> block.writtenLines })
    return edit.applyTo(text)
}
```

Verified at HEAD with a probe; Prettify on

```
{title: A}
[G]x
{new_song}
{title: B}
{x_campfire_start_of_groove: label="B"}
{x_campfire_track: kick: x . x .}
{x_campfire_end_of_groove}
[C]y
```

gives

```
{title: A}
{x_campfire_start_of_groove: label="B"}
{x_campfire_track: kick: x . x .}
{x_campfire_end_of_groove}

[G]x

{new_song}

{title: B}

[C]y
```

Once the file is split (`ChordProSplitter.split`, which an import runs), song B names a groove it no longer holds and
song A holds one it never plays. The same reading also lets a block left open in song A take song B's track lines, which
no split song would.

## Fix

Order: after the 77th's F4 (`9847eea77`, already in) and plan 10 (which changes `Block`); re-locate by the snippet above.

1. In `ChordProBacking.blocksIn`, a `{new_song}` / `{ns}` line read outside a delegated environment (the rule
   `ChordProSplitter.split` uses: `!line.isDelegated && (name == "new_song" || name == "ns")`) ends a block left open, as
   the text's end does: `Block(it, trackLines, …, endLine = null, lastIndex = line.index - 1)` (with plan 10's empty
   `otherLines`), and `styleLine = null`. A track or fill line after it belongs to no block until the next start line.
2. `withGroovesAtTop` works per song: find the song boundaries (index 0, and each `{new_song}` line's index + 1, by the same
   rule), and for each song `[from, to)`:
   - `top = from + ChordProHeaderLayout.headerEndIndex(lines.subList(from, to))`;
   - `moved` = the blocks whose `styleLine.index` is in `top until to` and whose `styleLine.environment == null`;
   - the insertion point is `newStyleIndex`'s rule within that song: `top`, or the start line of a block of that song
     that `top` stands inside (`top > it.styleLine.index && top <= it.lastIndex`).
   All songs' removals and insertions go into one `BackingEdit`, applied once. Extract the per-song insertion point as a
   private function shared with `newStyleIndex` (which keeps writing a new groove into the first song, as now) rather than
   copying it.
3. KDoc of `withGroovesAtTop`: "…moved up to the top of the song it stands in (a `{new_song}` begins another)…". In
   `backing/CLAUDE.md`, the "Grooves are defined at the top" bullet: "Only the editor's prettify … moves the blocks written
   further down up there, each to the top of its own song in a file of several, in their order…", and in the block bullet
   "A block left open ends at the next start line, a `{new_song}`, or the text's end".
4. Spec (`documentation/BACKING_FORMAT.md`): in the block paragraph (as plan 10 leaves it), "A block left open ends at
   the next start line or the end of the file" becomes "A block left open ends at the next start line, the next
   `{new_song}`, or the end of the file". In "Files", the song bullet becomes: "A song (`*.cho`) may hold any number of
   grooves, wherever they stand; its groove lines name the ones it plays. In a file of several songs (`{new_song}`) a
   writer keeps each groove in the song whose lines name it, so that splitting the file keeps every song's grooves with
   it." (Not a reading rule: Campfire reads a `{new_song}` file it has not split as one song, its parser leaving the
   splitting to `ChordProSplitter`, so a groove line there finds a groove in any of its songs; stating otherwise would
   freeze a rule 6.0.0 does not keep.)
5. **The editor's other block walks** end a block left open at the same `{new_song}` line, so that what the editor marks
   and edits is what `blocksIn` reads:
   - `ChordProProblems.of`: in the directive branch (delegated lines are already skipped there), `"new_song", "ns" ->
     backing.end()` beside `GROOVE_END -> backing.end()`, so a track line after it in a block left open is
     `LINE_OUTSIDE_GROOVE`, as it plays nothing. `BackingProblems`' class KDoc: "…else the next start line, a
     `{new_song}`, or the text's end".
   - `ChordProCaretTracks.blocksOf`: a `{new_song}` / `{ns}` line read outside a delegated environment sets the open
     block's `isOpen = false`, so Shortcuts' fill and add-track never take a track of the next song for the block's.

## Tests

In `GroovePlacementTest.kt`:

- `ChordProBacking.withGroovesAtTop` of the Problem's input is
  `"{title: A}\n[G]x\n{new_song}\n{title: B}\n{x_campfire_start_of_groove: label=\"B\"}\n{x_campfire_track: kick: x . x .}\n{x_campfire_end_of_groove}\n[C]y"`
  (already at song B's top: unchanged).
- With a groove written further down in each song,
  `"{title: A}\n[G]x\n{x_campfire_start_of_groove: label=\"A\"}\n{x_campfire_track: kick: x}\n{x_campfire_end_of_groove}\n{new_song}\n{title: B}\n[C]y\n{x_campfire_start_of_groove: label=\"B\"}\n{x_campfire_track: kick: x}\n{x_campfire_end_of_groove}"`
  gives `"{title: A}\n{x_campfire_start_of_groove: label=\"A\"}\n{x_campfire_track: kick: x}\n{x_campfire_end_of_groove}\n[G]x\n{new_song}\n{title: B}\n{x_campfire_start_of_groove: label=\"B\"}\n{x_campfire_track: kick: x}\n{x_campfire_end_of_groove}\n[C]y"`,
  and `ChordProSplitter.split` of it gives two songs each holding its own groove (`stylesIn` of each).
- A block left open in song A takes no track line of song B:
  `ChordProBacking.stylesIn("{x_campfire_start_of_groove: label=\"A\"}\n{x_campfire_track: kick: x}\n{new_song}\n{x_campfire_track: snare: x}")`
  is one style of one track (`kick`).
- A `{new_song}` inside an `abc` block does not split: a groove after it moves to the first song's top.

In `ChordProProblemsTest.kt`: `"{x_campfire_start_of_groove: label=\"A\"}\n{x_campfire_track: kick: x . x .}\n{new_song}\n{x_campfire_track: snare: x . x .}"`
marks the snare line `LINE_OUTSIDE_GROOVE` and the kick line nothing (at HEAD the snare line is unmarked).
