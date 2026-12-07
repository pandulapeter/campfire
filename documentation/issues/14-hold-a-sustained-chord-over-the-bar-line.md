<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Hold a sustained chord over the bar line while the next bar sustains the same chord

**Kind:** product (musical rule)  ·  **Severity:** low  ·  **Platforms:** all
**Files:** `presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingSounds.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingArranger.kt`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingArrangerTest.kt`,
`libs/metronome/api/src/commonMain/kotlin/com/pandulapeter/campfire/metronome/api/model/InstrumentHit.kt` (a constant),
`libs/metronome/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/metronome/implementation/InstrumentSynthesizer.kt`,
`libs/metronome/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/metronome/implementation/ClickStream.kt`
(option 1's fade), its test, `presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/CLAUDE.md`,
`libs/metronome/implementation/CLAUDE.md`; option 1 also `SoundSink.kt`, `ClickMixer.kt`, `MetronomeSequencer.kt`,
`WebAudioOutput.kt` and `WebAudioRamps.kt` (`libs/metronome/implementation`), and `documentation/plans/backing-track.md`
**Challenged:** amended — option 1 overturns a settled rule of `backing-track.md` ("What already rings is left to
ring"), so it is the owner's call on that rule, not a musical detail; its "same gain and damping" test would cut every
ringing hit on every fader move and tempo step, so it compares sound and beat only; it lives in the sinks (the mixer and
the web), not `ClickStream`; the merge's reach over decaying voices is raised.

**Decided (owner, 2026-12-07):** the held chord is held across ONE bar line (two bars at most), then struck again: the
option with no engine change. Ignore every part of this plan that changes `:libs:metronome` (the sinks' fade of a hit
the new loop does not repeat, `InstrumentHit.LONGEST_HELD_MILLIS`) and the change to `backing-track.md`'s "what already
rings is left to ring", which stays the rule. Only held voices merge (pad, tone), never a guitar's `~`. Where two bars
at the tempo outlast the voice's 16 s hold, the chord is struck at the bar line as today.

## Problem

`stepSoundsOf` (`BackingSounds.kt`) ends every sound at its bar's end, so a `~` struck again on the next bar's first
step restarts the pad's attack: `pad: ~` (pop, ballad, worship pad) swells at every bar line of a held chord. A probe
of `arrangeBacking` at `2aed926c9`, `pad: ~` over `| G | G | C |` at 120 bpm: G at ticks 0 and 1920 (two hits of
~2 s), C at 3840; after the fix, G once at 0 for ~4 s, C at 3840.

## The engine's limits

- **The hold cap.** `AccompanimentRenderer.holdMillisOf` renders a pad for at most
  `InstrumentSynthesizer.longestRingMillisOf(PAD)` (`LONGEST_HELD_MILLIS = 16_000`); `RenderedSound.dampFrameOf` returns
  null for a longer duration, so the pad plays its 16 s and its release, then silence. At 40 bpm, `| G | G | G | C |`
  today is three G hits of ~6 s; merged whole it would be 18 s, silent for its last 2 s. A merge must stop at the cap.
- **A ringing hit ignores the next loop.** `ClickStream` fades a sounding accompaniment only when the loop is taken
  away; an update bringing a new loop (an edit, a mute, a fader, a solo) starts the new hits and leaves those already
  sounding as they were. Today that lasts at most to the bar's end; a merged pad would keep sounding a chord edited
  away, or a muted pad, for up to 16 s.
- **Memory**: a pad sound is rendered as long as its longest hit, so a pad held four bars renders four times the
  samples (finding 06's estimates).

## Fix

Merge in `arrangeBacking`: a sound gets `isSustained` (from a `BackingStep.Sustain`); per track, a sustained sound
ending at its bar's end (1.0) is extended over the next loop bar's sustained sound starting at 0 with the same chord
name, which is dropped, while the merged length stays within `InstrumentHit.LONGEST_HELD_MILLIS` (a new
`:libs:metronome:api` constant, 16,000, that `InstrumentSynthesizer.LONGEST_HELD_MILLIS` becomes) at the loop's tempo;
past it the next bar strikes again. Never across the loop's last bar. `BackingTiming.hitOf` already takes an `end`
past 1.0.

**Decision, which voices:** `~` is written on pads in every built-in (`ballad`, `pop`, `worship-pad`), but a user's
style may hold a guitar or an electric piano. A plucked or FM voice is rendered only up to its own ring
(`longestRingMillisOf`), so a merged guitar `~` would be one strum decaying over two bars where today it is struck
again on each. (Recommended) merge only the held voices (`PAD`, `TONE`), whose sound does not die away; or every voice,
as a player letting a chord ring.

**Decision** (the owner's musical rule and its cost):

1. **Recommended: merge, and fade a ringing accompaniment hit the next loop does not continue.** This overturns a
   settled rule: `documentation/plans/backing-track.md` ("Edits are heard while it plays") says "What already rings is
   left to ring; a mute or solo goes the same way", and the module's `CLAUDE.md` says a loop's update leaves what sounds
   alone. Choosing it rewrites that line (a mute, a solo, or an edit reaches what rings from the next beat, by a 20 ms
   fade), and the owner chooses it as that rule's change, not only as the merge's cost.
   - **What counts as continued**: the new loop has a hit of the same sound starting in the same beat of the loop's
     latched place, nothing more. The same sound is the renderer's key (voice, notes, partners, reference pitch), not
     `RenderedSound.id`: a slower tempo that lengthens a key's longest hit past a whole second renders it again under a
     new id. Not "the same gain and damping": a hit's gain is its level times the track's
     (every fader step and every `BackingTrackMix` volume changes it), and a tempo step re-arranges the loop
     (`BackingTiming` turns ticks into milliseconds at the bpm, and the humanizing delay's bound is in milliseconds too,
     so a hit's damping and its offset inside the beat both move). Compared on those, a held tempo button or a dragged
     fader would cut every ringing guitar, pad, and room at every step. A continued hit keeps its old gain and damping
     until it is struck again, as today.
   - **Where**: `ClickStream` only hands hits on; what sounds is the sink's (`ClickMixer.playing`, the web's
     `metronome.backing`). A new `SoundSink` call, e.g. `fadeOutAccompanimentExcept(frame, kept)`, carries the new
     loop's (sound id, beat) pairs from the update's frame, `kept` worked out by the sequencer, which alone knows each
     ringing hit's beat in the latched place and how that place is wrapped into the new `bars`. A ringing hit struck in
     the loop's last bar and still sounding over its wrap counts against the new loop's last bar, not its first. The
     mixer's `PlayingSound` gains the sound id and the beat it was struck in; the web's hit the same, ramped down with
     finding 01's `rampDown` (01 goes first). A drum hit (no damping, its own tail) is never faded this way.
   - Lane E's files: carry it out after that lane's plans.
2. Merge, capped at two bars, no engine change: an edit or a mute reaches a held pad at most two bars late.
3. Keep it: a pad struck per bar, as written.

Docs: `ui/backing/CLAUDE.md`, "Changes inside a bar": "a held chord (`~`) reaching its bar's end goes on through the
next bar's held chord of the same name, up to the engine's longest held sound, never across the loop's end".
`libs/metronome/implementation/CLAUDE.md`: option 1's fade.

## Tests

`BackingArrangerTest`:

- `a held chord goes on over the bar line into the same chord held`: `pad: ~` over `| G | G | C |` has hits at
  `0, 3840`, the first lasting about two bars.
- `a held chord is struck again past the longest held sound`: `| G | G | G | C |` at 40 bpm has G at 0 and 3840 and C at
  5760 (12 s, then 6 s).
- `a held chord never goes on over the loop’s end`: `| G |`, `pad: ~`, one hit per loop.
- Rerun `voice leading moves each voice of a progression to the nearest inversion` and `two chords in a bar each sound
  for their half`, unaffected.

Option 1, in `MetronomeAccompanimentTest` (or `ClickMixerTest` for the mixer's part) on rendered samples:
`an update muting a held pad fades it from the update's frame`, `an update moving a fader leaves a held pad ringing`,
and `a tempo step leaves a held pad ringing` (the last two fail with the "same gain and damping" rule); and the web's
twin in finding 01's `WebAudioRampsTest`. `documentation/plans/backing-track.md`'s line on what rings, rewritten.
