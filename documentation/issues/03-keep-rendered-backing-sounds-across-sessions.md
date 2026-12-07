<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Keep a backing's rendered sounds across play and stop, and render no update for a stream already closed

**Kind:** performance  ·  **Severity:** medium  ·  **Platforms:** all
**Files:** `libs/metronome/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/metronome/implementation/ClickStream.kt`,
`libs/metronome/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/metronome/implementation/MetronomeEngine.kt`,
`libs/metronome/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/metronome/implementation/AccompanimentRenderer.kt`,
`libs/metronome/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/metronome/implementation/MetronomeAccompanimentTest.kt`,
`libs/metronome/implementation/CLAUDE.md`

**Decided (default taken, not asked):** the rendered sounds are let go 60 s after the output closes.

## Problem

`ClickStream` owns its renderer, and every session builds a new stream (`MetronomeEngine.streamFor`):

```kotlin
internal class ClickStream(val sampleRate: Int, pattern: MetronomePattern?) {
    private val renderer = AccompanimentRenderer(sampleRate)
    private var sequencer = pattern?.let { MetronomeSequencer(sampleRate, it, renderer.loopOf(it)) }
```

So Play, Stop, Play renders the whole loop again, on the engine's one confined coroutine, before the output starts.
Measured with a probe at `2aed926c9`: a 12-chord loop of kick, snare, hat, bass, guitar, and pad renders in ~90 ms on
the desktop JVM (160 ms cold); a phone or a wasm tab is several times slower. And `updateStream` queues
`onEngine { stream.renderUpdate() }` on the stream it captured, so an update made just before a stop still renders a
whole loop for a stream nobody will play.

## Fix

- Move the renderer out of the stream: `MetronomeEngine` keeps one `AccompanimentRenderer` (with its sample rate;
  replaced when a session's rate differs) and hands it to `ClickStream`'s constructor. It is only ever used on the
  engine's thread, as now. Its trimming stays: it keeps the sounds of the last loop it built.
- `updateStream`'s queued render: `onEngine { if (this.stream === stream) stream.renderUpdate() }`.
- Memory: kept across sessions, the last loop's sounds stay held while stopped (28 MB for the loop above at 120 bpm,
  finding 06). **Decision:** (recommended) release the renderer once the output has closed and no session started for
  60 s (a `holdJob`-like job on the engine); or release it as the output closes, keeping only the play/stop/play within
  one session-closing window; or keep it for the process.
- A session whose pattern has no accompaniment leaves the renderer alone (a click started between two backings).

## Tests

In `MetronomeAccompanimentTest` (virtual time, `FakeAudioOutput`), counting renders through a seam (an
`AccompanimentRenderer` counting `render` calls, or the `RenderedSound.id`s handed to `SoundSink.prepare`):
`a backing started, stopped, and started again renders its sounds once`;
`an update queued before a stop renders nothing once the stream is closed`;
`the rendered sounds are let go a minute after the output closes` (for the recommended option).

`CLAUDE.md`, Accompaniment: "rendered by `ClickStream` on the engine's thread (`AccompanimentRenderer`)" becomes "by
the engine's one `AccompanimentRenderer`, kept across sessions …", and "A sound stays cached while its key is in the
current loop" gains "and for a minute after the output closes".
