<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Ramp a web backing hit down from the level its damping has reached, and test the web output in the browser

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** web
**Files:** `libs/metronome/implementation/src/wasmJsMain/kotlin/com/pandulapeter/campfire/metronome/implementation/WebAudioRamps.kt`,
`libs/metronome/implementation/src/wasmJsMain/kotlin/com/pandulapeter/campfire/metronome/implementation/WebAudioOutput.kt`
(`installAudio`'s `levelAt`), new `libs/metronome/implementation/src/wasmJsTest/kotlin/com/pandulapeter/campfire/metronome/implementation/WebAudioRampsTest.kt`
and `WebAudioOutputTest.kt` beside it, new `gradle/karma.config.d/audio.js`, `libs/metronome/implementation/CLAUDE.md`
**Challenged:** amended — the launcher gets a name of its own; the tests reset the page-wide `window.__campfireMetronome`
between them; the Linux CI clock is checked before landing, not after; `rampDown`'s rule covers a second fade inside a
first.

## Problem

`fadeOutWebBacking` (and the open-hat cut in `playBacking`) ends a hit with:

```js
hit.gain.gain.cancelScheduledValues(at);
hit.gain.gain.setValueAtTime(metronome.levelAt(hit, at), at);
```

A damped hit's gain was scheduled as `setValueAtTime(gain, dampAt)` + `linearRampToValueAtTime(0, endsAt)`. A ramp's
event time is its end, so `cancelScheduledValues(at)` with `dampAt < at < endsAt` removes the ramp, and the Web Audio
spec restores the value before it: the gain holds `gain` (full level) from `dampAt` to `at`, then steps to
`levelAt(at)`. A half-released guitar or pad swells back up and clicks when a backing is switched off or a track muted.
The room's sound (`dampTimeConstant >= 0`) is continuous before its tail fade (`setTargetAtTime`'s event time is
`dampAt`, so it survives), but within the last `Reverb.TAIL_FADE_SECONDS` (0.25 s) it holds `levelAt(fadeAt)` and then
steps, since `levelAt` ignores that fade. A cut or fade landing inside an earlier cut's or fade's ramp likewise restores
the full level (`levelAt` knows nothing of them). Verified against the code and the spec; not heard (no web run here).

## Fix

One JS helper in `installAudio`, `metronome.rampDown(hit, at, seconds)`, used by the cut and by `fadeOutWebBacking`:
cancel from `at`, then re-create the curve up to `at` with the event that continues the one left: where `at` falls
inside a linear segment, i.e. the cancel removed a `linearRampToValueAtTime` ending after `at` (the linear damping, the
tail's fade, an earlier cut or fade, whether that segment began with a `setValueAtTime` or with the end of an earlier
`rampDown`'s own `linearRampToValueAtTime(levelAt, at)`), `linearRampToValueAtTime(levelAt(hit, at), at)`; otherwise
(before `dampAt`, or inside `setTargetAtTime`'s decay) `setValueAtTime(levelAt(hit, at), at)`; then
`linearRampToValueAtTime(0, at + seconds)`. Decide it from the times stored on the hit, not from the event kinds: the
first `rampDown` leaves a `linearRamp` (not a `setValueAtTime`) before the second one's `at`. `levelAt` learns the tail
fade and the hit's own last ramp (store `rampFrom`, `rampLevel`, `rampTo` on the hit when ramping).

`cancelAndHoldAtTime` would do this in one call, but Firefox has none; feature-detecting it gives two paths to test, so
the helper alone is recommended.

## Tests

The browser tests already run every module's tests in headless Chrome (`wasmJsBrowserTest`, `gradle/karma.config.d`).

- `WebAudioRampsTest`, on an `OfflineAudioContext` (no autoplay policy applies, renders deterministically): install
  the audio, put an offline context and a master gain into `window.__campfireMetronome`, a buffer of ones as a key,
  call `playBacking` with a linear damping, then `fadeOutWebBacking` halfway through the release, render, and assert
  `a backing fading halfway through a hit's release never rises above the release's line`; the same for the room's
  tail fade and for a closed hat cutting an open one mid-fade.
- `WebAudioOutputTest` (`the web output keeps scheduling beats past a damped guitar hit`): the regression test for the
  stop-before-start defect fixed in the review. Feasible: a probe showed headless Chrome keeps an `AudioContext`
  `suspended` with its clock at 0 unless launched with `--autoplay-policy=no-user-gesture-required`, with which it
  runs. Add `gradle/karma.config.d/audio.js` defining a custom launcher **of its own name** (`ChromeHeadlessAudio`,
  `base: 'ChromeHeadless'`, `flags: ['--autoplay-policy=no-user-gesture-required']`) and replacing `"ChromeHeadless"`
  with it in `config.browsers` (the generated `karma.conf.js` has `"browsers": ["ChromeHeadless"]`,
  `"customLaunchers": {}`). Not a launcher named `ChromeHeadless` itself: Karma registers each custom launcher as
  `launcher:<name>` and resolves its `base` by the same key, so it would be its own base. It applies to every module
  (no other module's tests open an `AudioContext`; the folder is a declared input, so every module's browser tests run
  once more).
  `metronome-timer.js` is not served to the tests: before `start`, install the audio (`setGestureListening(false)`)
  and set `window.__campfireMetronome.timer` to a fake whose `postMessage('start')` starts a 25 ms `setInterval`
  resolving `metronome.waiting` and whose `postMessage('stop')` clears it (`closeContext` sends it). Start with
  `ClickStream(it, pattern with one damped GUITAR hit)`, wait 1.5 s of real time (`withContext(Dispatchers.Default)`),
  and assert `stream.renderedTicks` holds at least two bars' ticks. Assert first that the context's clock moved, so a
  CI Chrome without audio fails loudly, never passes silently.
- **One page, one `window.__campfireMetronome`**: Karma runs every test class of the module in the same page, and
  `installAudio` returns early once the object exists. `openContext` reuses `metronome.context` when it is set, so an
  `OfflineAudioContext` left there by `WebAudioRampsTest` would be the context `WebAudioOutputTest` (and plans 04 and
  07) start on, its clock frozen (an offline context only moves while rendering). Each test saves the fields it sets
  (`context`, `master`, `timer`, `backing`, `buffers`) and puts them back in a `finally` (the offline tests set
  `context` back to null; the output tests `stop()` the output and close the real context they made), so test order
  never matters.
- **Linux before landing**: `test-web` runs `wasmJsBrowserTest` on `ubuntu-latest` on every push to `main`, which has
  no sound device; Chrome is expected to fall back to a fake output whose clock runs, but nothing here has shown it. A
  fails-loudly assertion that fails there fails `main`. Check it before landing, without CI: in the Lima VM
  (`campfire-linux`, Ubuntu 24.04, no sound device), `npx playwright install chromium` and open a page that makes an
  `AudioContext` under `--headless --autoplay-policy=no-user-gesture-required` and reads `currentTime` after a second.
  If it stays at 0, keep `WebAudioRampsTest` alone, leave `WebAudioOutputTest` and `audio.js` out, and say so in the
  report: plans 04 and 07 then put their browser tests on an `OfflineAudioContext` or drop them.

Document the browser tests in the module's `CLAUDE.md` (Web bullet: "tested in headless Chrome").
