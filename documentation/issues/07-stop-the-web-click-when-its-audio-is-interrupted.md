<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Stop the web click when the browser interrupts its audio, instead of resuming it by itself

**Kind:** bug  ·  **Severity:** low  ·  **Platforms:** web (Safari, iOS browsers)
**Files:** `libs/metronome/implementation/src/wasmJsMain/kotlin/com/pandulapeter/campfire/metronome/implementation/WebAudioOutput.kt`,
`libs/metronome/implementation/src/wasmJsTest/kotlin/com/pandulapeter/campfire/metronome/implementation/WebAudioOutputTest.kt`
(finding 01's), `libs/metronome/implementation/CLAUDE.md`
**Challenged:** amended — "has run" read from the state alone would stop a session started right after another as
interrupted (the previous stop's `suspend()` still reads `running`, then lands); the session counts as having run only
once its own `resume()` has resolved, and a test starts a session straight after a stop.

**Decided (default taken, not asked):** any interruption stops the web click.

## Problem

The scheduling loop only maps the context's state to an audio issue:

```kotlin
isContextRunning().let { running ->
    if (running != isRunning) {
        isRunning = running
        listener.onAudioIssueChanged(if (running) null else MetronomeAudioIssue.WAITING_FOR_GESTURE)
    }
}
```

When Safari interrupts the context (`state` `interrupted`, or `suspended` on older WebKit) for a call, Siri, or another
app's audio, the clock freezes, the screen says it is waiting for a tap, and when the browser lets the context run
again the loop schedules on from where it froze: the click and its backing come back by themselves. On Android and iOS
an interruption stops the click (`AUDIO_INTERRUPTED`) and nothing comes back on its own. Verified against the code;
nothing in the session ever suspends its own context (`closeContext` does, after the session; the idle timeout only
while `!metronome.isActive`).

## Fix

Track whether the session's context has run: a context that is not running before it ever ran is still waiting for a
gesture (as now); one that stops running after it ran was taken by the browser.

**"Has run" is not `state === 'running'` seen once.** A session very often starts straight after the previous one's
`closeContext`, in the same engine step: `closeOutput`'s job calls `output.stop()` and then `startSession` (a Play
pressed during a stop's fade, a preview's or a phrase's session handed to a start). `closeContext` has just called
`context.suspend()`, and `state` changes only once the rendering thread answers (`openContext`'s own comment says so
of Gecko and WebKit, and Chrome sets it as the promise settles, so likely there too: the test below says). So the new session reads `running`, then
`suspended` as the old suspend lands, then `running` again as its own `resume()` lands: read from the state alone, it
would stop itself as interrupted at once. Instead, `openContext` marks the session's context as not yet run and has
its own `resume()` set the mark when it resolves (control messages run in order, so it resolves after any suspend sent
before it; under a gesture wait it resolves once a gesture lets the context start), tagged with the session (the
master gain it made) so a late resolution from an earlier session marks nothing. `onGesture`'s `resume()` sets the
same mark while a session is active. An interruption is then: marked as run, and `state !== 'running'`. Then the loop calls
`listener.onLost(MetronomeStopReason.AUDIO_INTERRUPTED)` once ("The metronome stopped for a call or another app.",
an existing string) and stops reporting. The engine's stop then runs its usual close (its fade is scheduled on a frozen
clock, and the output is stopped by the 1 s position-stall fallback).

Consequence to accept: iOS Safari also interrupts a page's audio when it goes to the background, so a web click there
now stops instead of resuming on return, which matches "a click never comes back on its own". **Decision:**
(recommended) stop on any interruption; or stop only on `interrupted`, leaving older WebKit's `suspended` as it is.

## Tests

In finding 01's `WebAudioOutputTest` (headless Chrome with the autoplay flag, the fake timer):
`a web context suspended under a playing click stops it as interrupted` (start, wait until the clock moves, call
`window.__campfireMetronome.context.suspend()` from the test, wait 200 ms, assert the listener got
`onLost(AUDIO_INTERRUPTED)` once), and `a web session started straight after a stop is not taken as interrupted`
(start, wait until the clock moves, `stop()` and `start()` again in one go, wait 300 ms, assert no `onLost` and the
clock moving); it fails with "has run" read from the state. The gesture wait itself cannot be produced under the
autoplay flag (the context runs at once) and is unchanged code; Safari's own `interrupted` state cannot be produced in Chrome.

`CLAUDE.md`, Web: add "A context that stops running after it ran (an interruption) stops the click as
`AUDIO_INTERRUPTED`; it never resumes by itself."
