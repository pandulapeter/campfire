<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Let every stop of the click reach who follows it, a second refusal included

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** Android and iOS mostly (a call in progress refuses the audio), all
**Files:** `libs/metronome/api/src/commonMain/kotlin/com/pandulapeter/campfire/metronome/api/model/MetronomePlayback.kt`,
`libs/metronome/implementation/…/MetronomeEngine.kt` (`stopPlaying`), the tests that compare a `Stopped` by equality
(`MetronomeEngineTest`, `MetronomeStopTest`, `MetronomeAccompanimentTest`, and `MetronomePhraseTest`), and
`RecordingMetronome` and `BackingPlayerTest` in `presentation/music`

**Challenged:** amended — the guard `stopPlaying` needs is spelled out, the readers are checked rather than left to check,
and the tests say what makes them fail without the fix.

## Problem

`MetronomePlayback.Stopped` is a data class in a `MutableStateFlow`, so a stop equal to the one before it emits nothing.
`MetronomeEngine.startSession` publishes `MetronomePlayback.Stopped(result.reason)` where the output refuses. During a phone
call the first press of Play says why it did not start; the second one is refused alike, and nobody hears of it:

- `BackingPlayer.startFollowingEngine` never wakes, so the backing shows its Stop button in silence until it is pressed;
- `MetronomeController.startReportingStops` says nothing, so the click's play button looks dead.

`PhrasePlayback.Stopped` already answers this for the sheets' notes, and its KDoc says why it is no data class: "every ending
is an event of its own, so that a second refusal reaches a collector of the state as the first did".

## Fix

Make `MetronomePlayback.Stopped` a plain class as `PhrasePlayback.Stopped` is, with the same KDoc reason and `toString`.
(Rejected: a session number on it, and a separate flow of reasons, both more than the sheets' notes needed. Publishing a
plain stop before the start does not work, as the state flow conflates the two.)

`stopPlaying` runs on engines stopped already (`stopSound`, on every screen left), and would now emit each time. It still
closes the output (a preview's session may be open), but leaves a plain stop as it is; a stop after a refusal still clears
the reason, as now. Its last line becomes:

```kotlin
val playback = _playback.value
if (playback !is MetronomePlayback.Stopped || playback.reason != null) _playback.value = MetronomePlayback.Stopped()
```

The engine's other stops need no guard: `onLost` publishes only where a click was playing, the phrase branch of
`stopPlaying` and `endPlayedOnce` run only under `Playing`, and `startSession` and a failed render each publish one ending.

The readers of `playback`, checked, need no change:

- `BackingPlayer.startFollowingEngine` ends only a backing on the engine, after the engine has settled, so an extra or late
  stop does nothing. `apply` sets `_loop` before its start, so the refusal finds `isOnEngine` true.
- `MetronomeController.startReportingStops` says one message per refusal, which the snackbar queues as it does the sheets'
  notes'; the plain stop after it has no reason and says nothing. `drop(1)` still drops only the value standing as a view
  model is built, not a later refusal alike.
- The Android service, the iOS notifier, and the web's collector only clear what they show, which repeats harmlessly. The
  service's comment on a `StateFlow` never repeating a value stays true of a plain stop.
- The composables read `is Playing` or its pattern; none keys on or compares a `Stopped`.
- `Breadcrumbs.kt` maps to the reason and drops repeats, so a second refusal is not logged there; leave it
  (`BackingPlayer` logs its own).

## Tests

- `MetronomeEngineTest`: an output that refuses twice, `runCurrent()` after each start, and a collector in the background
  scope hearing `null`, `AUDIO_REFUSED`, `AUDIO_REFUSED` (`MetronomePhraseTest` has the same for a phrase); fails today with
  one refusal. Beside it, two stops of a stopped engine emit nothing, and a stop after a refusal emits one plain stop:
  these guard the new `stopPlaying` line.
- `BackingPlayerTest`: a backing refused, started again and refused again, has `isPlaying` false both times; fails today at
  the second. `RecordingMetronome` gets a `refusal: MetronomeStopReason?` its `start` publishes as `Stopped(refusal)`
  instead of playing.
- The equality assertions on `Stopped(…)` (`git grep -n 'MetronomePlayback.Stopped(' -- '*Test.kt'`) compare
  `assertIs<MetronomePlayback.Stopped>(…).reason` instead; those that only pass one as an argument stay.

Independent of plan 01, in either order; both add to `BackingPlayerTest`.
