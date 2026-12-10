<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Keep the workbench's footer pills, tempo stepper, and From a song… beside their content on a wide window

**Kind:** ux (layout)  ·  **Severity:** low  ·  **Platforms:** desktop, web, tablets
**Files:**
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/StepGridFooter.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/BackingTempoPart.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/BackingPart.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/CLAUDE.md`,
`presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/CLAUDE.md`

## Problem

On a 1280 × 800 window the Backing screen's step grid of Boom-chuck is about 250 dp wide at the left, while the controls
that belong to it stand at the window's far edge (`/private/tmp/claude-501/s/645932374384/scratchpad/ux/b-wide-01-first.png`):
"Quarters" and "1 bar" at x ≈ 1125–1265 (the footer's end-aligned group, `StepGridFooter`'s
`Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End))`), the tempo
stepper at x ≈ 1130 while its slider ends at 612 (`BackingTempoPart`: the marking and stepper's
`LabeledControlRow(modifier = horizontalPadding.fillMaxWidth(), …)` across the window, the slider
`.widthIn(max = TEMPO_SLIDER_MAX_WIDTH)`, 480 dp), and From a song… at x ≈ 1180 over a chart of four bars
(`BackingPart`'s heading `Row` with the title at `weight(1f)` and the action at its end). The eye travels 900 dp from the
grid to its pills. The editor's Visual pane draws the same parts (`/private/tmp/claude-501/s/645932374384/scratchpad/ux/e-wide-03-visual.png`,
its heads and offer already capped at `PART_HEAD_MAX_WIDTH`, 560 dp, since the 76th sweep).

These are content, not chrome: the owner's ruling (`chrome-stays-at-window-edges`) keeps the bar's toggle and the
floating pill and play button at the window's corners, untouched here, and allows content to be capped at the start edge.

## Fix

Cap the rows of controls at the start edge, as the slider and the Visual pane's heads already are; the step grid's rows
and the chord lane keep the whole width (an eight-bar pattern needs it).

1. `StepGridFooter`: `modifier.fillMaxWidth()` becomes `modifier.widthIn(max = PART_HEAD_MAX_WIDTH).fillMaxWidth()`
   (`ui/chart/PartHeadWidth.kt`, 560 dp, plus the margins already applied), so Add track and the pills end within 560 dp
   of the grid's start.
2. `BackingTempoPart`: the `LabeledControlRow`'s modifier takes `.widthIn(max = TEMPO_SLIDER_MAX_WIDTH)` before
   `.fillMaxWidth()`, in the slider's order (`horizontalPadding.widthIn(...).fillMaxWidth()`), so the stepper ends where
   the slider ends.
3. `BackingPart`: the heading `Row` (title and action) gets `Modifier.widthIn(max = PART_HEAD_MAX_WIDTH + the start and end
   padding)` (`fillMaxWidth` inside it), so From a song… ends at the same edge as the footer. A heading with no action is
   unchanged in look.
4. Docs: `ui/workbench/CLAUDE.md` (the footer and tempo rows capped at the start edge on a wide window, the grid and the
   lane not), `ui/screens/backing/CLAUDE.md`'s From a song… sentence ("at the end of the Chart heading", capped).

Checked: at 360 dp nothing changes (every cap is wider than the row); the three hosts (song details' groove sheet is
sheet-wide already; the editor's Visual pane matches its 560 dp heads); 200 % font (the caps are in dp, so a row that
needs more wraps, per plan 41); Hebrew (caps at the start edge, which is the right). Order: after plan 41, which turns
the footer's `Row` into a `FlowRow` (apply the cap to that `FlowRow`).

## Tests

None: a cap at a wide window shows only in a picture, and the UI tests find these controls by their text and actions,
which do not change. Look at the Backing screen at 1280 × 800 offscreen once while implementing.
