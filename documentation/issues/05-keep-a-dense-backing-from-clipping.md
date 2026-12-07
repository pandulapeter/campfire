<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Keep a dense backing from clipping: a soft knee on the mix, the same curve on every platform

**Kind:** bug (sound)  ·  **Severity:** low  ·  **Platforms:** all
**Files:** `libs/metronome/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/metronome/implementation/ClickMixer.kt`,
a new `SoftClip.kt` beside it, `libs/metronome/implementation/src/wasmJsMain/kotlin/com/pandulapeter/campfire/metronome/implementation/WebAudioOutput.kt`
(`openContext`), `libs/metronome/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/metronome/implementation/ClickMixerTest.kt`,
`libs/metronome/implementation/CLAUDE.md`, `libs/metronome/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/metronome/implementation/MetronomeStopTest.kt`
**Challenged:** amended — the soft knee breaks `MetronomeStopTest`'s "under its ramp" bound (a concave curve keeps a
faded loud mix above the ramp times the unfaded one), so that test's bound moves through the curve; the click's own
sound does change (the accented beep peaks near 0.87); the knee's height is raised as a decision.

**Decided (default taken, not asked):** a soft knee above 0.8; the owner's listening may move it.

## Problem

`ClickMixer.render` hard-clips the sum:

```kotlin
output[index] = (mixBuffer[index].coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
```

Proven with a probe at `2aed926c9`: four bars modelled by hand on `rock.cho` (kick at the arranger's 0.8, accented
snare, hats, bass eighths, guitar strums of five or six strings accented on 1 and 3, no humanizing) plus a pad held
a bar, at 120 bpm and 48 kHz, with the accented click at volume 1, through `ClickStream.renderPcm`: **167 of 384,000
samples at ±32767 in 8 s**; 132 without the pad; 47 with no click; 23 with every track at volume 0.8. Short runs on the
accented downbeats, heard as crackle on the strongest beats. On the web nothing clips in the graph but the destination
does, the same way.

## Fix

- `SoftClip.of(x)`: identity up to a knee (recommended 0.8), then a smooth curve reaching ±1 only asymptotically
  (e.g. `knee + (1 - knee) * tanh((|x| - knee) / (1 - knee))`, signed). Memoryless, so the mix stays the same however
  it is chunked; slope ≤ 1, so `MetronomeStopTest`'s largest-step check still holds. Its other check does not:
  `abs(faded[i]) <= abs(played[i]) * level + 1` compares `S(level·x)` with `level·S(x)`, and a curve that is concave
  above the knee has `S(level·x) > level·S(x)` wherever `x > knee` (x = 1.2, level 0.7: `S(0.84) ≈ 0.84` against
  `0.7 · S(1.2) ≈ 0.70`). Its backing (an accented click near 0.79, a three-note pad, kick and hat at level 1) is the
  kind of mix that passes 0.8. The fade is still a fade, applied before the knee as on the web (the master gain is before
  the shaper); the test's bound moves through the curve: `abs(faded[i]) <= 32767 · S(level · S⁻¹(abs(played[i]) /
  32767)) + 1` (`S⁻¹` by `atanh`, in the test or beside `SoftClip`). Applied in `render` in place of `coerceIn`, `tanh`
  only above the knee.
- The click's own sound changes, a little: an accented click peaks at `0.9 × envelope`, and the beep's 2 ms attack
  leaves its envelope at `exp(-0.002 / 0.06) ≈ 0.97`, a peak of about 0.87, shaped to about 0.867. No checksum is
  taken after the mixer (the goldens are the synthesizers', before it), so nothing is re-recorded; `ClickMixerTest`'s
  chunking and before-the-fade comparisons hold (memoryless, per sample).
- Web: a `WaveShaperNode` between the session's master gain and the destination, its `curve` the same function
  sampled at 4,097 points over [-2, 2] (`oversample = 'none'`), built in `openContext`. Same rule, one curve.

**Decision:** (recommended) the soft knee above; or fixed master headroom (e.g. the accompaniment layer at -3 dB), which
makes every backing quieter against the click and still clips a denser one; or a look-ahead limiter, cleaner but
stateful (chunking and the web need a twin), not worth it for crackle on a few peaks.

**Decision, the knee's height:** a knee shapes everything above it all the time it is there, not only the peaks that
clipped: a pad and its room sitting at 0.85 (the probe's mixes run near full scale: 23 samples still clip with every
track at 0.8) were clean and become gently saturated for as long as they are held (slope 0.79 at 0.9, 0.42 at 1.0).
That is far softer than today's hard clip, but it reaches samples today's clip never touched. (Recommended) 0.8 as
above, or 0.9, which leaves more of the mix clean and still never reaches full scale, with a harder bend on the peaks.
Count in the probe how many samples sit above each knee before choosing.

## Tests

In `ClickMixerTest`: `a dense backing under an accented click never reaches full scale` (the probe's loop, asserting no
sample at ±32767 and a peak above 0.8 so the test is dense enough to mean something); `a mix below the knee passes
unchanged`. The web curve is the same function's table: `the web's shaping curve is the mixer's soft clip` in
`commonTest` if the table is built in common code. `MetronomeStopTest`'s ramp bound through the curve, as above (it fails
as written once the knee is in).

Web: the shaper is the session's like the master gain (`closeContext` disconnects the master; the shaper is made in
`openContext` with it, or made once per context and left connected to the destination). Finding 01's tests set their
own `master` and so bypass it, which is fine for what they test.

`CLAUDE.md`, Engine: add "The mix passes a soft knee above 0.8 (the web a `WaveShaperNode` of the same curve), never
a hard clip."
