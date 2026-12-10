<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Widen the step grid's track heads with the text size and never break a track's name inside a word

**Kind:** ux (layout)  ·  **Severity:** medium  ·  **Platforms:** all
**Files:**
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/StepGridMetrics.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/StepTrackHead.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/BackingStepGrid.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/CLAUDE.md`,
`presentation/song-view/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/StepGridMetricsTest.kt`
**Challenged:** amended — the docs step also qualifies the workbench `CLAUDE.md`'s and `stepWidthOf`'s "a bar of eight whole beside the head at 360 dp", true only at the default text size once the head widens; the claim that no other plan of the group touches these files is corrected (plan 47 follows on `StepTrackHead.kt` and `BackingStepGrid.kt`).

## Problem

A track's head is a fixed 64 dp (`StepGridMetrics.kt`: `internal val TRACK_HEAD_WIDTH = 64.dp`) holding its name in
`labelMedium`, at most two lines (`StepTrackHead.kt`: `maxLines = 2, overflow = TextOverflow.Ellipsis`), inside 4 dp of
padding each side and a 4 dp gap. At a large text size a one-word name is wider than the head, so the text layout breaks
it inside the word: "Gitar/re" in German at 150 %
(`/private/tmp/claude-501/s/645932374384/scratchpad/ux/b-de150-01-first.png`), "Bas/sz…" and "Gitá/r" in Hungarian at
200 % (`/private/tmp/claude-501/s/645932374384/scratchpad/ux/b-hu200-01-first.png`). The heads are the same in all three
hosts of the step grid.

## Fix

1. **The head's width follows the font scale, bounded**: in `StepGridMetrics.kt`, replace the constant's uses with
   `internal fun trackHeadWidthOf(fontScale: Float): Dp = (TRACK_HEAD_WIDTH * fontScale).coerceIn(TRACK_HEAD_WIDTH, MAX_TRACK_HEAD_WIDTH)`,
   `MAX_TRACK_HEAD_WIDTH = 112.dp` (64 dp at 100 %, 96 dp at 150 %, 112 dp from 175 %). `BackingStepGrid` reads
   `LocalDensity.current.fontScale` once and passes the width to `stepWidthOf(maxWidth - horizontalPadding - headWidth, …)`
   and to every `StepTrackHead` (a `width: Dp` parameter in place of the constant). At 100 % nothing changes
   (`StepGridMetricsTest`'s "a bar of eight whole beside the head at 360 dp" stays true); at larger sizes the cells keep
   their 33 dp minimum and the rows scroll sideways together sooner, which the grid already does.
2. **A name is never broken inside a word**: in `StepTrackHead`, measure the name's longest word
   (`rememberTextMeasurer()`, the same `labelMedium` style, split on whitespace) once per name and style
   (`remember(name, style, maxWidth)`); where that word is wider than the text's room (the head's width less its 4 dp
   gap and 8 dp of padding), draw the name on one line with an ellipsis (`maxLines = 1`), else keep two lines. So
   "Gitarre" at 150 % fits whole in the wider head, and a word that still cannot fit ("Basszusgitár" at 200 %) reads
   "Basszusg…", never "Bas/sz…". The screen reader's text is the full name as before.
3. `ui/workbench/CLAUDE.md`'s "64 dp wide, two lines at most" becomes "64 dp wide at the default text size, wider with
   a larger one (at most 112 dp), two lines at most, broken only between words: a word wider than the head puts the
   name on one line, cut short", and its "a cell is at least 33 dp (a bar of eight whole beside the head at 360 dp)"
   gains "at the default text size" (at 200 %, 360 − 32 − 112 = 216 dp leaves six and a half 33 dp cells, the rest
   of a bar of eight scrolling sideways); `stepWidthOf`'s KDoc ("so a bar of eight fits whole on a 360 dp phone") the
   same.

Checked: Hebrew (the heads are part of the left-to-right sequencer; the name's text keeps the app's direction), the song
editor's Visual pane and song details' groove sheet (same `BackingStepGrid`), a fill's head ("Kick fill", the same
head), and the wide window (64 dp at 100 %). The cells keep `MIN_STEP_WIDTH` whatever the head (`stepWidthOf` coerces
it), so only how many fit beside the head changes. Plan 47 edits `StepTrackHead.kt` (a tint for the strip's track) and
`BackingStepGrid.kt` after this one, on the `width` parameter this one adds.

## Tests

`StepGridMetricsTest`: `trackHeadWidthOf(1f)` is 64 dp, `trackHeadWidthOf(1.5f)` 96 dp, `trackHeadWidthOf(2f)` 112 dp;
at 360 dp and 200 % a 4-step bar still gets cells of at least the minimum. The one-line choice is a measurement in
composition; pull its decision into a pure `fitsWords(longestWordWidth: Float, room: Float): Boolean` only if that keeps
the head readable, else no unit test for it (a UI test cannot read where a line broke).
