<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Render a playing backing's update a sound at a time, yielding the engine's thread between sounds

**Kind:** performance  ·  **Severity:** medium  ·  **Platforms:** all (the web most: the page's only thread)
**Files:** `libs/metronome/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/metronome/implementation/AccompanimentRenderer.kt`,
`libs/metronome/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/metronome/implementation/ClickStream.kt`,
`libs/metronome/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/metronome/implementation/MetronomeEngine.kt`,
`libs/metronome/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/metronome/implementation/AccompanimentRendererTest.kt`,
`libs/metronome/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/metronome/implementation/ClickStreamTest.kt`,
`libs/metronome/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/metronome/implementation/MetronomeEngineTest.kt`,
`libs/metronome/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/metronome/implementation/MetronomeAccompanimentTest.kt`,
`libs/metronome/implementation/CLAUDE.md`,
`libs/metronome/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/metronome/implementation/RendererKeeper.kt` (new)
**Challenged:** amended — `yield()` never hands the web page's event loop a turn (kotlinx.coroutines 1.11's wasm
`Dispatchers.Default` runs up to 16 queued tasks per macrotask, and `limitedParallelism(1)` up to 16 more per dispatch),
so the render now also suspends with `delay(1)` once a slice of 8 ms of rendering has passed; and `MetronomeEngine.kt`,
at its 500-line limit, makes room by moving the renderer's keeping and release into a new `RendererKeeper.kt`.

First of the engine lane (then plans 24 and 25, which touch `AccompanimentRenderer.kt` and `WebAudioOutput.kt`).

## Problem

While a backing plays, every change to it (a transpose, a voice or groove changed, a groove auditioned, a capo, a
reference pitch) renders the new loop's sounds in one go on the engine's confined coroutine
(`MetronomeEngine.updateStream` → `ClickStream.renderUpdate` → `AccompanimentRenderer.loopOf`):

```kotlin
onEngine {
    if (this.stream !== stream) return@onEngine
    try {
        stream.renderUpdate()
    …
```
```kotlin
used[key] = if (cached != null && cached.holdFrames >= framesOf(holdMillis)) cached else render(key, holdMillis)
```

A sound is keyed by its notes, so a transpose renders every pitched sound again. The engine runs on
`Dispatchers.Default.limitedParallelism(1)` (`MetronomeImpl`), which on wasmJs is the page's one thread: for the whole
render the page draws no frame and `WebAudioOutput`'s scheduling coroutine (the same thread) schedules nothing; past the
~100 ms queued and the beat of look-ahead, clicks and drum hits more than 5 ms late are dropped (`onTimeOf`) and held
sounds start late. On Android, iOS, and the desktop the audio thread plays on with the old loop, but every other engine
call waits behind the render: `stop()` (a press of Stop is heard late), the heard-beat release loop (`releaseHeard`, so
the playhead and the lit bar freeze, then jump), and the next update.

**Measured** (throwaway probe in `libs/metronome/implementation`'s `commonTest`, a 12-bar loop, one chord a bar, 12
chords: a pad's four-note chord held a bar, a guitar strummed down and up in eighths, a bass's root and fifth; 55
sounds, 46 MB): the desktop JVM renders it cold in 151–200 ms and a transpose by a semitone in 67–110 ms (six warm
transposes 70–131 ms); headless Chrome (`wasmJsBrowserTest`, the development build) in 597 ms cold and 258–299 ms per
transpose. That is three times the ~100 ms the web output keeps queued, and 5–6 times the 50 ms the review's gate
named. The 72nd sweep dropped "yielding between sounds" on a measured copy time (~30 ms for 7 M samples), not this
render time, which was never measured.

## Fix

Render an update's missing sounds one at a time, yielding the engine's thread after each, while the loop playing plays
on; the loop is handed over whole once complete, as now. A start's first render stays as it is (it runs inside
`AudioOutput.start` before any clock or sound, so nothing is dropped; the press shows one long frame on the web, which
this plan does not change).

