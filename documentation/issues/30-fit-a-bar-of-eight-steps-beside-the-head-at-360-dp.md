<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Fit a bar of eight steps whole beside the track head at 360 dp

**Kind:** bug  ·  **Severity:** low  ·  **Platforms:** all
**Files:** `presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/StepGridMetrics.kt`,
`presentation/feature-backing/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/` (a test
of `stepWidthOf`, beside `StepGridTest`), the screen's `CLAUDE.md`, `documentation/plans/backing-track.md`

**Decided (default taken, not asked):** the smallest step is 33 dp wide; a cell stays 48 dp tall.

## Problem

`StepGridMetrics.kt` promises that a bar of eight steps fits whole on a 360 dp phone ("between [MIN_STEP_WIDTH] (so a
bar of eight fits whole on a…"), and so do the screen's `CLAUDE.md` and the plan ("eight steps fit whole at 36 dp"). It
does not: `BackingStepGrid.kt` calls

```kotlin
val stepWidth = stepWidthOf(maxWidth - horizontalPadding - TRACK_HEAD_WIDTH, steps = grid.steps, bars = grid.bars)
```

and at 360 dp that is 360 − 32 (the row's padding) − 64 (`TRACK_HEAD_WIDTH`) = 264 dp, 33 dp a step, which
`MIN_STEP_WIDTH = 36.dp` raises to 36: the bar needs 288 dp and the commonest pattern (one bar of eighths in 4/4)
scrolls sideways by 24 dp, its last step cut.

## Fix

`MIN_STEP_WIDTH = 33.dp`, so the bar of eight fits exactly; re-check the arithmetic against the file as it is (the
padding and the head's width may have moved) and pick the largest whole dp that fits. Correct the KDoc, the screen's
`CLAUDE.md`, and the plan's "at 36 dp" to the new number. Do not widen the head (plan 27 keeps it at 64 dp).

## Tests

`a bar of eight steps fits beside the head on the smallest phone`: `stepWidthOf` of the width a 360 dp window leaves
(built from the same constants the grid uses, not copied numbers) times eight is no more than that width.
