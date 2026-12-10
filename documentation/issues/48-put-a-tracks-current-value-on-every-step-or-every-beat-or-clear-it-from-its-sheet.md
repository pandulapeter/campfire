<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Put a track's current value on every step or every beat, or clear the track, from its sheet

**Kind:** ux  ·  **Severity:** low  ·  **Platforms:** all
**Files:**
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/StepGridTrackEdits.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/BackingTrackSheet.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/TrackStepActions.kt` (new),
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/BackingTrackSheetHost.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/BackingEditedGroove.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/CLAUDE.md`,
all 15 `presentation/resources/src/commonMain/composeResources/values*/strings.xml`,
`presentation/song-view/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/StepGridTrackEditsTest.kt`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingValueStripTest.kt`
**Challenged:** amended — "on every beat" is offered only where a beat is a whole number of steps and more than one (`canStampEveryBeat`): in 6/8 at eighths, any meter at quarters, and 6/8 at triplets (nine steps for six beats, which the integer division read as one step a beat) it wrote every step, a second row doing the first one's work; the current value is set on the strip only (plan 47 as amended: a list's pick no longer sets it); the no-undo-step check is settled (`BackingDraft.update` returns null for an unchanged text).

Apply after plan 47 (it reads plan 47's `StepStamps`, `stampOf`, and `stepChoiceNameOf` use), so after 20, 21, 22, 41,
42, and 44 too.

## Problem

After plan 47 a melodic step is one tap, as a drum's already is, so what is left of the cost is repetition: a track
whose every step or every beat holds the same value. Hats on every eighth are 8 taps a bar (16 at sixteenths, 32 over
two bars of sixteenths); a four-on-the-floor kick is 4 a bar; a pumping bass of roots on every eighth 8 a bar. A
starting point poured into a groove (`GrooveStartSheet`) is the usual way to begin, and replacing one of its busy tracks
means a tap on every sounding cell first (the 16 hats of Rock, for example) or Remove and Add track (four taps and two
scrolls for a guitar, and the track's mix and place lost).

Tap counts from New groove on a 360 × 640 dp phone (plan 47 applied; the grooves of plan 47's table):

| Groove | With plan 47 | With this plan |
| --- | --- | --- |
| Rock, two bars set first (hats 16 cells) | 41 | 27 (hats: the head, then "Hit (x) on every step") |
| Rock, bar 1 first then lengthened (hats 8 cells) | 29 | 23 |
| Kick on every beat, two bars | 8 cells | 2 |
| Hats on every sixteenth, two bars | 32 cells | 2 |
| Clearing Rock's hats to write your own | 16 cells, or Remove and Add track | 2 |
| Boom-chuck, the strum | 17, 17 | unchanged (no run of one value) |

The track's sheet (`BackingTrackSheet.kt`) today holds its Volume section (Mute, Solo, Level), the instrument chips, and
the fill's switch, with Remove in its header; nothing about its steps
(`/private/tmp/claude-501/s/645932374384/scratchpad/ux/b-light-14-track-sheet.png`).

## Fix

### 1. The edits, pure (`StepGridTrackEdits.kt`, tested)

```kotlin
/**
 * [style] with the track at [index] holding [stamp] on every step of each of its bars, or only on each beat's first
 * step with rests between ([isEveryBeat]: the beats the grid shades, `grid.steps / grid.beats` steps each), written at
 * [grid]'s resolution, its own number of bars kept (a fill's one), every other track as it was. [stamp] a rest clears
 * it. Unchanged where the grid cannot edit the track.
 */
internal fun BackingStyle.withEveryStep(grid: StepGrid, index: Int, stamp: BackingStep, isEveryBeat: Boolean): BackingStyle {
    val bars = grid.tracks.getOrNull(index)?.bars ?: return this
    val stepsPerBeat = maxOf(1, grid.steps / maxOf(1, grid.beats))
    val written = bars.map { cells -> List(cells.size) { step -> if (!isEveryBeat || step % stepsPerBeat == 0) stamp else BackingStep.Rest } }
    return copy(tracks = tracks.mapIndexed { trackIndex, track -> if (trackIndex == index) track.copy(pattern = BackingPattern.Steps(written)) else track })
}
```

Clear is `withEveryStep(grid, index, BackingStep.Rest, isEveryBeat = false)`. Between the beats the steps rest on a
melodic track too (a struck value, not a held one), so what is written reads as the cells show it.

```kotlin
/**
 * Whether "on every beat" differs from "on every step" on [grid]: a beat (the grid's, the bar's [StepGrid.beats], as its
 * cells are shaded) holds a whole number of steps, more than one. Not at quarters in 4/4, nor at eighths in 6/8 (a step
 * a beat), nor at 6/8's triplets, nine steps for six beats.
 */
