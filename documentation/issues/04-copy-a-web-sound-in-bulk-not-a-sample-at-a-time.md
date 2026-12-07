<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Copy a web sound into its buffer in chunks, not one interop call per sample

**Kind:** performance  ·  **Severity:** medium  ·  **Platforms:** web
**Files:** `libs/metronome/implementation/src/wasmJsMain/kotlin/com/pandulapeter/campfire/metronome/implementation/WebAudioOutput.kt`,
`libs/metronome/implementation/src/wasmJsTest/kotlin/com/pandulapeter/campfire/metronome/implementation/WebAudioOutputTest.kt`
(finding 01's), `libs/metronome/implementation/CLAUDE.md`, `documentation/plans/backing-track.md` (the "remaining
lever" line, if step 2 is done)

## Problem

```kotlin
private fun loadVoice(key: String, samples: FloatArray) {
    createVoiceBuffer(key, samples.size)
    samples.forEachIndexed { index, sample -> setVoiceSample(key, index, sample.toDouble()) }
}
private fun setVoiceSample(key: String, index: Int, sample: Double): Unit =
    js("{ window.__campfireMetronome.buffers[key].getChannelData(0)[index] = sample; }")
```

One Wasm-to-JS call per sample, each converting `key` to a JS string and looking the buffer and its channel up again.
Measured with a probe at `2aed926c9`: a 12-chord loop of kick, snare, hat, bass, guitar, and pad is 7.0 M samples
(28.1 MB as floats) at 120 bpm, 9.0 M at 70 bpm; a key change copies a whole new set. On the web the engine runs on the
page's one thread (`Dispatchers.Default`), inside `output.start` (`stream.prepare`) and before the clock is read for
every update that brings new sounds, so the tab freezes for as long as the copy takes, and beats due meanwhile are
dropped (finding 02). The copy's time in a browser is unmeasured.

## Fix

Step 1, recommended: carry samples across the way `data/model`'s `web/Uint8Arrays.kt` carries bytes (the one thing
that crosses in bulk is a string): quantize each sample to 16 bits (`(sample.coerceIn(-1f, 1f) * 32767).toInt() and
0xFFFF`, a char each; the other platforms play 16-bit PCM anyway), build a `String` of up to 0x8000 chars from a
`CharArray`, hand it over with `toJsString()`, and fill the channel JS-side (`channel[offset + i] =
((text.charCodeAt(i) << 16) >> 16) / 32767`). The channel array is looked up once per buffer, not per sample. Lone
surrogates must survive the crossing: the test below says so.

Fallback if that test fails: keep one call per sample but cache the channel array JS-side at `createVoiceBuffer` and
drop the `key` parameter (as `WebTunerAudio`'s `setTunerToneSample` does).

Step 2, only if step 1's measured copy of the loop above still takes over ~100 ms in Chrome on the desktop: render and
copy off the page's thread is out of reach (Kotlin/Wasm has no shared memory with a worker), so slice the copy instead,
yielding to the page between sounds (`yield()` in a suspending `prepare` path). Drop step 2 if the measurement is under
it.

## Tests

In finding 01's `WebAudioOutputTest` (headless Chrome): `a sound copied into a web buffer reads back within one
16-bit step` over a sweep of every 16-bit value (surrogates included), and a timing printed for copying 7 M samples,
the number step 2 is gated on (a measurement, not an assertion: no fixed time bound).

`CLAUDE.md`, Web: "An accompaniment's sounds are copied once …" gains "as 16-bit text, 32 K samples a call".
