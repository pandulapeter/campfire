<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Tell two tracks of one instrument apart in their heads, and fit a head's name in two lines

**Kind:** product  ·  **Severity:** low  ·  **Platforms:** all
**Files:** `presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/StepGrid.kt`,
`.../screens/backing/StepGridLabels.kt`, `.../screens/backing/StepTrackHead.kt`, `.../screens/backing/BackingScreen.kt`
(the sheet's title), `.../screens/backing/StepGridTest.kt` (commonTest),
`presentation/resources/src/commonMain/composeResources/values*/strings.xml`, `BackingFlowTest.kt`,
`.../screens/backing/CLAUDE.md` ("A head is the instrument alone")

**Decided (default taken, not asked):** the head stays 64 dp and takes two lines.

## Problem

`trackNameOf` is `track.instrument?.let { instrumentNameOf(it) } ?: track.written`, and `StepGridTrack` does not carry
`BackingTrack.name` (`rhythm guitar:` → name "rhythm"), so a hand-written rhythm and lead guitar are two "Guitar"
heads; so are two guitars made with Add track (which writes `name = null`), the common case. The head is
`TRACK_HEAD_WIDTH = 64.dp`, one line with an ellipsis (`StepTrackHead`), so "Open hi-hat", long translations, and
large system text are cut. No built-in names a track. Verified by reading.

## Fix

1. `StepGridTrack` gains `name: String?` from `track.name` in `stepGridOf`.
2. `trackNameOf(track, sameInstrumentBefore: Int)`, the label of a head and of its sheet's title: the instrument's name,
   then the written name where there is one ("Guitar · rhythm"); without one, a second track of the same instrument is
   numbered ("Guitar 2"). `StepGrid` (or the caller) counts the earlier tracks of the same instrument or written token.
   New strings: `backing_track_named` "%1$s · %2$s" and `backing_track_numbered` "%1$s %2$d" (word order may differ
   in a language).
3. `StepTrackHead`: `maxLines = 2` in `labelMedium` (ellipsis on the second), `heightIn(min = CELL_HEIGHT)` instead
   of `height`, so a head at large text makes its row taller rather than cutting it; the width stays.

**Decision: the head's width**
- (recommended) Keep 64 dp and take two lines: the width is the cells' room. At 360 dp the cells already have
  360 − 32 − 64 = 264 dp, under the 288 dp a bar of eight 36 dp steps needs (the screen's `CLAUDE.md` says such a bar
  fits; it overflows by 24 dp today, worth a look on its own).
- Grow the head with the font scale, capped at 96 dp: fewer cut names, every row scrolling sooner.

Update the screen's `CLAUDE.md`: "A head is the instrument alone" becomes the instrument, its written name, or its
number among same-instrument tracks. Plan 25 uses this name in a cell's description; carry this one out first.

## Tests

`StepGridTest`: `a written track name reaches the grid` (a style with `rhythm guitar` and `lead guitar` lines gives
names "rhythm" and "lead"). The numbering is a pure function: extract it as `sameInstrumentIndexOf(tracks, index)`
and test `a second track of an instrument is numbered and the first is not`. `BackingFlowTest`:
`two guitars read apart at large text` — `runAppTest(appearance = TestAppearance(textScale = 2f))`, add a guitar
to the first built-in (which has one), and assert heads "Guitar" and "Guitar 2" (string-built) are both shown and the
head's text is not cut on its first line (its row is at least as tall as its text).