internal fun canStampEveryBeat(grid: StepGrid) = grid.beats > 0 && grid.steps % grid.beats == 0 && grid.steps / grid.beats > 1
```

A beat is the meter's counted beat, the one the grid shades and the click counts: in 6/8 an eighth (at sixteenths,
"on every beat" is every other step), never the felt dotted quarter.

### 2. The sheet (`TrackStepActions.kt`, new composable; `BackingTrackSheet.kt`)

`BackingTrackSheet` gains `stamp: BackingStep?` (the track's current value, plan 47's `stamps.stampOf(track)`; null for
a track the grid cannot edit, which gets no section) and `onStepsFilled: (isEveryBeat: Boolean) -> Unit`,
`onStepsCleared: () -> Unit`. After the Volume section's `VolumeSlider` and before `InstrumentChoices`, where `stamp`
is not null, `TrackStepActions(stamp = stamp, isDrum = …, onFilled = …, onCleared = …)`:

- `SettingsSectionTitle(text = stringResource(Res.string.backing_track_steps))` ("Steps").
- Where the stamp sounds (not a rest or a hold, which would only clear or ring nothing):
  `ActionListItem(isEmphasized = false, icon = ic_select_all, title = stringResource(Res.string.backing_track_every_step, stepChoiceNameOf(stamp, isDrum)))`
  ("Root (R) on every step") and, where `canStampEveryBeat(grid)` (the sheet gains `canStampEveryBeat: Boolean`,
  handed by the host from its grid), the same with `ic_tap_tempo` and `backing_track_every_beat` ("Root (R) on every
  beat").
- `ActionListItem(isEmphasized = false, icon = ic_clear, title = stringResource(Res.string.backing_track_clear))`
  ("Clear every step").
- Each action writes, then closes the sheet (`BottomSheetContentScope.close()`, as the header's Remove closes it), so the
  result is seen in the grid at once; Undo takes it back. The section sits at about y = 330–530 dp on a 360 × 640 dp
  phone, visible as the sheet opens; the instrument chips and the fill switch move under it into the sheet's existing
  scroll (no pinned height changes; the sheet has no text field).

The value is the strip's for that track (plan 47), so a user sets it there and the sheet names it (a long press's
pick on a cell sets that step only); the sheet offers no value picker of its own. A track never touched has its
default (a hit, a root, the whole chord), which is what the common runs want (hats on every step, a kick on every
beat). A fill's sheet has the section too (a fill is edited like a track).

### 3. The host (`BackingTrackSheetHost.kt`, `BackingEditedGroove.kt`)

`BackingEditedGroove` passes its `stamps` (plan 47) to `BackingTrackSheetHost(…, stamps = stamps)`, which hands
`stamp = track.takeIf { it.bars != null }?.let(stamps::stampOf)` and, while not `isRemoved`:

```kotlin
onStepsFilled = { isEveryBeat ->
    println(if (isEveryBeat) "Backing track steps filled: every beat" else "Backing track steps filled: every step")
    onStyleChanged { current, currentGrid -> current.withEveryStep(currentGrid, track.index, stamp, isEveryBeat) }
},
onStepsCleared = {
    println("Backing track steps cleared")
    onStyleChanged { current, currentGrid -> current.withEveryStep(currentGrid, track.index, BackingStep.Rest, isEveryBeat = false) }
},
```

One undo step each (`edits.changeStyle` without `merge`). A result equal to the text already (the hats already on
every step at the grid's resolution) writes nothing: `BackingDraft.update` returns before writing where the changed text
equals the current one (`if (changed == current) return null`), so no undo step. A track written coarser than the grid
(Boom-chuck's quarters spread over eighths) is written at the grid's resolution, as a cell edit writes it, so the
same notes can be a changed line and one undo step. The mix is untouched: no track comes or goes.

### 4. Strings and docs

Translated into all 15 `strings.xml`, next to `backing_track_fill_switch`:
- `backing_track_steps`: "Steps"
- `backing_track_every_step`: "%1$s on every step"
- `backing_track_every_beat`: "%1$s on every beat"
- `backing_track_clear`: "Clear every step"

Never "fill": the sheet's fill switch already means a drum fill.

`ui/workbench/CLAUDE.md`, "A head is the track's name … It opens the track's sheet": add the Steps section (the
current value on every step or every beat, Clear, each one undo step closing the sheet), and the breadcrumbs.

## Tests

`StepGridTrackEditsTest`: at eighths in 4/4 a hat track of two bars gets `x` on all 16 steps; every beat gives
`x · x · x · x ·` in each bar; a bass with Root every beat; at triplets every beat is every third step;
`canStampEveryBeat` true at eighths, triplets, and sixteenths in 4/4 and at sixteenths in 6/8, false at quarters in
4/4, at eighths in 6/8 (six steps), and at triplets in 6/8 (nine steps); Clear leaves
rests and keeps the track's two bars; a fill keeps one bar; a locked track (unknown instrument) and an index out of
range are unchanged; the other tracks' patterns are the same instances.

`BackingValueStripTest` (plan 47's): on Boom-chuck pick Eighths on the steps per beat pill, add a kick, open its head,
"Hit (x) on every beat": the sheet closes, kick steps 1, 3, 5, and 7 hit and 2, 4, 6, and 8 rest; Undo rests them all;
open it again, "Hit (x) on every step", then Clear; the stored draft's kick line is all rests. On Boom-chuck at
quarters the kick's sheet has "Hit (x) on every step" and no "on every beat".
