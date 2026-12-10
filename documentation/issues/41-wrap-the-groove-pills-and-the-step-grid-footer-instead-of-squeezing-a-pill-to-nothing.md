<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Wrap the groove's pill row and the step grid's footer onto a second line instead of squeezing a pill to nothing

**Kind:** ux (layout)  ·  **Severity:** medium  ·  **Platforms:** all
**Files:**
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/BackingSettingsRow.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/GrooveSwing.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/StepGridFooter.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/SongGrooveSheet.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/CLAUDE.md`,
`presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/CLAUDE.md`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingFeelTest.kt`
**Challenged:** amended — the footer's `FlowRow` with `Arrangement.spacedBy(8.dp, Alignment.End)` would have moved Add track to the line's end with the pills (a flow's arrangement places each line whole), and a group of the two pills squeezes its last one wherever the pair is wider than a line (German and Hungarian at 200 %); the footer is now four items with a weighted spacer, each pill wrapping whole; the groove pill's `widthIn` is dropped (unneeded) and plan 39's text kept; the test also checks the footer pills.

## Problem

The Groove part's row (the groove's pill, the time signature pill, and, at eighths and finer, the Swing stepper) and the
step grid's footer (Add track, the steps per beat pill, the pattern length pill) are one-line `Row`s whose pills give up
their width (`Modifier.weight(1f, fill = false)` with an ellipsis) when the row runs out:

- `BackingSettingsRow.kt`: the groove pill `PickerChip(modifier = Modifier.weight(1f, fill = false), text = style?.name ?: title, …)`,
  then the meter pill, then `GrooveSwing(...)`. With Swing shown, English at 100 % already cuts the groove to "Boo…"
  (`/private/tmp/claude-501/s/645932374384/scratchpad/ux/b2-light-10-eighths.png`), and German at 150 % leaves an empty
  24 dp stub (`/private/tmp/claude-501/s/645932374384/scratchpad/ux/b2-de150-10-eighths.png`). That pill is the only way
  into the groove picker.
- `StepGridFooter.kt`: the steps per beat pill in `AnimatedVisibility(modifier = Modifier.weight(1f, fill = false), …)`,
  the pattern length pill after it. German at 150 % loses the steps per beat pill and cuts the length to "1 T…"
  (`/private/tmp/claude-501/s/645932374384/scratchpad/ux/b-de150-01-first.png`); Hungarian at 200 % shows an empty pill
  (`/private/tmp/claude-501/s/645932374384/scratchpad/ux/b-hu200-01-first.png`); Hebrew likewise
  (`/private/tmp/claude-501/s/645932374384/scratchpad/ux/b-he-01-first.png`).

The same parts are drawn on the Backing screen, in the song editor's Visual pane (unfolded), and in song details' groove
sheet (`SongGrooveSheet.kt`, its Starting point pill beside the swing in a `Row` of its own with `Modifier.weight(1f, fill = false)` too), so all three hosts lose the pill.

## Fix

Use the pattern `GrooveFoldRow.kt` already uses for the folded pills: a `FlowRow` whose items travel to their new places
(`Modifier.animatePlacement(MaterialTheme.motionScheme.defaultSpatialSpec())`, the design system's
`components/PlacementAnimation.kt`, as the UI rules ask of a wrapping row), 8 dp apart both ways.

1. **`BackingSettingsRow`**: the `Row` becomes a `FlowRow(horizontalArrangement = spacedBy(8.dp), verticalArrangement = spacedBy(8.dp))`;
   the groove pill loses its `weight` and nothing replaces it: a `FlowRow` measures an unweighted item against the
   line's width, so a pill wider than a line takes a line of its own and ellipsizes there, never shrinking below its
   text while the line has room. Its `text` is what plan 39 made it (`style?.name ?: if (isSongs) …automatic… else title`),
   unchanged here. The `Spacer(width 8.dp)` goes (the arrangement spaces). The meter
   pill and the swing each carry the placement modifier. `GrooveSwing` is a `RowScope` extension today
   (`internal fun RowScope.GrooveSwing`): make it a plain composable (its `AnimatedVisibility` without the scope, so
   `expandHorizontally` still applies) and drop the `padding(start = 8.dp)` on the stepper, the arrangement's gap
   taking its place. Song details' groove sheet's row in `SongGrooveSheet.kt` (`Row(modifier = modifier, …) { PickerChip(modifier = Modifier.weight(1f, fill = false), text = label, …); GrooveSwing(…) }`)
   takes the same shape.
