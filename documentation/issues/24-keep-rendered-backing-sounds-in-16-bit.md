<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Keep the rendered backing sounds in 16 bits, halving what a long song's backing holds

**Kind:** performance  ·  **Severity:** medium  ·  **Platforms:** all
**Files:** `libs/metronome/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/metronome/implementation/AccompanimentRenderer.kt`,
`libs/metronome/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/metronome/implementation/RenderedSound.kt`,
`libs/metronome/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/metronome/implementation/ClickMixer.kt`,
`libs/metronome/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/metronome/implementation/LateStart.kt`,
`libs/metronome/implementation/src/wasmJsMain/kotlin/com/pandulapeter/campfire/metronome/implementation/WebAudioOutput.kt`,
`libs/metronome/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/metronome/implementation/AccompanimentRendererTest.kt`,
`libs/metronome/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/metronome/implementation/AccompanimentMixTest.kt`,
`libs/metronome/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/metronome/implementation/ClickMixerTest.kt`,
`libs/metronome/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/metronome/implementation/ReverbTest.kt`,
`libs/metronome/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/metronome/implementation/LateStartTest.kt`,
`libs/metronome/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/metronome/implementation/MetronomeStopTest.kt`,
`libs/metronome/implementation/CLAUDE.md`
**Challenged:** amended — the option's claims are now measured (no rendered sound reaches ±1, so the clamp clips
nothing; no dither, and why that is inaudible) and honest about the web, whose `AudioBuffer` copies stay 32-bit (a
quarter saved there, not half); the mixer reads back by `1 / Short.MAX_VALUE`, the inverse of the scale and of the web's
`/ 32767`, not `1 / 32_768`; and `loadVoice` takes only a `ShortArray` (clicks and phrase hits converted where loaded)
rather than gaining an overload, since `WebAudioOutput.kt` is at 485 of its 500 lines and plan 25 adds about eight.

After plan 23, in the engine lane (both change `AccompanimentRenderer.kt`), before plan 25 (both change `WebAudioOutput.kt`).

## Problem

Every distinct sound a backing plays is kept rendered for as long as its key is in the loop
(`AccompanimentRenderer.kt`): a damped voice as `samples` of its hold plus release and a `reverb` tail 1.5 s longer, both
`FloatArray`s at the output's rate (48 kHz: 192 KB a second each):

```kotlin
return RenderedSound(
    id = nextId++,
    samples = dry,
    reverb = Reverb.tailOf(dry, send, sampleRate),
    holdFrames = framesOf(holdMillis),
    …
```

