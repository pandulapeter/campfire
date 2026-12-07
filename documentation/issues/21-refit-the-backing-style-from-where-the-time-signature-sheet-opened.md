<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Refit the Backing style from the style as the time signature sheet opened, so browsing meters loses no step

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** all
**Files:** `presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingDraftText.kt`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingDraftTextTest.kt`,
`presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingSettingsRow.kt`,
`.../screens/backing/BackingScreen.kt`, `.../screens/backing/BackingTimeSignatureSheet.kt` (KDoc),
`presentation/music/.../ui/backing/CLAUDE.md` ("The draft"), `.../screens/backing/CLAUDE.md` ("The time signature")

## Problem

The sheet writes every pick and stays open (`BackingTimeSignatureSheet`: "every pick is written at once ... so the sheet
only closes"), and each pick refits the draft's *current* style:

```kotlin
fun withTimeSignature(text: String, timeSignature: TimeSignature): String {
    val timed = ChordProMetadataFields.set(text, mapOf(ChordProMetadataFields.Field.TIME to timeSignature.toString()))
    val style = styleOf(text) ?: return timed
    return ChordProBacking.withStyle(timed, style.refitted(beats = timeSignature.beats, unit = timeSignature.unit))
}
```

`BackingRefit.bar` cuts a shorter bar with `take`, so browsing loses steps for good. Proven with a probe: a 4/4 kick of
two 8-step bars through `withTimeSignature(…, 2/4)` then `withTimeSignature(…, 4/4)` comes back with steps 5–8 of
both bars as rests. The beats stepper makes it worse: 4 → 3 → 4 is two picks.

## Fix

1. `BackingDraftText.withTimeSignature(text, timeSignature, from: BackingStyle? = styleOf(text))`: refits `from`
   instead of the text's own style, and writes `from` unchanged where it already is in that meter
   (`from.beats == timeSignature.beats && from.unit == timeSignature.unit`; the probe showed `refitted` to the same
   meter is the identity for whole bars, but a bar whose steps do not divide its beats would come back spread).
2. `BackingSettingsRow`: when the time signature pill opens the sheet, keep the style it opened on
   (`var sheetStyle by remember { mutableStateOf<BackingStyle?>(null) }`, set to `style` with
   `isTimeSignatureSheetOpen = true`, cleared on dismiss), and pass it with each pick:
   `onTimeSignatureChanged: (TimeSignature, from: BackingStyle?) -> Unit`.
3. `BackingScreen`: `BackingDraftText.withTimeSignature(current, picked, from)` (with plan 20:
   `changeDraft { current -> … }`). Keep the `picked != timeSignature` guard.

This holds with or without plan 22's undo: undo restores what was before the sheet, this keeps the sheet itself
lossless. Carry it out after 20 and before 22 (all three edit `BackingScreen.kt`'s settings row callbacks).

Update the KDoc of `withTimeSignature` and of `BackingTimeSignatureSheet`, `ui/backing/CLAUDE.md`'s line "A time
signature rewrites `{time}` and refits the draft's style to it", and the screen's "The time signature" bullet: picks
in one opening of the sheet refit the style it opened on.

## Tests

`BackingDraftTextTest`: `a time signature picked and picked back refits from the style the sheet opened on` — a 4/4
style of two 8-step bars, `withTimeSignature(text, 2/4, from = style)`, then `withTimeSignature(that, 4/4, from =
style)`: the draft's style equals the original. And `a refit from the opening style writes it unchanged in its own
meter`: a 4/4 style whose bar is three steps, picked 3/4 and then 4/4 from that style, comes back with its three
steps as written, not spread to twelve.