2. **`StepGridFooter`**: the outer `Row` becomes a `FlowRow(horizontalArrangement = spacedBy(8.dp), verticalArrangement = spacedBy(8.dp))`
   of four items: Add track, a `Spacer(Modifier.weight(1f))`, the steps per beat's `AnimatedVisibility` (its `weight`
   dropped), and the pattern length pill; the inner end-aligned `Row` goes. Not one group pushed by
   `Arrangement.spacedBy(8.dp, Alignment.End)`: a `FlowRow`'s arrangement places every line as a whole, so on a line
   holding Add track and the pills it would move Add track to the end with them. Not one group with `weight(1f)`
   either: a `FlowRow` wraps a weighted item by its minimum intrinsic width (`FlowLayout.kt`'s `measureAndCache`,
   Foundation 1.13), a pill's text its longest word, so the group would stay beside Add track and squeeze "1 bar" to
   "1 b…"; and a group too wide for a line of its own (German at 200 %: about 225 dp for "Sechzehntel" and 150 dp for
   "1 Takt", over 328 dp) would squeeze its last pill as today. As four items: on one line the weighted spacer (its
   minimum width 0) takes what is left, so the pills keep to the end as today; where they do not fit, the steps per
   beat and then the length move to the next line from its start, each whole, the spacer staying on Add track's line.
   The spacer adds one 8 dp gap to what the first line needs before the pills wrap. The steps per beat's
   `expandHorizontally(expandFrom = Alignment.End)` and `ShownResolutions` stay; hidden (a meter of one resolution) it
   emits nothing, so no gap is left for it.
3. **Kept**: the 72nd sweep's ruling that the tempo stepper gives up its plus and minus where its row is too narrow
   (`BackingTempoPart`, untouched); Swing's folding away where the grid cannot swing (`canSwing`); the time signature
   pill's and the length pill's text never cut.
4. Docs: `ui/workbench/CLAUDE.md` (the swing "beside the time signature pill", the footer's pills: "wrapping to a
   line of their own where the row is narrow, never cut to nothing"), `ui/screens/backing/CLAUDE.md`'s "The style and
   time signature pills (`BackingSettingsRow`, the style's giving up its width first)" becomes "wrapping, the swing
   going to a line of its own first".

Checked: 360 × 640 dp at 100 % English: the row with Swing now reads "Boom-chuck · 4/4" on one line and the swing
stepper on the next (one 48 dp line more, scrolling content, nothing pinned); without Swing nothing moves. 150 %
German, 200 % Hungarian, Hebrew (`FlowRow` mirrors with the app; the step grid's rows stay left to right, the footer
being chrome, `workbench/CLAUDE.md`'s "the footer … keep the app's direction"). Wide window: one line, as today. Song
editor: the parts are unfolded only on a press (`GrooveFold`). Order: after plans 36 and 39 (same
`BackingSettingsRow.kt`), before plan 44 (same `StepGridFooter.kt`).

## Tests

`BackingFeelTest` (the swing's UI test): add one at a narrow width with a long groove name (the Backing screen on
`TestWindow.PHONE` with the font scale at 1.5, a groove named "Boom-chuck" at eighths): the groove pill's text node is
fully shown (its `TextLayoutResult` not ellipsized, or its bounds at least the text's measured width) and the swing
stepper is still on screen. A second, in German at 2.0 with the steps per beat at sixteenths ("Sechzehntel"): the steps per beat and pattern length
pills' texts are fully shown the same way, and Add track is left of (in the app's direction, before) both. No pixel
test.
