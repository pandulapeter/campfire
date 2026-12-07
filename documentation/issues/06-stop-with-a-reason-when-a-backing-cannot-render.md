<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Stop with a reason when a backing cannot be rendered, and render before taking the audio

**Kind:** stability  ·  **Severity:** low  ·  **Platforms:** all (Android worst)
**Files:** `libs/metronome/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/metronome/implementation/MetronomeEngine.kt`,
`libs/metronome/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/metronome/implementation/ClickStream.kt`,
`libs/metronome/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/metronome/implementation/AudioOutput.kt`,
`libs/metronome/implementation/src/androidMain/kotlin/com/pandulapeter/campfire/metronome/implementation/AndroidAudioOutput.kt`
(and the iOS, desktop, web outputs' `start` for the same order),
`libs/metronome/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/metronome/implementation/MetronomeEngineTest.kt`,
`libs/metronome/implementation/CLAUDE.md`
**Challenged:** amended — iOS cannot render before the session is active (its rate is read from the active session), so
it renders right after activation and deactivates on a throw; Android renders before focus and the track (a track
built before a throw would never be released); the `AudioOutput.start` contract, the double render on `Unavailable`, the
noisy-receiver window, what a catch cannot catch, and the fake-order test's blind spot are stated; builds on plan 03's
renderer seam.

**Decided (default taken, not asked):** the stop reuses `OUTPUT_FAILED`, with no new string; the noisy-receiver window
during an Android render is accepted.

## Problem

Measured with a probe at `2aed926c9` (`AccompanimentRenderer.loopOf`, 48 kHz): a 12-chord loop of kick, snare, hat,
bass, guitar, and pad holds **28.1 MB** of samples at 120 bpm and **35.8 MB** at 70 bpm (a damped voice's dry sound is
its hit rounded up to a whole second plus its release, its room the dry length plus 1.5 s: a guitar eighth is 1.08 s dry
plus 2.58 s of room); a key change renders the new set while the playing loop holds the old, **48.9 MB** at once. The
web keeps a second copy in `AudioBuffer`s. Lower than the review's 60–70 MB estimate, so shrinking the sounds is not
planned; a held pad merged across bars (finding 14) would raise the pad's share.

What is planned is the failure: `AndroidAudioOutput.start` takes audio focus and registers the noisy receiver, then
calls `createStream(sampleRate)`, which renders the first loop. An `OutOfMemoryError` (or any defect in a synthesizer)
there escapes `start` ("never throws", `AudioOutput.kt`) and the engine's `onEngine` coroutine on
`Dispatchers.Default`, which has no handler: an Android crash, focus and receiver held. The same failure in
`ClickStream.renderUpdate` crashes the same way mid-play.

## Fix

- Render as early as each platform's rate allows, and release on a throw whatever was taken before it:
  - **Android**: read `PROPERTY_OUTPUT_SAMPLE_RATE` and build the stream before `requestAudioFocus` and before the
    `AudioTrack` is built (focus is not needed for the property). Before the track matters most: `stop()` only pauses
    and flushes a track, its `release()` is the feed thread's `finally`, so a track built before a throw that starts no
    feed thread is never released.
  - **iOS: not before activation.** `session.sampleRate` is the active session's rate (setting the category and
    activating can change the route, a Bluetooth headset's rate among them), and the engine's format is built from it:
    a stream rendered at the inactive session's rate would play at the wrong pitch and speed. Read the rate after
    `setActive(true)`, build the stream at once (before the `AVAudioEngine`), and on a throw call `deactivateSession()`
    and rethrow: `stop()` returns early while `player` is null, so it would leave the session active and other apps
    ducked or silenced.
  - **Desktop**: the rate is a constant; build the stream before opening the line.
  - **Web**: needs its context's rate first, so it closes the context on failure itself: `WebAudioOutput.stop` returns
    early while `job` is null (`job?.cancel() ?: return`), so a throw between `openContext` and the job's launch leaves
    the context active and the master gain connected.
  - `AudioOutput.start`'s KDoc ("Returns at once and never throws") becomes: never throws but for what `createStream`
    throws, having released everything it took first.
- Timing: `start` runs whole on the engine's confined coroutine, so no stop, update, or focus callback can land between
  the render and the acquiring; the total time to Playing (and so to the app's foreground service, started from the
  playback state) is unchanged, only its order. One cost: Android's noisy receiver is registered after the render, not
  before it, so headphones pulled during a long render (hundreds of milliseconds on a phone) are not heard and the
  click starts on the speaker. Accepted (it is a race of one render's length); say so in the KDoc.
- `MetronomeEngine.startSession`: `runCatching` around `output.start(...)` catching `Throwable` but rethrowing
  `CancellationException`; on failure close whatever was opened (`output.stop()`), log the exception's class only, and
  end in `Stopped(MetronomeStopReason.OUTPUT_FAILED)` ("The metronome stopped because the sound output failed."; no new
  string). **Decision:** (recommended) reuse `OUTPUT_FAILED`; or a new `BACKING_FAILED` reason with a string in every
  language saying the backing was too large to play.
- `updateStream`'s queued `renderUpdate` likewise: on failure, end the session through `closeOutput` with the same
  reason (the playing loop keeps sounding until then).
- `AudioOutputStart.Unavailable` (Android: a track that does not initialize) now comes after a render, and
  `startSession` then calls `silentOutput.start(createStream = streamFor(pattern))`, rendering again at 48 kHz (with
  plan 03's renderer, a whole render when the device's rate differs). Rare; inside the same catch. Leave it, or pass the
  first stream's rate to the silent output.
- What the catch reaches: on the JVM (Android, desktop) an `OutOfMemoryError` and any synthesizer exception; on
  Kotlin/Native and Kotlin/Wasm an allocation failure ends the process or traps the module and is not catchable, so
  there it covers a synthesizer's exception only. Say so in the KDoc rather than promise more.

## Tests

In `MetronomeEngineTest` with `FakeAudioOutput` on virtual time, a renderer that throws, through plan 03's renderer
seam (03 goes first): `a backing that fails to render stops the click with a reason instead of crashing` and
`a failed render mid-play fades and stops the session`. Not `an output whose stream cannot be built has taken no
focus`: on the fake it checks only the order the fake itself is written in, never a real output's. The real outputs'
order and their release on a throw are platform code no common test reaches; keep each one's order plain in its
`start` (a comment naming why the stream comes first, or right after activation on iOS).

`CLAUDE.md`, Engine: add "A loop that cannot be rendered ends the session with `OUTPUT_FAILED`; outputs render before
taking focus (iOS right after activating its session, whose rate it needs, the web after opening its context), and
release what they took when it throws."
