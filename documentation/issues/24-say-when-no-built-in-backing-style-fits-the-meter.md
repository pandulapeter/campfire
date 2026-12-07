<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Say in the style menu when no built-in style is written in the draft's meter

**Kind:** product  ·  **Severity:** low  ·  **Platforms:** all
**Files:** `presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingSettingsRow.kt`,
`presentation/resources/src/commonMain/composeResources/values*/strings.xml`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingFlowTest.kt`,
`.../screens/backing/CLAUDE.md` ("The style picker")

**Decided (default taken, not asked):** a line in the menu, no refitted built-ins.

## Problem

`StylePicker` lists only the built-ins of the grid's meter:

```kotlin
builtIns.filter { it.fits(timeSignature) }.forEach { builtIn -> RadioListItem(...) }
```

and `fits` is `beats == timeSignature.beats && unit == timeSignature.unit`. The shipped styles are 4/4 (seven), 3/4
(Waltz), and 6/8 (6/8 ballad), so in 2/4, 5/4, 7/8, 12/8, and every other meter the style pill opens a dropdown with
its title and nothing under it. Verified against `files/backing/*.cho`.

## Fix

**Decision:**
- (recommended) Under the title, where none fits, one line in `bodyMedium`, `onSurfaceVariant`, at the menu's width
  and keyline: a new string `backing_style_none_for_meter`, "No built-in style is written in %1$s.", with the time
  signature as `timeSignature.toString()`. Nothing else changes: the draft keeps the style refitted to its meter.
- Offer every built-in in any meter, refitted on pick (`BackingStyle.refitted`): useful in 2/4 and 12/8, but a 4/4
  style padded with rests in 5/4 or 7/8 sounds wrong, and the picker's rule ("of the grid's meter") changes.

Wait for `readBuiltInStyles()` before showing the line: `produceState` starts at `emptyList()`, so tell "not read yet"
apart (start at `null`) or the line flashes for a moment in 4/4. Translate the string into every language in the same
change. Update the screen's `CLAUDE.md` "The style picker" bullet: where no built-in fits, the menu says so.

Carry it out after plan 22 if both are taken (both edit `StylePicker`).

## Tests

`BackingFlowTest`: `the style menu says no built-in fits in two four` — open the time signature pill, pick the 2/4
chip, close the sheet, open the style pill, and assert the text `string(Res.string.backing_style_none_for_meter,
"2/4")` is shown and no radio item is; then back in 4/4 the line is gone and the built-ins are listed.
