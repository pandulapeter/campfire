<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Keep the step grid's unchanged rows and the chord lane's sections skipping when one cell is edited

**Kind:** performance  ·  **Severity:** medium  ·  **Platforms:** all
**Files:** `presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/StepGrid.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/BackingStepGrid.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/BackingChordLaneHost.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/CLAUDE.md`

## Problem

A tap on one step cell of the Backing screen (and every other edit of the groove) recomposes every cell of the step grid
and every section and bar of the chord lane below it, although one cell changed. Strong skipping is on (Kotlin 2.x
default), so a parameter of an unstable type is compared by instance and a lambda is remembered by its captures; the
grid and the lane hand every row and section a new instance on each edit:

- `StepGrid` and `StepGridTrack` (`workbench/StepGrid.kt`) are data classes holding `List`s, so the compiler infers them
  unstable: every edit's `stepGridOf(style)` makes new instances, and every `StepGridRow(track = track, grid = grid, …)`
  sees a "changed" `track` and `grid`, even for a track whose cells are all equal.
- The row's callback captures `track`, so it is a new lambda for every row, handed to every cell:
  ```kotlin
  onCellChanged = { bar, step, change -> onCellChanged(track.index, bar, step, change) },
  ```
- The lit step is keyed on the loop, which every edit replaces (a new arrangement), so every row gets a new `State`
  and every cell's `isLit = { litStep.value.let { … } }` is a new lambda:
  ```kotlin
  val litStep = remember(heardStep, grid.bars, loop, groove) {
      derivedStateOf { heardStep.value?.takeIf { loop?.grooveAt(it.loopBar)?.name == groove }?.litIn(grid.bars) }
  }
  ```
- In `BackingChordLaneHost`, the lane's lit bar, pass, and sung line are keyed on `loop`, and `readBeat` /
  `beat` capture `loop` (a `BackingLoop`, unstable: it holds the engine's `Accompaniment`), so every `LaneSection` gets
  new `readLitBar`, `readLitPass`, and `readBeat` lambdas; `onSectionClicked` captures `reading`, new on every edit:
  ```kotlin
  val litBar = remember(lane, loop) { derivedStateOf { beat.value?.accompanimentBar?.takeIf { loop != null }?.let { lane?.litBarOf(it) } } }
  …
  readBeat = { beat.value?.takeIf { loop != null } },
  …
  onSectionClicked = { index ->
      openedSection = index
      session.edit(lane.sections.getOrNull(index)?.groove?.takeUnless { it == reading.style?.name })
  },
  ```
  `val lane = remember(reading) { chordLaneOf(reading) }` is also a new instance on every edit; `ChordLane` is
  `@Immutable` and equal when the chart did not change, but comparing it by `equals` in every section walks the whole
  lane once per section.

**Measured** (throwaway offscreen probe in `tools/screenshots`, desktop JVM on the owner's Mac, warm, a tap on a kick
cell and `waitForIdle`, 14 taps per run, two runs each): a groove of 8 drum tracks × 4 bars × 16 steps (512 cells)
takes 33–38 ms per tap (medians 33.1 and 37.6), one track of one bar 20–21 ms. The 12–17 ms gap bounds what this plan can
save on the desktop, a frame per tap there and several on a slower phone. Opening the screen costs 242 ms against 165 ms.
The 73rd sweep dropped a committed recomposition-count test, so the numbers come from that probe, not a test.

## Fix

Behaviour and looks unchanged.

1. `StepGrid.kt`: annotate `StepGrid` and `StepGridTrack` with `@Immutable` (both are vals of lists that are never
   mutated once `stepGridOf` built them; say so in their KDoc; `StepResolution` holds only primitives and is stable
   already). Now a track whose cells did not change compares equal (`BackingStep` is
   data classes and data objects), its row's lambda is the remembered one, and `remember(track, grid.bars) { track.rowOf(grid.bars) }`
   hands the cells the same lists, so every cell of an unchanged row skips.
2. `BackingStepGrid.kt`: `StepGridRow` takes what it reads of the grid, `bars: Int` (rename the local `bars` to `row`)
   and `beats: Int`, instead of `grid: StepGrid`, which differs as soon as any track did. Key the lit step without the
   loop, reading the loop through an updated state inside the derived state:
   ```kotlin
   val currentLoop by rememberUpdatedState(loop)
   val litStep = remember(heardStep, grid.bars, groove) {
       derivedStateOf { heardStep.value?.takeIf { currentLoop?.grooveAt(it.loopBar)?.name == groove }?.litIn(grid.bars) }
   }
   ```
   `litStep.value` is read only in the cells' `drawBehind` and `ColorProducer`, never in a composition, so the updated
   state is read after the frame's recomposition wrote it (the 59th sweep's lesson: a `rememberUpdatedState` read in the
   composition that writes it recomposes forever; the 72nd's: one read before the frame's recomposition lit a stale
   step). Grep that nothing composes `litStep.value`.
