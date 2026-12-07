<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Tell a screen reader each step's track and choice in words, and whether a track is heard

**Kind:** accessibility  ·  **Severity:** medium  ·  **Platforms:** all
**Files:** `presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/StepGridLabels.kt`,
`.../screens/backing/StepTrackCells.kt`, `.../screens/backing/StepTrackHead.kt`, `.../screens/backing/BackingStepGrid.kt`,
`presentation/resources/src/commonMain/composeResources/values*/strings.xml`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingFlowTest.kt`,
`.../screens/backing/CLAUDE.md` ("The step grid", "The tracks")
**Challenged:** amended — `stepWordOf` names plan 17's `BackingStep.Unknown` (whichever of the two lands second
handles it), and `backing_step` goes from every `strings.xml` with `backing_rest`, since nothing but the tests uses it.

## Problem

`stepDescriptionOf` (`StepGridLabels.kt`), a cell's state description:

```kotlin
BackingStep.Rest -> stringResource(Res.string.backing_rest)
is BackingStep.Hit -> stringResource(if (step.isAccent) Res.string.metronome_level_accent else Res.string.metronome_level_normal)
BackingStep.Hold, BackingStep.Sustain -> stringResource(Res.string.backing_hold)
is BackingStep.Note -> stepMarkOf(step)
```

So a melodic whole chord and a drum hit are both "plain" (the metronome's beat level, an adjective agreeing with
"level" in inflected languages: "egyszerű"), a role is read as "R", "3", "5", and Hold and Held chord are both
"held". The cell's name is `backing_step` ("Step 9") with no track, so exploring by touch never says which row it is
on. A muted or soloed-out track is only drawn faded (`StepTrackHead`'s alpha). The dropdown's words
(`backing_step_rest` … `backing_step_hold`, via `stepChoiceNameOf`) already exist in every language. Verified by
reading.

## Fix

1. `StepGridLabels.kt`: split the word out of `stepChoiceNameOf` into `stepWordOf(step, isDrum): StringResource` (the
   existing `when`), used by `stepChoiceNameOf` and by `stepDescriptionOf(step, isDrum)`, which becomes
   `stringResource(stepWordOf(step, isDrum))`. With plan 17 (`BackingStep.Unknown`, which only a locked row holds, so
   no cell shows it) the `when` maps it to `backing_step_rest`, as 17 maps it in `stepChoiceNameOf`; whichever plan
   lands second keeps the two in one `when`.
2. `StepTrackCells.kt` `CellMark`: the content description names the track: a new string `backing_track_step`
   "%1$s, step %2$d" with `trackNameOf(track)` (plan 27's name where it is taken) and the number, replacing
   `backing_step` there. `backing_step` stays only if something else uses it (the tests do; switch them).
3. `StepTrackHead`: take the `BackingTrackLevel` (or `isMuted`, `isSoloed`, `isHeard`) and set a `stateDescription`:
   new strings `backing_track_muted` "Muted", `backing_track_soloed` "Soloed", and `backing_track_not_heard`
   "Not heard while another track is soloed"; none for a plain heard track. `BackingStepGrid` passes
   `trackMix.of(track.index)`.
4. Remove `backing_rest` and `backing_step` from every `strings.xml` (no use left once the tests are switched);
   `backing_hold` stays (`BackingBarSheet`).

Strings added in every language: `backing_track_step`, `backing_track_muted`, `backing_track_soloed`,
`backing_track_not_heard`. Update the screen's `CLAUDE.md` where it says what a cell or a head shows if needed.
After plan 27 if both are taken (both touch `StepTrackHead` and `trackNameOf`).

## Tests

`BackingFlowTest`: update `a melodic cell picks its role from a dropdown and a drum cell toggles a hit …` — its
`firstSteps` matcher becomes per track (`hasContentDescription(string(Res.string.backing_track_step, name, 1))`) and
its expected states `string(Res.string.backing_step_third)`, `backing_step_hit`, and `backing_step_accent` instead of
`"3"` and the metronome levels. Add `a muted track's head says so` — open the bass head, switch Mute, close, and assert
the head's state description is `backing_track_muted`; solo the guitar and assert the kick's is
`backing_track_not_heard`. The first test's `string(Res.string.backing_step, 2)` matcher changes the same way.
