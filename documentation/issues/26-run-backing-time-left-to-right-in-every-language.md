<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Run the step grid's and the chord lane's time from left to right in a language written from the right

**Kind:** bug  ·  **Severity:** low  ·  **Platforms:** all (Hebrew)
**Files:** `presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingStepGrid.kt`,
`.../screens/backing/StepTrackCells.kt`, `.../screens/backing/BackingChordLane.kt`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingFlowTest.kt`,
`.../screens/backing/CLAUDE.md`
**Challenged:** amended — the left-to-right direction is given inside `StepTrackCells` to the cells' `Row` only, not
around the call: wrapped around the call it also reached the locked row's text, contradicting the plan itself, and the
step dropdown (`OverflowMenu` → `DropdownMenu`, a popup inheriting `LocalLayoutDirection`), whose Hebrew radio items
would have been laid out mirrored. Each cell gets the app's direction back, and the lane's Add bar button likewise.

**Decided (owner, 2026-12-07):** the whole grid is a sequencer in every language: the step grid WITH its track heads,
and the chord lane, are laid out left to right as one block, the heads on the left beside step 1, while the controls
rows, the footer's own controls, menus, sheets, and every label follow the interface. So where this plan keeps the
heads at the start edge, pin them left instead (the `LayoutDirection.Ltr` goes around the rows, head included), each
head's text, each cell's dropdown, the locked row's text, and tooltips given the interface's direction back. The test
asserts in Hebrew that a head is left of step 1 and step 1 left of step 2.

## Problem

`StepTrackCells` lays a track's steps in a `Row` and `BackingChordLane` its bars in a `FlowRow`, both in the app's
layout direction, so in Hebrew step 1 and bar 1 are at the right and time runs leftwards, while the playhead, the
chord names (Latin), and the ChordPro grid they write read left to right. The tuner's meter pins its scale
(`TunerMeter.kt`: `CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr)`). A song's chord
grid follows the song's own direction, but the draft has no lyrics to take one from. Verified by reading.

## Fix

**Decision:**
- (recommended) Time left to right always: the cells and the lane in `LayoutDirection.Ltr`, everything else (the
  heads at the start edge, the footer, the section title, the pills) in the app's direction.
- Keep mirroring, as now, reading time from the right as the rest of a Hebrew screen does.

For the first, in `StepTrackCells` (after plan 28, which already puts the scroll modifier on the cells' `Row` only):
read `val appDirection = LocalLayoutDirection.current`, then
`CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { Row(modifier = modifier) { … } }`, and
inside the `Row` give each `StepCell` the app's direction back
(`CompositionLocalProvider(LocalLayoutDirection provides appDirection) { StepCell(…) }`). A `Row` places its children
by its own direction, so the steps and bar lines still run from the left, while each cell's dropdown (its popup and
radio items) and its anchor follow the app's direction. The scroll node is the `Row`'s: Foundation's
`ScrollableAreaNode` and `ScrollNode` take the direction from the layout node they sit on (`requireLayoutDirection()`,
read in foundation 1.13.0), not from where the modifier was built in `BackingStepGrid`, so the row scrolls from bar 1
and a swipe left moves it forward. The locked row's "not editable here" text stays outside the provider, in the app's
direction. The heads stay pinned at the start edge (the right in Hebrew), beside the end of the visible steps.

In `BackingChordLane`, wrap the `FlowRow` alone (not the section title, and not `BackingChordLaneHost`, whose
`BackingBarSheet` must stay in the app's direction). A `LaneBar` stays left to right inside (its halves, `C~G`, are time
too; its names are centred, so their direction needs no `nameStyle`); the Add bar `CampfireIconButton` gets the app's
direction back for its tooltip, and stays after the last bar.

Update the screen's `CLAUDE.md` ("The step grid", "The chord lane"): time runs from the left in every language, the
heads, menus, and sheets in the app's direction. Carry it out after plan 28 (both change how the scroll modifier
reaches the cells' `Row`).

## Tests

`BackingFlowTest`: `time runs from the left on the Backing screen in Hebrew` — `runAppTest(appearance =
TestAppearance(language = AppLanguage.HEBREW))` (as `LayoutDirectionTest`), open the screen, and assert step 1's
bounds lie left of step 2's in the first row, lane bar 1 left of bar 2, and the first row's head right of its cells.
Scroll the rows sideways (a swipe left on a cell) and assert step 1 moved left, proving the scroll starts at bar 1.
Open a melodic cell's dropdown and assert a choice's radio button lies right of its text (the menu in the app's
direction).