3. `BackingChordLaneHost.kt`:
   - Keep the lane's instance while it is equal, so that comparisons stop at identity:
     ```kotlin
     val lastLane = remember { arrayOfNulls<ChordLane>(1) }
     val lane = remember(reading) { chordLaneOf(reading).let { new -> if (new == lastLane[0]) lastLane[0] else new.also { lastLane[0] = it } } }
     ```
     (a plain remembered holder, never a snapshot state: it is written while composing).
   - `val isLooping = loop != null`; key `litBar`, `litPass`, and `litSung` with `remember(lane, isLooping)` and use
     `isLooping` in them and in `readBeat` / `beat` (`{ beat.value?.takeIf { isLooping } }`). These read only whether a
     loop plays, so the comment above them changes to "The lane and whether a loop plays are keys…"; the lit bar is still
     worked out from the new lane in the same frame.
   - `val currentReading by rememberUpdatedState(reading)`, read inside `onSectionClicked` and `blocksOf` only (callbacks,
     never the composition).
   Nothing else in the lane needs to move: `LaneSection`'s own lambdas (`isBarDimmed`, `isPlayed`) capture only the lane,
   the index, and remembered states, and `dimmedOncePlayed`'s fresh `graphicsLayer {}` only matters where `SectionBars`
   recomposes anyway (a bar that changed).
4. `workbench/CLAUDE.md`, the playhead bullet: add that the grid's rows and the lane's sections skip an edit that leaves
   them equal (`@Immutable` grid classes, the lit step and the lane's lit bar keyed without the loop), so a cell tap
   recomposes its own row.

Do not add the backing or grid classes of `:libs:chordpro` to `gradle/compose-stability.conf`: the steps above make the
grid skip without it, and `ComposeStabilityListTest` would then have to cover the `backing` and `grid` packages whole.

Re-run the throwaway probe after the change (a test in `tools/screenshots/src/test/…/screens/backing/` that opens the
Backing screen on a draft of 8 drum tracks × 4 bars × 16 steps with `runAppTest(preferenceFiles = mapOf(BACKING_DRAFT_FILE to …))`,
taps a kick cell 14 times with `performTouchInput { click() }` and `waitForIdle()`, and prints the times; never committed,
deleted after): the per-tap gap to a one-track groove should mostly close. If it does not, find what still recomposes
(a `SideEffect` counter in a local copy of `StepCell`) before landing.

## Tests

No new test: the 73rd sweep ruled out a recomposition-count UI test, and the behaviour is unchanged. Run the existing
`StepGridTest`, `StepPlayheadTest`, and the Backing screen's UI tests (`./gradlew :tools:screenshots:test --tests
'*.screens.backing.*' --tests '*.screens.songEditor.EditorBacking*' --tests '*.screens.songDetails.SongBacking*'`), which
cover the lit step while playing, edits reaching the player, the lane's lit bar, and the section sheet.
