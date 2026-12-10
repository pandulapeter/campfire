<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Light a fill's row only in the bar that plays it, and not the track it replaces there

**Kind:** bug  ·  **Severity:** low  ·  **Platforms:** all
**Files:** `presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingLoop.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingArranger.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingFeel.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/CLAUDE.md`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingLoopTest.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/StepPlayhead.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/RememberHeardStep.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/StepGrid.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/BackingStepGrid.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/StepTrackCells.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/TextHeardRanges.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/TextPlayhead.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/CLAUDE.md`,
`presentation/song-view/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/StepPlayheadTest.kt`,
`presentation/song-view/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/StepGridTest.kt`,
`presentation/song-view/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/TextHeardRangesTest.kt`

Apply after plan 20 (same lane: both change `BackingStepGrid.kt`, and this one `StepGrid.kt` and `StepTrackCells.kt`).

## Problem

A fill plays in a section's last bar, in place of the track it fills, its own first bar whatever bar of the pattern the
section is in (`BackingArranger.kt`):

```kotlin
if (grooveOfBar[loopBar] != groove || !isHeardIn(track, styles[groove].tracks, fillBars[loopBar])) return@map emptyList()
…
val patternBar = if (track.isFill) 0 else barsIntoSection[loopBar]
```

with `isHeardIn` (`BackingFeel.kt`): a fill only in a fill bar, a track that has a fill not in one. The step grid lights
every row by the same rule, the pattern bar into the section (`BackingStepGrid.kt` hands every row one `litStep`;
`HeardStep.litIn` is `LitStep(bar = barIntoSection.mod(bars), step)`), and a fill's row is one bar (`StepGridTrack.rowOf`:
`List(if (isFill) 1 else gridBars) …`), so in `StepTrackCells`

```kotlin
isLit = { litStep.value.let { it != null && it.bar == bar && it.step == index } },
```

lights the fill row whenever the pattern is in its first bar (the section's first bar, not its last), never in the bar
the fill is heard, and lights the replaced track's row in the fill bar, where it is silent. The Text view does the same
(`heardHighlightsOf` lights each track's step in `barIntoSection.mod(bars.size)`, fills included). Anyone writing a
fill sees the playhead in the wrong row and bar; nothing is heard wrongly.

`BackingLoop` knows `barsIntoSection` but not which bars play fills, so the UI cannot tell.

## Fix

One source for "a fill bar": the arranger's `fillBarsOf(sectionOfBar)`.

1. `BackingArranger.kt`: extract `internal fun sectionOfBarOf(sections: List<List<GridPlayedBar>>, loopBars: Int): List<Int>`
   from
   ```kotlin
   val sectionOfBar = sections.indices.asSequence().flatMap { section -> List(sections[section].size) { section } }.take(loopBars).toList()
   ```
   and use it there.
2. `BackingLoop.kt`: add `val fillBars: List<Boolean> = emptyList()` to `BackingLoop` (KDoc: which loop bars play their
   groove's fills, `fillBarsOf`, `Accompaniment.bars` long), set in the builder beside `barsIntoSection` as
   `fillBarsOf(sectionOfBarOf(sections, accompaniment.bars))`, and a `fun isFillBar(loopBar: Int)` reading it round the
   loop (false where empty).
3. `StepPlayhead.kt`: `HeardStep` gains `isFillBar: Boolean = false`, carried into `LitStep` (`litIn` copies it). Add
   one pure rule beside them, so the grid and its test share it:
   ```kotlin
   /** Whether [track]'s cell [step] of its row's bar [bar] is lit: a fill's one bar only in a fill bar, a track a fill replaces not there. */
   internal fun LitStep.lights(track: StepGridTrack, bar: Int, step: Int) = when {
       track.isFill -> isFillBar && bar == 0 && step == this.step
       isFillBar && track.isFilled -> false
       else -> bar == this.bar && step == this.step
   }
   ```
4. `RememberHeardStep.kt`: pass `isFillBar = playing.isFillBar(loopBar)` into `heardStepOf` (new parameter, default
   false), read from `currentLoop` as `barsIntoSection` is.
5. `StepGrid.kt`: `StepGridTrack` gains `isFilled: Boolean = false` (KDoc: a track one of the style's fills plays in
   place of in a fill bar), set in `stepGridOf` as `!track.isFill && style.tracks.any { it.fills(track) }`.
6. `StepTrackCells.kt`: `isLit = { litStep.value?.lights(track, bar, index) == true }`. `BackingStepGrid.kt` keeps one
   `litStep` for all rows. The fill row's step count is the grid's (`spreadBars` at the grid's resolution), so the step
   index matches.
7. Text view: `TextHeardRanges` gains `fills: List<TrackFill>` (or two `List<Boolean>`, `isFill` and `isFilled`, by the
   style's track index, the index `ranges.tracks` uses), filled in `TextHeardRanges.of(text, song, gridSteps, style)`
   from the style `rememberTextPlayhead` already holds (`settled.style`; empty for none). In `heardHighlightsOf`, a fill's
   track lights only where `heardStep.isFillBar`, in its pattern's bar 0; a filled track lights nothing in a fill bar.
8. Docs: `workbench/CLAUDE.md`'s playhead bullet ("The grid lights the pattern's bar the loop plays…") and fill bullet
   say a fill's row lights in the bar that plays it and the track it replaces does not; the music module's backing
   `CLAUDE.md` fills bullet names `BackingLoop.fillBars` as what the UI reads.

`BackingLoop` is a data class whose equality the player compares; the new field is derived from what it already holds,
so two equal loops stay equal.

## Tests

- `BackingLoopTest`: a loop of two sections of four bars and one of one bar has `fillBars` true at the fourth and eighth
  bars only (the one-bar section plays none), as the arranger's own fill test expects.
- `StepPlayheadTest`: `lights` for a fill row (lit only in a fill bar, at its step, in its bar 0), a filled track (dark
  in a fill bar, lit elsewhere), and a plain track (lit in both).
- `StepGridTest`: `stepGridOf` marks the track a fill fills `isFilled`, the fill and other tracks not
  (`style("rhythm guitar: x . u . | x . x .", "fill rhythm guitar: u u m m", "fill kick: x x x x")`: the guitar filled; the
  kick fill fills no track and the guitar's fill is not filled).
- `TextHeardRangesTest`: in a fill bar the fill line's step is lit and its track's is not; outside it the reverse.