A sound is its voice and notes, so the memory grows with each distinct chord per voice over the whole song, and with the
hold (a bar at a slow tempo, rounded up to a whole second). During an update both loops are alive: the new one in the
renderer, the one playing in the sequencer until the next beat. On the web every sound is copied once more into an
`AudioBuffer` (`loadVoice`, 32-bit floats on the audio side). Android has no `largeHeap` (a 192–256 MB heap on older
phones); an allocation that fails on iOS or wasm ends the process (`startSession`'s comment).

**Measured** (throwaway probe in `commonTest`, desktop JVM, summing `samples` and `reverb` sizes):

| backing | sounds | held | during a transpose |
|---|---|---|---|
| 12 chords, pad + guitar (down and up strokes) + bass, 120 BPM | 55 | 46 MB | 92 MB |
| 200 bars, 8 sections, 16 chords (a key change), pad + organ + electric piano + guitar + bass, 70 BPM | 79 | 98 MB | 197 MB |

By hold length in the second row: 47 MB of sounds held 4 s (pad, organ), 34 MB of 2 s, 16 MB of 1 s. The 72nd sweep
accepted 28–36 MB for a 12-chord loop; the second row is at the 100 MB threshold held and twice it during a transpose,
before the web's copy (another ~98 MB). The probe's test JVM ran out of heap holding three such renderers at once.

**Decision needed:** what to cut, if anything, from the memory a long backing holds.
- **(a) 16-bit storage (recommended):** keep `samples` and `reverb` as `ShortArray`s, scaled as the web already scales
  them for its copy (`(x.coerceIn(-1f, 1f) * Short.MAX_VALUE).roundToInt()`), and read them back as floats when mixed.
  Halves every figure above on Android, iOS, and the desktop (98 → 49 MB held, 197 → 98 MB during a transpose). On the
  web the engine's side halves too, but the `AudioBuffer` copies are 32-bit floats whatever is stored, so the web's
  total for the second row falls from about 196 to 147 MB held, a quarter. The web already plays these exact 16-bit
  values, so every platform then plays what the web plays. Measured (throwaway probe, every voice, chords of 1 to 8
  notes, drums of 1 to 5, held 2 s, dry and reverb): no sample reaches ±1 (dry peaks 0.25–0.70, drums 0.82, reverb
  tails 0.01–0.30), so the clamp clips nothing and the headroom the mixer's gains and soft clip work in is unchanged;
  sounds are quantized before they are summed, so each adds at most half a step (−96 dBFS) of error, a few steps at most
  for a dense bar, far under the soft clip's own shaping. There is no dither: a tail's last stretch below about −90 dBFS
  (up to about half the samples of a plucked voice's 3.6 s tail) becomes zeros and single steps, granular rather than smooth, at a level no
  listening gain the app allows makes audible, and again exactly what the web plays today. The synthesizers' golden
  checksums do not move (they checksum the synthesizers' own output, before storage); mixer tests comparing mixed floats
  to a sound's floats need a tolerance of a 16-bit step per sound.
- **(b) Reverb tails at half the rate** (24 kHz, read at half speed when mixed): saves about a quarter (the tails are
  roughly half the bytes); dulls the room's top octave, and the web would need its own resampling. Smaller gain, a sound
  change.
- **(c) A cap on distinct held sounds, the least used re-rendered:** does not fit the design: a loop needs every one of
  its sounds to play its bars, and re-rendering while playing is the stall plan 23 removes. Not recommended.
- **(d) Accept** the figures as they are (the 72nd sweep's choice for 28–36 MB), the worst case being an uncommon song
  shape on an old Android phone.

## Fix

For option (a); if the owner picks (d), delete this plan; for (b), rewrite it.

1. `RenderedSound.kt`: `samples: ShortArray`, `reverb: ShortArray?`; KDoc: 16-bit, scaled by `Short.MAX_VALUE`, as the
   web's copy always was. A helper `fun FloatArray.toSoundSamples(): ShortArray` (clamp to −1..1, `* Short.MAX_VALUE`,
   `roundToInt()`) beside it.
2. `AccompanimentRenderer.render`: convert `dry` (after `Reverb.tailOf` read it as floats) and the tail; drums' `Reverb.withTail`
   result too. Free the float arrays at once (locals). `samples.isEmpty()` checks are unchanged.
3. `ClickMixer.kt`: `PlayingSound` is shared with phrase hits (`FloatArray`); give the accompaniment's sounds their own
   read (`samples[i] * SAMPLE_SCALE_INVERSE`, `1f / Short.MAX_VALUE`, the exact inverse of step 1's scale and what the
   web's `putVoiceChunk` divides by, so that every platform plays the same values) rather than converting a whole sound
   to floats per hit. Keep the mix loops' shape (one multiply more per sample).
4. `LateStart.kt` reads only `samples.size`: type change only.
5. `WebAudioOutput.kt`: `loadVoice(key, samples: ShortArray)` replaces the float one (no overload: the file is at 485
   of its 500 lines and plan 25 adds about eight), each character `(samples[i].toInt() and 0xFFFF).toChar()`; a backing
   sound passes its arrays as they are, a click `stream.samplesOf(sound, voice).toSoundSamples()` (copied once per
   voice) and a phrase hit `hit.samples.toSoundSamples()` (a few short sounds a phrase), which is the rounding the old
   function did inline. The file must stay at 500 lines or fewer after plan 25 too.
6. `CLAUDE.md` ("Accompaniment"): rendered sounds are stored in 16 bits, what the web already played, halving a long
   backing's memory; the measured figures of the table above, halved, as the reference.

Engine threading is unchanged; conversions happen where the sounds are rendered, on the engine's thread.

## Tests

- `AccompanimentRendererTest`: a rendered sound's `samples` equal the synthesizer's floats quantized (within one step
  of the float render times `Short.MAX_VALUE`), and its size in bytes is half the float size.
- `AccompanimentMixTest`, `ClickMixerTest`, `ReverbTest`, `LateStartTest`, `MetronomeStopTest`: updated to the new types,
  with a tolerance of one 16-bit step per sound mixed where they compare samples exactly; none may loosen a stop's ramp
  bound beyond that.
- Run `wasmJsBrowserTest` too: no web test builds a `RenderedSound` by hand (only `LateStartTest`, `ClickMixerTest`, and
  `AccompanimentMixTest` do), but the web output's copy changes.
