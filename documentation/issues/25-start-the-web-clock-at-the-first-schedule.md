<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Start the web output's clock when its first beats are scheduled, not when the session opens

**Kind:** bug  ·  **Severity:** low  ·  **Platforms:** web
**Files:** `libs/metronome/implementation/src/wasmJsMain/kotlin/com/pandulapeter/campfire/metronome/implementation/WebAudioOutput.kt`,
`libs/metronome/implementation/src/wasmJsTest/kotlin/com/pandulapeter/campfire/metronome/implementation/WebAudioOutputTest.kt`,
`libs/metronome/implementation/CLAUDE.md`

Last of the engine lane (after plans 23 and 24; plan 24 also changes `WebAudioOutput.kt`).

## Problem

`WebAudioOutput.start` sets the session's clock 50 ms ahead and only then launches the coroutine that schedules the
first clicks:

```kotlin
stream.prepare(sink)
startTime = contextTime() + START_DELAY_SECONDS
var isRunning = isContextRunning()
var isLost = false
job = scope.launch {
    while (isActive) {
        stream.schedule(
            clock = { AudioClock.framesSince(contextTime(), startTime, sampleRate) },
```

The launch runs on `Dispatchers.Default`, on wasmJs a task of the page's event loop: it starts only after `start`
returns, the engine has set `Playing` and launched its release loop, and whatever the browser runs first, typically
the animation frame in which the screen reacts to Playing (the transport, the lit bar, the dock). Frame 0, the
count-in's "one", is due at `startTime`; `onTimeOf` drops a click more than 5 ms (`LateStart.LATE_SECONDS`) past, and a
held sound starts late, faded in. So a first frame longer than about 55 ms, which a phone browser or a busy tab gives,
loses the first click of a session, the one a player counts in from. The native outputs have no such gap: they queue
their first buffers inside `start` (iOS, Android) or start the line clock with the first write.

## Fix

No measurement gate: the margin is spent on whatever the event loop does between two tasks, which nothing bounds, and
the fix costs a few lines. Read the clock for the first time where the first beats are scheduled.

1. `WebAudioOutput`: `private var isClockStarted = false`, cleared in `start` (before `stream.prepare(sink)`) and in
   `stop`. The `clock` lambda handed to `stream.schedule` starts the clock on its first call:
   ```kotlin
   clock = {
       if (!isClockStarted) {
           startTime = contextTime() + START_DELAY_SECONDS
           isClockStarted = true
       }
       AudioClock.framesSince(contextTime(), startTime, sampleRate)
   },
   ```
   `ClickStream.schedule` reads its clock only after it has prepared the loops that came in, so the first loop's copy
   (done in `start`, `stream.prepare(sink)`) and any update's copy still happen before the clock starts, as the comment
   above `stream.prepare(sink)` says; reword that comment: the clock starts at the first schedule, 50 ms ahead of it.
2. `heardFrame()`: `-1L` until `isClockStarted` (as with no job). The engine's release loop already treats -1 as
   nothing heard yet (Android before its first timestamp), and `closeOutput` waits for the silent frame, which only a
   schedule after the clock started can report.
3. Every other reader of `startTime` (`sink.accompaniment`'s `LateStart.of`, `fadeOutAccompaniment`, `fadeOutAll`,
   `timeOf`, `onTimeOf`) is called from `stream.schedule` after the clock read, so it sees the started clock. Grep for
   `startTime` to confirm nothing else reads it.

**Ordering, all on the page's one thread:** `start` opens the context, renders and copies the first loop, and launches
the job; the job's first `schedule` takes the queued commands, prepares, starts the clock 50 ms ahead, and schedules the
first 100 ms. **A stop before the job first runs:** `stop()` cancels the job and closes the context, as now; the clock
never started and `heardFrame` answers -1. **An update before the first schedule:** its command waits in the stream and
is taken by that schedule, as now. Platforms other than the web: unchanged.

`libs/metronome/implementation/CLAUDE.md`, the Web output bullet ("the first before the session's clock starts"): the
clock starts when the first beats are scheduled, 50 ms ahead of that moment.

## Tests

`WebAudioOutputTest` (headless Chrome, real `AudioContext`, set up as "the web output keeps scheduling beats past a
damped guitar hit" is): `heardFrame()` answers -1 right after `start` returns, before the job has run; then, with the
page's thread held for 100 ms (a busy wait on `performance.now()`: the context's own time may not move within one task) before the test yields, the first schedule starts
the clock from that moment: right after it `heardFrame()` is at most a few milliseconds' frames past 0 (negative while
the 50 ms lead runs), where the old code would answer about 50 ms of frames already heard, its first click due in the past.
