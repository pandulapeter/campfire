<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Size the selected tool's button by its label, so "Metronome" and every translation fits the Tools group at 360dp

**Challenged:** amended — with 12dp padding an icon-only button cannot go below 48dp, which leaves the selected one only
5dp more than today, so French, Romanian, and Ukrainian "Backing" would still be cut: unselected buttons now narrow to
40dp (8dp padding). The 2.5 weight stays as a floor so wide windows do not change; the row's width comes from a
`BoxWithConstraints`; the label's size is computed once from the target width instead of `ShrinkToFit`, which would
re-fit it on every frame of the morph; a wide-window test is added.

**Kind:** layout bug  ·  **Severity:** low  ·  **Platforms:** all (seen on Android at 360dp and on the iPhone SE at 375pt)
**Files:** `presentation/shell/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/chrome/ToolsButtonGroup.kt`,
`presentation/shell/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/chrome/CLAUDE.md`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/chrome/ToolsButtonGroupFitTest.kt` (new; or added to `ToolsItemTest.kt`),
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/chrome/ToolsItemTest.kt` (only if the new test is added there)

## Problem

When the tools are grouped behind the Tools item (`ToolsButtonGroup`), the selected button shows its name. At 360dp the
name "Metronome" is cut to "Metron…", while "Backing" and "Tuner" fit.

The selected button's share of the row is a fixed weight, sized when there were four tools:

```kotlin
/**
 * How much wider than each of the others the selected button is: enough for "Metronome" beside its icon on a 360dp
 * phone, the widest of the names.
 */
private const val SELECTED_BUTTON_WEIGHT = 2.5f
```

```kotlin
/**
 * Material's 16dp at each side of a small button's content, with four buttons in 328dp, left the selected one's name
 * too little room. ...
 */
private val BUTTON_CONTENT_PADDING = PaddingValues(horizontal = 12.dp)
```

There are now five tools (`CampfireDestination.TopLevel.tools = listOf(Metronome, Tuner, Backing, Chords, Scales)`):

- **Four tools:** 2.5 / 5.5 of about 320dp is about 146dp, which leaves the label about 90dp. "Metronome" fits.
- **Five tools:** 2.5 / 6.5 is about 123dp, which leaves about 67dp after the 24dp of padding, the 24dp icon, and the
  8dp gap. "Metronome" at `labelLarge` needs about 75dp and is cut.

Other languages are worse. The longest selected labels are:

| Language | Label |
| --- | --- |
| French | "Accompagnement" |
| Romanian | "Acompaniament" |
| Ukrainian | "Акомпанемент" |
| Greek | "Κουρδιστήρι" (Tuner), "Μετρονόμος" |
| German | "Stimmgerät", "Begleitung" |
| Dutch | "Toonladders", "Begeleiding" |

All of these are as long as "Metronome" or longer. The weight is a guess for one English word.

The KDoc of `ToolsButtonGroup`, and `chrome/CLAUDE.md`'s "only the selected button is named and wider, or 'Metronome'
is cut at 360dp", still describe the design correctly: one name shown, the others icon-only with tooltips. Only the sizing
is wrong.

## Fix

Keep the design: icon-only unselected buttons, and a named selected button that widens with a morph.

**The room there is.** At 360dp the row is 328dp (16dp each side) less four 2dp gaps (`ConnectedSpaceBetween`), so 320dp
for five buttons. An unselected button needs its icon (24dp) plus its content padding: with today's
`BUTTON_CONTENT_PADDING` (12dp a side) that is 48dp, so the selected one can have at most 320 − 4 × 48 = 128dp, only 5dp
more than today's 123dp, leaving its label 128 − 24 − 24 − 8 = 72dp. "Metronome" (~75dp) then fits only shrunk a little,
and "Accompagnement" (~105dp), "Acompaniament", and "Акомпанемент" (~95 to 100dp) do not fit even at 0.75. Measuring the
label alone therefore does not reach the goal; the unselected buttons must be allowed to narrow too:

