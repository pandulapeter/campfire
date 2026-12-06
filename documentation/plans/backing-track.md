<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: a backing track played from a song's grid

**Status:** not started; step 1 is a spike on the sound. Asked for in
[issue #15](https://github.com/pandulapeter/campfire/issues/15): a simple guitar playing a grid's chords in a boom-chuck
pattern, to practice leads over it or to take over the rhythm part. `ui/` is the `com.pandulapeter.campfire.presentation.ui`
package, in whichever `:presentation` module holds it, as in the root `CLAUDE.md`.

## Decisions

- **Only a grid plays.** A chord over a lyric says where it changes, not how long it lasts, and a backing that changes a
  bar early is worse than none. A `{start_of_grid}` says it bar by bar, so a grid is the only thing with a play button;
  nothing is ever guessed from the lyrics. The editor helps write one (step 6).
- **One clock with the metronome.** The backing is a layer of the metronome engine's session, not a second player: one
  sample-accurate clock, one audio output, one media session. Clicks and guitar are voices on it, so they cannot drift.
  - A grid started while the click plays comes in on beat one of the next bar (`update(fromNextBar = true)`).
  - The click started while a grid plays only unmutes the clicks on the running clock.
  - The click's play / stop toggles the clicks, a grid's toggles the backing; the engine stops when both are off. The
    media session's stop stops both.
  - One tempo and time signature, the song's with its existing overrides (setlist, library, the Tempo sheet). While a
    backing plays, the click follows the grid's stretch of the song (its `{tempo}` and `{time}`), not the page being
    read, so paging to the melody's tab changes nothing heard.
- **The lifecycle is the click's** (`ui/metronome`): a backing never outlives its screen, and the four rules that stop a
  click stop it too.
- **Synthesized, never MIDI or samples.** No platform-neutral MIDI synthesizer exists (the web has none; iOS would need a
  SoundFont). A plucked string (Karplus–Strong) is a few dozen lines of pure Kotlin, seeded and deterministic like
  `ClickSynthesizer`, needs no license or credit, and keeps the README's claim that every sound is synthesized in Kotlin.
- **Always a guitar**, whatever the player's instrument: boom-chuck is the guitar's part in the band. Voiced from the
  guitar's standard-tuning shapes (the song's `{define}`, then the player's pick, then the app's first, as `ui/chords`
  orders them), else a close voicing of the chord's tones. It sounds what the song sounds: transposition applied, and
  the capo raising the pitch unless Capo keeps the key is on (`ui/playing`).
- **The style is written in the file**, since it is part of the arrangement and should travel and sync like `{time}`:
  `{x_campfire_backing: <style>}` in the header (ChordPro leaves `x_` directives to applications; other apps ignore it).
  v1 styles:
  - `boom-chuck`: bass on 1 (and 3 in 4/4), chuck on the others; the bass alternates root and fifth bar by bar, a slash
    chord's bass note taking the root's place.
  - `waltz`: bass on 1, chuck on 2 and 3, alternating the same way.
  - `strum`: the grid's own strum row (`|S`, `GridStrums`), down, up, and muted strokes as written, over the bass.
  - No directive: `waltz` in 3/4 and 6/8, `strum` where the grid has a strum row, `boom-chuck` otherwise.
- **Per device, never in the file:** the backing's volume, and muting the bass or the chuck (the cheap answer to "I play
  the bass runs myself"). In the Metronome Playback section, so the tab and the Preferences' Metronome page show it.
- **A Features switch, "Backing track"**, removes the play buttons and the style field; it only hides. Performance mode
  keeps the play buttons (playing writes nothing) and hides the style field, as it hides the Tempo sheet.
- **Loops**: the grid in playing order (repeats, voltas, `%` and `%%` expanded), after a one-bar count-in of clicks even
  with the clicks off, until stopped. The bar being heard is lit in the grid.
- **Not in v1:** drums, fills and bass runs, swing, tempo ramps, other instruments, and playing lyric sections.

## Where it hooks in today