1. `AccompanimentRenderer.kt`: split `loopOf` into its planning (placements, `longestMillis`, `muted`: no rendering), its
   rendering, and its assembly (the `beats`, `sounds = used`, the `AccompanimentLoop`). Keep `open fun loopOf(pattern)`
   as plan → render every missing sound → assemble (the start's path and today's tests). Add
   `open suspend fun loopOfInSteps(pattern: MetronomePattern, isCurrent: () -> Boolean): AccompanimentLoop?`: plan, then
   for each key not cached at its hold length: return null if `!isCurrent()`; render it; put it in `sounds` at once (so a
   render abandoned for a newer update keeps what it rendered, and the next one finds it); then let the engine's thread
   go (below). Then assemble, trimming `sounds` to `used` only there. A sound already cached costs nothing and does not
   yield.

   **How it lets go, on every platform the same code:** after each sound `yield()`, which lets the engine's other calls
   queued on its confined dispatcher run (a stop, an update, the release loop); and, where `RENDER_SLICE_MILLIS` (8) or
   more have passed since the render started or last did so (`TimeSource.Monotonic.markNow()`), `delay(1)` instead.
   The delay is what the web needs: there `yield()` returns to the page's event loop only rarely, since the wasm
   `Dispatchers.Default` (`WindowDispatcher`, kotlinx.coroutines 1.11 `JSDispatcher.kt`'s `MessageQueue`) runs up to 16
   queued tasks in one macrotask and the engine's `limitedParallelism(1)` view runs up to 16 of its own before it
   dispatches again, so a yielding render of 55 sounds would most often finish in the one task it started in, drawing no
   frame and leaving `WebAudioOutput`'s timer-driven scheduling coroutine waiting. `delay` resumes through the
   dispatcher's `setTimeout` (`LimitedDispatcher` delegates `Delay` to it), a task of its own after which the browser may
   draw and run the output's timer. Natively `delay(1)` only costs a millisecond per slice. A sound longer than a slice
   (the longest held pad, tens of milliseconds on the web) is still one stretch: the unit of work stays one sound. The failing renderer
   of `MetronomeEngineTest` (`FailingRenderer`, which overrides `loopOf`) overrides the new function too, or both call
   one `open` hook it overrides: keep the "an update that cannot be rendered stops the click with OUTPUT_FAILED" test
   meaningful.
2. `ClickStream.kt`: `renderUpdate()` becomes `suspend fun renderUpdate(isLive: () -> Boolean)`. It reads `queuedUpdate`
   without clearing it, renders with `isCurrent = { isLive() && queuedUpdate === update }`, and only when the loop is
   complete and still current clears `queuedUpdate` and sends the `Command.Update`; an abandoned render sends nothing.
   Keeping `queuedUpdate` in place while rendering is what lets `update` merge a newer change's `barChangeId` with the
   one in flight (`barChangeId ?: queuedUpdate?.barChangeId`), as today. Add `val hasQueuedUpdate get() = queuedUpdate != null`.
3. `MetronomeEngine.kt`: one render job at a time. `updateStream` queues the change (`stream.update(…)`) and, unless
   `renderJob?.isActive == true`, launches on `confined`:
   ```kotlin
   renderJob = scope.launch(confined) {
       while (this@MetronomeEngine.stream === stream && stream.hasQueuedUpdate) {
           try {
               stream.renderUpdate(isLive = { this@MetronomeEngine.stream === stream })
           } catch (exception: CancellationException) {
               throw exception
           } catch (throwable: Throwable) {
               // as today: println, closeOutput(), Stopped(OUTPUT_FAILED); then return
           }
       }
   }
   ```
   A running job sees a newer update at its next sound (`queuedUpdate` changed), abandons, and its loop renders the
   latest. `endSession` cancels `renderJob` and sets it null (it is on the same dispatcher, so the cancel lands at the
   job's next `yield` or `delay`).

   **Room in `MetronomeEngine.kt`** (500 lines, the limit; this step adds about six: the `renderJob` field, its cancel in
   `endSession`, the guard and loop around the render): move the renderer's keeping out of it into a new internal class
   in `RendererKeeper.kt`, built as `RendererKeeper(scope, confined, createRenderer)`: the `renderer` and
   `rendererReleaseJob` fields, `rendererFor(sampleRate)`, `releaseRendererLater()` (as `releaseLater()`, with its
   KDoc and `RENDERER_RELEASE_MILLIS`), and the two lines of `startSession` that cancel a pending release (as `keep()`).
   The engine holds `private val renderers = RendererKeeper(scope, confined, createRenderer)` and calls it where it
   called those; its constructor parameter `createRenderer` stays for the tests. That frees about a dozen lines; the
   file must end at 500 or fewer (the edit hook and `.github/scripts/check_sizes.py` fail it otherwise).

**Ordering and threads.** Everything above runs on the engine's confined coroutine; `yield()` lets the engine's other
calls (`stop`, `update`, the heard-beat release loop, a phrase, `onLost`) run between two sounds, each to completion,
on that same coroutine, so no state needs a lock. The output threads (Android's `AudioTrack` writer, iOS's feed
`NSThread`, the desktop's line thread, the web's scheduling coroutine) only ever see a whole loop through the stream's
`commands` channel, as now, and play the old loop until it arrives. On wasmJs only the slice's `delay(1)` reaches the
event loop (see step 1), so the page draws a frame and the web output schedules its next 100 ms at least every slice
plus one sound.

**A stop mid-render**: `stop()` runs at the next yield or delay, `closeOutput` sets `stream` null and `endSession` cancels the
job; nothing is handed to the stream, the sounds rendered so far stay in the renderer's cache (released a minute after
the output closes, as now). **A newer update mid-render**: as above, the newest wins, and a change from the next bar
keeps its id. **A start** of a new session while the old one closes: `startSession` → `endSession` cancels the job
first. **A render that throws**: as today, the session ends with `OUTPUT_FAILED`, the old loop fading with the session.

Platform outputs affected: none changes code. Heard: on the web the loop keeps playing through a transpose instead of
dropping beats; everywhere a change still arrives "from the next beat" once rendered, which is now later by the render
time spread over frames rather than after one stall (the same total on native).

`libs/metronome/implementation/CLAUDE.md`, "Accompaniment" and "Engine" sections: an update's sounds are rendered one at
a time on the engine's thread, yielding between them and handing the event loop a turn every 8 ms slice (the web's
`yield()` does not), the playing loop playing on until the new one is whole; a newer
update or a stop abandons a render, keeping what it rendered; a start's first loop is still rendered at once.

## Tests

- `AccompanimentRendererTest` (under `runTest`): `loopOfInSteps` gives the same loop as `loopOf` (same sounds, hits, gains); a render
  abandoned after its first sound (`isCurrent` false from then) returns null, and the next `loopOf` of the same pattern
  renders only the sounds it had not.
- `ClickStreamTest`: the two coalescing tests run under `runTest` with the suspending `renderUpdate`; add one where a
  newer update arrives during a render (an `isLive`/`isCurrent` that flips after one sound): nothing is sent for the
  first, the second sends the latest with the first's `barChangeId`.
- `MetronomeEngineTest` / `MetronomeAccompanimentTest` (virtual time): a stop made while an update renders (a renderer
  whose render suspends between sounds) ends the session at once and no `Command.Update` reaches the stream; beats are
  released between two sounds of a render (the release loop is not held up); the existing "an update that cannot be
  rendered…" test still passes.
- Re-run the probe of the Problem section in headless Chrome after the change if it helps judge it (throwaway, never
  committed): the time to the new loop grows by about a millisecond or four (the web clamps timers) per slice, and the longest stretch without a turn of the event loop is one slice plus one sound
  (a few to a few tens of milliseconds there, the longest held pad).