1. **Unselected buttons may narrow to 40dp** (`ToggleButtonDefaults.MinHeight`, so a square): give an unselected button
   8dp of side padding (24dp icon + 16dp = 40dp) and keep 12dp on the selected one. An unselected button wider than
   40dp centres its icon as today, so nothing changes where there is room. This raises the selected button's ceiling at
   360dp to 320 − 4 × 40 = 160dp, a label room of about 104dp.
2. **Size the selected button by its label, never below today's share.** Measure the selected label with
   `rememberTextMeasurer` at `labelLarge` (re-measured on language and density, as `SegmentedChoice` does) and wrap the
   row in a `BoxWithConstraints` to know its width (no caller asks for its intrinsic size: `SharedToolsButtonGroup`
   gives it `fillMaxWidth`, capped by `widthIn(max = SETTINGS_TAB_ROW_MAX_WIDTH)`). The selected width is
   `max(today's 2.5 share, padding + icon + IconSpacing + label)`, capped at `row − gaps − others × 40dp`; turned into the
   weight the row already animates: `selectedWeight = selected / ((row − gaps − selected) / others)`. Keeping 2.5 as the
   floor means **wide windows (tablet, desktop, rail) look exactly as today**; only a label that needs more widens its
   button. Keep `animateFloatAsState`, so the morph between tools is unchanged. Rename the constant to say it is the
   floor (`MIN_SELECTED_BUTTON_WEIGHT`) and fix its KDoc ("five tools").
3. **Where even that is too little** (a large text size), scale the label down to 0.75 at most, ellipsis last. Do not
   use `autoSize = ShrinkToFit` here: the label sits in a button whose width animates through the morph, so `ShrinkToFit`
   would re-fit the text on every frame and the label would visibly grow as the button widens (an incidental animation).
   Compute one font size from the **target** width instead (`scale = (labelRoom / measuredLabel).coerceIn(0.75f, 1f)`,
   labelRoom from step 2's capped width) and give the `Text` that size, `softWrap = false`, `maxLines = 1`,
   `TextOverflow.Ellipsis`; the `AnimatedVisibility`'s `expandHorizontally` clips it during the morph as it does today.
4. Revisit `BUTTON_CONTENT_PADDING`'s comment ("four buttons in 328dp"), now two paddings, selected and unselected.
5. Update the `ToolsButtonGroup` KDoc ("since four names side by side…" stays; the weight's reason changes) and the
   `chrome/CLAUDE.md` Tools item bullet: the selected button takes what its name needs (never less than before), the
   others narrowing to 40dp for it, its name shrinking a quarter at most.

Recommended over the alternatives:

- A smaller type step for all labels would make the group unlike every other control.
- Dropping the selected button's icon would lose the tool's identity that the icons carry while the group morphs.
- Measured weights without the 2.5 floor would change the group on every wide window (the selected button shrinking to
  its label, the others growing), which this fix has no reason to touch.

## Tests

A UI test in `tools/screenshots` at `TestWindow.PHONE` (360dp), with every tool switched on so the tools group (more than
five screens on):

- For each language of `AppLanguage` (as `SongCardFitTest` loops over them), select each tool in turn. Assert that its
  label's text has no visual overflow (no ellipsis) and that the selected button lies inside the row. If a label still
  overflows with the 40dp floor and the 0.75 scale, report it rather than lowering the floor further (a shorter
  translation of that one string is then the owner's call).
- Assert that every unselected button is at least 40dp wide and its icon drawn whole (24dp).
- At a wide window (`TestWindow` of a tablet or desktop), the selected button's width equals 2.5 times an unselected one's,
  as today, for "Tuner" in English, so wide windows are pinned unchanged.

Backing is a tool only while the Backing tracks switch is on (`ToolsItemTest.tools()` leaves it out). Turn that switch on
for this test, so that "Backing" and its translations ("Accompagnement") are measured too. Font scale is left at 1: past
it the ellipsis is the designed last resort.