- Grids: `GridToken` (`:libs:chordpro`'s `model/ChordProLine.kt`) and the strum rows (`syntax/GridStrums.kt`);
  `ui/songLayout/GridBars.kt` (`:presentation:song-view`) already reads a line into `GridBar`s with beats, holds, and
  repeats, internal to the layout.
- The engine: `Metronome` / `MetronomePattern` (`:libs:metronome:api`), `ClickMixer` and `ClickSynthesizer`
  (`:libs:metronome:implementation`); the web output schedules each click on the `AudioContext` clock.
- What a click plays for: `ui/metronome/MetronomeContext.kt` (`:presentation:music`), tested; the song's click lives in
  its dock (`ui/screens/songDetails/dock`).
- The editor's Grid button and `GridEdits.kt` (`ui/screens/songEditor/toolbar`); About the song's form for the style.
- Feature switches: `UserPreferences` and `FeatureSwitches.kt`, with `isTunerEnabled` as the template.

## Steps

### 1. Spike: the sound

- A plucked-string voice and a damped chuck rendered on the desktop, then on the Galaxy S9's speaker, an iPhone's, and
  laptop speakers: how many harmonics a bass string needs on a phone (the tuner's `ToneSynthesizer` met the same
  problem), and how long a voice rings before it is cut.
- The web output: each hit rendered to a buffer and scheduled on the `AudioContext` like a click; check a 2 s buffer per
  hit at 240 bpm stays inside the 100 ms lookahead's budget.
- CPU on the S9 and in a wasm tab with the screen off (the output must not underrun).

The spike ends in a note added here: the voice's parameters, render cost, and the speakers it was judged on.

### 2. The playing order (`:libs:chordpro`, `explicitApi`)

- `ChordProGridPlayback`: a grid run into the bars in the order they are heard, each a list of (chord, beats), with
  repeats, voltas, `%`, `%%`, multi-chord cells (`C~G`), and holds; a strum row's strokes attached to the bars above.
  `GridBars` in song-view moves onto it where it can, so the drawing and the playing never disagree.
- The header reads `{x_campfire_backing}` (the parser is total: an unknown style is no style).
- Tests: every bar-line kind, nested voltas, a grid with no chords (nothing to play), a 3/4 grid, a strum row.

### 3. The engine (`:libs:metronome`)

- `MetronomePattern` gains an `accompaniment`: bars of hits (tick offset, notes as MIDI numbers, kind, level), looped,
  plus whether the clicks sound. The API stays app-agnostic: no chord, grid, or style reaches it.
- `PluckSynthesizer` (step 1's voice), seeded, with a golden checksum test as `ClickSynthesizer` has; the mixer gives the
  same samples however the stream is chunked. `canSound` / `hasUnmutedBeat` count the accompaniment, so a backing with
  the clicks muted is not stopped as silence.
- `beats` carries the accompaniment's bar index, for the lit bar.
- Tests on virtual time: starting a backing mid-click lands on the next bar, toggling either layer leaves the other
  untouched, a tempo change applies from the next beat to both.

### 4. The arranger (`:presentation:music`, `ui/backing`, pure)

- Playing order + style + time signature + voicings + transposition and capo → the accompaniment.
- Tests: boom-chuck in 2/4 and 4/4, waltz, a strum row, root–fifth alternation, a slash chord's bass, a chord with no
  guitar shape, a capo with and without Capo keeps the key.

### 5. The controller (`:presentation:state` and `ui/metronome`)

- Backing state beside the click's in `MetronomeContext`: which grid, whether the clicks sound; the four stop rules;
  following the grid's stretch while it plays.
- The preferences (volume, the two mutes) and the Features switch; breadcrumbs for start, stop, and why it stopped
  (kinds only).

### 6. The UI

- A play / stop button on each grid with chords, in the song view (song details and the editor's preview, never the
  PDF); starting one stops another. The heard bar lit, animated.
- A key to toggle the backing of the first grid on the page, declared in the `KeyShortcut` table, so a pedal or keyboard
  reaches it (pedal-only reading).
- About the song: a Backing field (Automatic, Boom-chuck, Waltz, Strum pattern) writing the directive.
- The editor's Grid menu: **Chart from chords**, the section at the caret as a grid of one bar per chord change, for the
  user to correct. Derived from the song's own chords, not invented, so it keeps the Shortcuts' "scaffolding, not music"
  rule.
- Strings in every language; the root `CLAUDE.md`'s product rules gain a line, the packages their `CLAUDE.md`s.
- A UI test (`tools/screenshots`): a grid's play button starts the engine with the expected accompaniment and lights a
  bar; the Features switch takes it away.

### 7. Later, if asked

- Drums: a light synthesized kit (kick, snare or brushes on 2 and 4, hi-hat), same synthesizer, its own mute.
- A bass-only voice, swing, and a tempo ramp for practice.
