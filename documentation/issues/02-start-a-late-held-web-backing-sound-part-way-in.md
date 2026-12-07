<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Start a late held web backing sound part way in, rather than dropping the rest of its bar

**Kind:** bug  ·  **Severity:** low  ·  **Platforms:** web
**Files:** `libs/metronome/implementation/src/wasmJsMain/kotlin/com/pandulapeter/campfire/metronome/implementation/WebAudioOutput.kt`,
`libs/metronome/implementation/src/wasmJsMain/kotlin/com/pandulapeter/campfire/metronome/implementation/WebAudioRamps.kt`,
a new common decision function (e.g. `LateStart.kt` in `commonMain`) and its `commonTest`,
`libs/metronome/implementation/CLAUDE.md`
**Challenged:** amended — the 5 ms fade-in ends on the damping's line, not the hit's full level, and a room started
inside its decay has its `setTargetAtTime` issued again after the fade-in; otherwise a hit started late in its release
swells back to full level and its room holds full level until its tail fade, then steps.

## Problem

`WebAudioOutput.onTimeOf`, used for clicks and for every accompaniment hit (`SoundSink.accompaniment`):

```kotlin
val time = startTime + frame.toDouble() / sampleRate
val now = contextTime()
return if (time < now - LATE_SECONDS) null else maxOf(time, now)
```

with `LATE_SECONDS = 0.005`. Hits are handed out with their beat's click, about 100 ms ahead, so any main-thread stall
longer than that across a downbeat (a garbage collection, a layout, the per-sample copy of finding 04) drops a pad or
bass held for the bar, and its room, whole: the bar plays without it. Right for a click or a drum (played late, it is
out of time), wrong for a sound that is mostly held.

## Fix

- A pure function in `commonMain`, so it is tested on every target, deciding for a hit due at `time` with `now`:
  play at `time` (not late), drop, or start at `now` with an `offset = now - time` into the buffer. Start late only for
  a damped voice (`sound.reverb != null || sound.holdFrames != Int.MAX_VALUE`; drums never) and only while it still
  sounds for at least `MIN_LATE_SECONDS` (recommended 0.1 s) after `now`: before its damping's end
  (`dampAt + dampSeconds`) where damped, else before its buffer's end.
- `playBacking` takes an `offset` (seconds) and calls `source.start(startAt, offset)`; `dampAt` stays absolute (the
  damping stays where the hit's duration puts it), so the gain ramps are unchanged. The hit's `start` stays `time` (the
  cut and the fade compare against it). The room's buffer gets the same offset.
- To avoid a click where a sound enters mid-waveform, ramp its gain from 0 over ~5 ms at `startAt` when `offset > 0`:
  `setValueAtTime(0, startAt)` + `linearRampToValueAtTime(levelAt(hit, enteredAt), enteredAt)` with
  `enteredAt = startAt + 0.005` — **the damping's level there, not `gain`**. A late start is allowed up to the damping's
  end, so `dampAt` is often before `startAt`, and the events are ordered by time, not by call:
  - linear damping (the dry sound): the existing `linearRampToValueAtTime(0, endsAt)` then runs from
    `(enteredAt, levelAt(enteredAt))`, on the release's own line. With `gain` as the target it would rise back to full
    level and release from there.
  - the room (`setTargetAtTime`): `setValueAtTime(0, startAt)` ends the target curve begun at `dampAt < startAt`, so
    after the fade-in the room would hold `gain` until `fadeAt` and then step to `levelAt(fadeAt)`. Where
    `enteredAt > dampAt` and `enteredAt < fadeAt`, add `setTargetAtTime(0, enteredAt, dampTimeConstant)` (an
    exponential is memoryless: the same curve from there). Skip the `setValueAtTime(gain, dampAt)` and
    `setTargetAtTime(0, dampAt, …)` events where `dampAt < startAt`; they would only be overridden.
  - `levelAt` learns the fade-in (0 to `levelAt(enteredAt)` over `[startAt, enteredAt]`), so a cut or a fade inside it
    (finding 01's `rampDown`, a linear segment) ramps down from where the fade-in is.

Clicks and drum hits keep the drop.

## Tests

In `commonTest`, on the new function: `a held pad due before a stall starts where it would be by now`,
`a drum hit due before a stall is dropped`, `a damped hit whose damping has ended by now is dropped`,
`a hit due within five milliseconds plays at once from its start`. The ramp in `playBacking` is covered by
finding 01's `WebAudioRampsTest` setup (01 goes first): add `a late pad enters from silence without a step`, and
`a hit started late in its release never rises above the release's line` and `a room started late in its decay
follows the room's curve to its tail fade` (each on a buffer of ones, a late start past `dampAt`, rendered offline and
compared with the curve of the same hit started on time). The last two fail with the fade-in ramping to `gain`.

Update the module `CLAUDE.md` Web bullet: "A click or a backing hit more than 5 ms past (a stalled tab) is dropped"
becomes "A click or a drum hit … dropped; a held sound starts where it would be by now, faded in over 5 ms."
