<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Leave a locked track's row out of the step grid's shared sideways scroll

**Kind:** bug  ·  **Severity:** low  ·  **Platforms:** all
**Files:** `presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingStepGrid.kt`,
`.../screens/backing/StepTrackCells.kt`, `tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingFlowTest.kt`

## Problem

Every row shares one `ScrollState`, the locked one included:

```kotlin
StepTrackCells(
    modifier = Modifier.bounceHorizontalScroll(horizontalScrollState),
    ...
)
```

and `StepTrackCells` puts that modifier on its short "not editable here" `Text` where `bars == null`. Compose's scroll
node writes `state.maxValue = side` in its measure, and the setter clamps the value
(`if (value > newMax) value = newMax`; read in foundation 1.13.0's `Scroll.kt`). The editable rows are all one width,
but the locked text measures to a `maxValue` of 0: as the last row measured (a locked track last) it leaves the grid
unable to scroll sideways until another row is measured again, and anywhere in the column it snaps the rows back to
step 1 whenever they are all measured (a pattern length picked, a window resized). No built-in has a locked row last
(Strum's strummed guitar is first), but a hand-written style or an instrument Campfire does not play does.

## Fix

In `BackingStepGrid`, pass the scroll modifier only where the track has cells:
`modifier = if (track.bars != null) Modifier.bounceHorizontalScroll(horizontalScrollState) else Modifier`
(or move the choice into `StepTrackCells`, applying `modifier` only to the cells' `Row`). The locked text no longer
scrolls with the rows; it fits the row anyway. Carry it out before plan 26, which wraps the same call.

## Tests

`BackingFlowTest`: `a locked track as the last row leaves the rows scrolling sideways` — start with
`extraPreferences = mapOf("backingDraft" to JsonPrimitive(draft))`, a draft whose style is a two-bar kick row of
eight steps a bar then `{x_campfire_track: guitar: strum}` last (build it with `BackingDraftText.withStyle`, as
`longChordsDraft` does), open the screen at 360 dp, swipe left on the kick's step 1, and assert its bounds moved left.
