<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: backing tracks

**Status:** the first slice is built: the chord and scale sheets play their notes as one-shot phrases on the metronome
engine, in the voice of the player's instrument; the engine is done (step 3): a pattern carries a looped
accompaniment beside its clicks, with drum and pad voices and a shared reverb, its voices' values unjudged by ear; and
the format is read and written, a grid run in playing order (step 2, but the summary's style names). Next: the arranger
(step 4) with the built-in styles beside it (step 5), the controller (step 6), then the groovebox (steps 7 and 8)
before the backing in a song (step 9): the groovebox is where the voices and styles are heard and tuned while they
loop, so step 1's listening happens there. No release ships until the feature is whole. Asked for in
[issue #15](https://github.com/pandulapeter/campfire/issues/15) (a boom-chuck guitar to practice bluegrass leads over),
planned wider: any style, from a strummed guitar to a worship pad over drums. `ui/` is the
`com.pandulapeter.campfire.presentation.ui` package, in whichever `:presentation` module holds it, as in the root
`CLAUDE.md`.

## Decisions

### What plays

- **Only a grid plays.** A chord over a lyric says where it changes, not how long it lasts, and a backing that changes a
  bar early is worse than none. A `{start_of_grid}` says it bar by bar, so the grid is the one source of the chords;
  nothing is ever guessed from the lyrics. The editor and the Backing screen help write one.
- **Chords change inside a bar too**, on any beat or half a beat (a grid's cell is a beat, `C~G` halves it;
  `ChordProGridPlayback` already gives a bar as its chords with their beats). A pattern is written per bar, never per
  chord, and the arranger fits it to the changes:
  - A struck step (a hit, an accent, or a role) plays the chord sounding at its start.
  - A hold (`-`) or a held chord (`~`) ends at a change, and the new chord is struck on the change itself, even between
    steps, so a pad or a held bass never sounds the old chord over the new one.
  - A change between two struck steps is heard from the next of them on the tracks that only strike (a strum, a drum);
    the style's subdivision decides how tight it follows, as a player's would.
- **A style is data, never code.** A style is a few **tracks**, each an instrument playing a **pattern** of steps per
  bar. A melodic pattern names chord roles (root, third, fifth, seventh, octave, the whole chord, the chord held), which
  the arranger turns into notes for whatever chord the grid names; a drum pattern names hits. Boom-chuck, a waltz, a rock
  beat, a ballad, and a worship pad are the same mechanism with different data, and the built-in styles are written in
  the same format a user writes, so customizing adds no second path.
- **Synthesized, never MIDI or samples.** No platform-neutral MIDI synthesizer exists (the web has none; iOS would need a
  SoundFont), and samples bring a download, a license, and a size. Pure Kotlin voices, seeded and deterministic like
  `ClickSynthesizer`, keep the README's claim that every sound is synthesized in Kotlin. v1 voices:
  - **Guitar**: a plucked string (Karplus–Strong), strummed across a real guitar voicing.
  - **Bass**: a filtered pluck.
  - **Pad**: detuned oscillators, a slow attack, a low-pass filter.
  - **Drums**: kick, snare, closed and open hi-hat, rim, and clap, synthesized; a drum machine, not a played kit.
  - One shared **reverb** (Freeverb-style) on the mix; a pad without one sounds cheap.
  - What synthesis does badly (acoustic piano, strings, a played drum kit) is never offered.
- **It must not sound mechanical**: chords move to the nearest inversion at each change (voice leading), and every hit
  gets a small seeded variation in time and loudness (humanizing), the same every run so tests can checksum it.
- **One clock with the metronome.** The backing is a layer of the metronome engine's session, not a second player: one
  sample-accurate clock, one audio output, one media session. Clicks and instruments are voices on it, so they cannot
  drift.
  - A backing started while the click plays comes in on beat one of the next bar (`update(fromNextBar = true)`).
  - The click started while a backing plays only unmutes the clicks on the running clock.
  - Each control toggles its own layer; the engine stops when both are off. The media session's stop stops both.
  - One tempo and time signature: the song's with its existing overrides (setlist, library, the Tempo sheet). While a
    backing plays, the click follows the grid's stretch of the song (its `{tempo}` and `{time}`), not the page being
    read, so paging to the melody's tab changes nothing heard.
- **Loops**: the grid in playing order (repeats, voltas, `%`, and `%%` expanded) after a one-bar count-in of clicks, even
  with the clicks off, until stopped. The bar being heard is lit. The count-in is the engine's (`Accompaniment.countInBars`,
  bars of clicks from bar zero of the count that sound whatever `isClickSounding` says): only the running clock can sound
  the clicks for exactly one bar and then stop them, which the arranger, handing over one pattern, cannot. The controller
  asks for one bar when the backing starts from silence, none when it joins a playing click (whose bar is the count-in).
- **It sounds what the song sounds**: transposition applied, and the capo raising the pitch unless Capo keeps the key is
  on (`ui/playing`). Guitar tracks are voiced from the guitar's standard-tuning shapes (the song's `{define}`, then the
  player's pick, then the app's first, as `ui/chords` orders them), else a close voicing of the chord's tones; the
  player's own instrument never changes the backing.

### Where it is stored: ChordPro, always

- **Everything that describes the music is in the song file**, so it travels, syncs, exports, and goes into a shared
  link with the song, like `{time}`. Nothing of it is a preference.
- **ChordPro first, Campfire's additions last.** Whatever ChordPro already says is said its way: the chords are a
  standard `{start_of_grid}` (bars, beats, `C~G` halves, repeats, voltas, `%`, and the `|S` strum row), the tempo,
  time signature, and key are `{tempo}`, `{time}`, and `{key}`, and the title is `{title}`. Only what ChordPro has no
  word for, the style, is Campfire's, in the `x_` namespace ChordPro leaves to applications. So a backing's song opens
  in any ChordPro app as a song with a grid, losing only the style, and a song written for another app plays here once
  a style is named.
- **The groovebox has no format of its own**: its whole state is such a ChordPro text (the header, one grid, and the
  style), read and written by `:libs:chordpro`, so built first and alone it still makes nothing a song cannot hold.
- **A style used as it ships is named**: `{x_campfire_backing: <id>}` in the header. Built-in ids are stored values:
  never renamed.
- **A style of the song's own is an environment** in the file, and the directive then names it:

  ```
  {x_campfire_backing: Driving rock}
  {start_of_x_campfire_backing: name="Driving rock"}
  kick:   x . . . x . x .
  snare:  . . x . . . x .
  hat:    x x x x x x x x
  bass:   R . . R 5 . R .
  guitar: . . X . . . X .
  pad:    ~
  {end_of_x_campfire_backing}
  ```

  One line per track: its name (the instrument, or `name instrument` where two tracks share one), then the steps of a
  bar, `|` between the bars of a longer pattern. The exact tokens (`.` rest, `x` / `X` hit / accent, `R 3 5 7 8` chord
  roles, `-` hold, `~` the chord held for the bar, `strum` to follow the grid's own `|S` row) are fixed in step 2 with
  their tests; the shape is what this plan decides. Room is left for a part (`part="chorus"`) and a fill, which are not
  v1.
- ChordPro leaves `x_` directives and environments to applications. Campfire draws neither in the song view or the PDF
  (it is the player's data, like `{define}`'s numbers); the editor shows it as text, highlighted.
- **Reusing a style copies it.** Picking a custom style for a song writes its environment into that song, so a song never
  depends on another file to sound right, and a shared song plays the same on another device. The styles offered are the
  built-ins and every distinct style environment found in the library (read with the song summaries), each named with the
  song it came from.
- **Per device, never in the file:** volume per instrument kind and mutes (the cheap answer to "I play the bass part
  myself"), in a Backing section beside the metronome's Playback section, on the tab and in the Preferences.

### Where it is played: embedded, and a screen of its own

Like the metronome: a full version inside song details that uses the song's settings, and a main screen where people do
whatever they like.

- **In a song** (song details and the editor's preview, never the PDF): a play / stop on each grid with chords, playing
  the song's style (automatic where the song names none: a waltz in 3/4 and 6/8, the strum row where the grid has one, a
  plain strum otherwise); starting one stops another. A key toggles the backing of the first grid on the page, declared
  in the `KeyShortcut` table, so a pedal reaches it. Its mixer is the dock's tempo chip's sheet, one more section.
  Nothing here edits the style: **Edit backing** opens the Backing screen on the song.
- **The Backing screen is a groovebox** (`:presentation:feature-backing`, a main screen beside the Metronome): the
  style is built and heard on one surface, while it loops, rather than picked from a list and edited as text.
  - **The step grid**: a row per track (its instrument, mute, solo, and volume at its head) and a cell per step; a tap
    cycles a cell (rest, hit, accent; on a melodic track the chord role), and the playhead lights the step being heard.
    Tracks are added, removed, and given an instrument; a pattern is one or two bars.
  - **The chord lane** under it: the progression, a bar per cell (tap to pick its chord, add, remove, repeat); a bar
    splits into beats (and a beat into halves) for a change inside it, each part its own chord. The pattern plays over
    it, the arranger voicing each role for the chord sounding at that step.
  - **Edits are heard while it plays**: every change reaches the engine as an update from the next bar
    (`update(fromNextBar = true)`), so the loop never stops or skips; a mute or solo is heard from the next beat.
  - **A style is a starting point**: picking a built-in or a library style loads a copy onto the grid (a groovebox's
    kit), never a link to it.
  - The tempo, time signature, and key, play / stop, and the click around the grid; within the pinned-height budget at
    360 × 640 dp, the grid scrolling under them.
  - **The file stays the truth**: the step grid edits the style's text (`withStyle`) and the chord lane edits the
    grid's (a grid writer in `:libs:chordpro`, keeping lines as written, as `withStyle` does), and both are read back
    by the readers the song view plays from, so the groovebox and a song can never disagree. The chord lane offers
    only what a grid can say. Its working state is that ChordPro text (a header, a grid, and the style's environment),
    kept on the device like the editor's draft, so it survives a restart and is never synced until saved; Save as song
    adds a `{title}` and nothing else. Mute and solo are the session's, never written; the per-device mixer is the one
    in a song.
  - Opened from the main menu, it starts from its last state and writes nothing; **Save as song** makes a song of it
    (asking for a title), which then opens in song details.
  - Opened on a song (Edit backing), it edits that song's backing only: **Save** writes the grid and the style back into
    the file, and leaving with changes asks save / discard / cancel, as the editor does. Nothing but Save writes.
  - A song with several grids picks which one it edits.
- **Customizing a pattern** is the groovebox's step grid; the style's text in the editor stays possible (the format is
  meant to be written by hand), but it is no longer the way in.

### Switches and the rest

- **A Features switch, "Backing tracks"**, on by default, removes the Backing screen, the play buttons, Edit backing,
  and the mixer; it only hides. It is no gate for unfinished work: no release ships until the feature is whole, so it
  is on from the first commit that adds the screen. With every main screen off, Settings is the root as today (`ui/navigation`).
- Performance mode keeps the play buttons (playing writes nothing) and hides Edit backing and Save.
- **The backing's lifecycle is the click's** (`ui/metronome`): it never outlives the screen it was started on; the
  Backing screen is a third screen allowed to play.
- **Not in v1:** further instruments, parts and fills by section (a groovebox's pattern slots and chaining, which the
  format's `part` leaves room for), swing, and tempo ramps. An electric piano (FM) is built already, as the keyboard's
  voice in the sheets (step 1).

## Where it hooks in today

- Grids: `GridToken` (`:libs:chordpro`'s `model/ChordProLine.kt`) and the strum rows (`syntax/GridStrums.kt`);
  `ui/songLayout/GridBars.kt` (`:presentation:song-view`) already reads a line into `GridBar`s with beats, holds, and
  repeats, internal to the layout.
- Delegated environments (`abc`, `ly`, `svg`) as `ChordProLine.Verbatim` runs: the model for the backing environment.
- The engine: `Metronome` / `MetronomePattern` (`:libs:metronome:api`), `ClickMixer` and `ClickSynthesizer`
  (`:libs:metronome:implementation`); the web output schedules each sound on the `AudioContext` clock.
- **The hit and its voices**: `InstrumentHit` (MIDI notes struck together, how long they ring in milliseconds, a level,
  an `InstrumentVoice`), placed in time apart from it (`PhraseHit`, milliseconds from a phrase's start). The plucked
  string is `PluckSynthesizer`, its sound a `PluckVoice` of parameters (guitar, ukulele, mandolin, banjo, bass,
  pizzicato; a course's second string, body modes), the electric piano `FmSynthesizer` (`FmVoice`), the held tone
  `ToneSynthesizer`; `InstrumentSynthesizer` maps a voice to one. `ClickMixer.addHit` mixes a rendered hit at a frame and `fadeOutHits` ends them without a cut.
- **One-shot playback and heard events**: `Metronome.play(hits, referencePitch, cueLeadMillis)` / `stopPhrase`, a layer
  of whichever session is open (a playing click's, or one opened as a preview's). The stream reports each hit it hands
  the output (`HitEvent`) and the beats' release loop releases it when heard, as `PhrasePlayback.Playing.cuedHit`, a
  cue lead early; the lit bar is meant to come back the same way.
- **The player**: `ui/phrase/PhrasePlayer` (`:presentation:music`), the scale and chord sheets' one controller (stop,
  lifecycle, refusal, breadcrumbs); `ui/chords/ChordPhrase.kt` and `ui/scales/ScaleTones.kt` build their phrases.
- **Shape to notes**: `ChordVoicing.soundingNotes(tuning, capo)` (`:libs:chordpro`), strings in strum order, muted ones
  left out, the capo raising every string, keys low to high.
- What a click plays for: `ui/metronome/MetronomeContext.kt` (`:presentation:music`), tested; the song's click lives in
  its dock (`ui/screens/songDetails/dock`); the Metronome tab is `:presentation:feature-metronome`, the template for the
  Backing screen's place in the navigation.
- The editor's Grid button and `GridEdits.kt` (`ui/screens/songEditor/toolbar`); its draft (`ui/state/editor`), the
  template for the Backing screen's.
- Feature switches: `UserPreferences` and `FeatureSwitches.kt`, with `isTunerEnabled` as the template.

## Steps

### 1. Spike: the sound and the format

**Done:** the guitar voice, as the chord and scale sheets play it, `PluckVoice.GUITAR`: brightness 0.6 (the
excitation's one-pole low-pass), pick position 0.13, the fundamental's ring 3 s to −60 dB, a damping release of 80 ms,
one string's peak 0.5 shared by the square root of a hit's string count. Renders a six-string strum of 2.5 s in a few
milliseconds on the desktop. On phone speakers: a Karplus–Strong low string keeps its partials over 300 Hz for long
(the loop's average takes the top off slowly on a long string, and a test checks a low E's), so no added harmonics were
needed; that is reasoning and a test, still to be judged by ear on the S9 and an iPhone. The spike starts from it.

**Also done:** the sheets play in the player's instrument's voice, so more voices exist (`PluckVoice`'s companion and
`FmVoice`, golden checksums each): the **bass** (`PluckVoice.BASS`: brightness 0.45, pick position 0.2, ring 5 s,
release 120 ms, a 2 ms attack, peak 0.55; a low E1 keeps partials over 300 Hz, tested), the ukulele (nylon: 0.3, 0.22,
1.5 s, a 4 ms attack), the mandolin (0.85, 0.09, 1.1 s, unison courses 4 cents and 4 ms apart), the banjo (0.95, 0.05,
1.2 s, a drumhead of two struck modes, 330 and 525 Hz, 0.12 and 0.08 s), the violin's pizzicato (0.3, 0.3, 0.6 s, a
450 Hz body knock), and the twelve-string as the guitar with its courses (octaves, 6 cents and 7 ms apart). The
**electric piano** is FM: a body pair at the note's ratio, its index 1.8 falling to 0.35 over 0.3 s, and a tine pair
of ratio 14, index 2.5 gone in 25 ms, a ring of 3 s at middle C scaled by the square root of the frequency. A held
tone (the tuner's reference tone's harmonics) plays an instrument the app knows no sound of. A 2.5 s six-note hit
renders in 1–6 ms on the desktop.

**Also done, with step 3:** the backing's own voices and its room, every value picked by reasoning and **unjudged by
ear** (the listening below decides them), each with a golden checksum:

- **Pad** (`PadSynthesizer`): every note three PolyBLEP sawtooths at −8, 0, and +8 cents, seeded starting phases, one
  cookbook low-pass at 1.8 kHz (Q 0.707), a linear 0.3 s attack and 0.8 s release, 0.5 a note shared by the square root
  of the notes.
- **Drums** (`DrumSynthesizer`, General MIDI keys in one `DRUMS` voice): a kick of a sine falling 150 → 50 Hz (30 ms)
  dying over 0.15 s with a 2 ms click, peak 0.8; a snare of 185 and 330 Hz (50 ms) under differenced noise (80 ms),
  0.65; closed and open hats of the analog machines' six squares (205.3–800 Hz) and noise twice differenced, dying over
  20 ms and 0.2 s, 0.4; a rim of 1,700 and 480 Hz (10 ms), 0.5; a clap of noise band-passed at 1.2 kHz in three bursts
  10 ms apart and a 0.1 s tail, 0.6. Each drum is scaled to its peak. A closed hat cuts an open one struck before it
  over 5 ms, whole hits, so the arranger keeps each drum a hit of its own (a style's tracks already are).
- **Reverb** (`Reverb`): Freeverb's mono half at room size 0.6 and damping 0.5, wet ×3, the tail cut at 1.5 s with a
  0.25 s fade. Sends: pad 0.45, electric piano 0.3, plucked strings 0.25 (banjo 0.2), held tone 0.2, drums 0.15, bass
  0.05; phrases play dry. It is applied per hit, not on the mix: a linear, time-invariant reverb of a sum is the sum of
  the reverbs (tested), so each distinct hit is rendered once with its tail and replayed every time round the loop, the
  stream stays the same however it is chunked, and the web plays the same room with no mixing of its own.
- **Render cost** (the desktop, a warm JVM, 48 kHz; a dense four-track bar at 200 bpm: drums on every sixteenth with
  kick, snare, clap, and rim, eighth-note bass, eighth-note five-string strums, and a four-note pad held for the bar):
  dry, the six drums together 3–5 ms (14 ms cold), a bass note 0.1–0.3 ms, a strum 0.15–0.5 ms, the 1.2 s pad 1.1–1.4
  ms (9 ms cold); the reverb about 1 ms a hit (1–2 ms for the 1.5 s tail plus the hit). The whole loop, ten distinct
  sounds, renders in 16–18 ms (26 ms cold) before it starts; playing it mixes in 0.6–1.0 ms a second of audio. The S9 and
  a wasm tab are still to be measured (below), where the loop's rendering at start, not the mixing, is the cost to watch.

- The four voices and the reverb rendered on the desktop, then on the Galaxy S9's speaker, an iPhone's, and laptop
  speakers: how many harmonics a bass needs on a phone (the tuner's `ToneSynthesizer` met the same problem), how long a
  voice rings, how the pad and the reverb sound at phone volume.
- The web output: built (step 3) as each distinct sound copied to a buffer once per session and each hit scheduled on
  the `AudioContext` like a click, a pad's long notes included, a beat's hits as the beat is scheduled (up to a beat past
  the 100 ms lookahead); still to be heard in a tab, the first copy of a long pad's buffer timed among them.
- CPU with every track playing at 200 bpm, on the S9 and in a wasm tab with the screen off (no underrun).
- The format in other apps: what the ChordPro reference implementation and the apps Campfire imports from do with an
  unknown `x_` environment (skip it, or print it as text); if one prints it, note it here.

The spike ends in a note added here: the voices' parameters, render cost, the speakers they were judged on, and the
format verdict. The listening is done on the groovebox (step 7), where a voice or a style is heard while it loops; the
format verdict needs no app of Campfire's and can come any time.

### 2. The format (`:libs:chordpro`, `explicitApi`)

**Done, but the summary's style names:** `backing/` reads and writes the format (`ChordProBacking`; the tokens, ids,
and rules are in its `CLAUDE.md`): `.` rest, `x` / `X` hit / accent (a drum's hit, else the whole chord struck),
`R 3 5 7 8` the chord's root, third, fifth, seventh, and octave, `-` the step before held through, `~` the whole chord
held to the next sounding step or the bar's end, `|` between bars, `strum` the grid's strum row. Instruments: `kick`,
`snare`, `hat`, `openhat`, `rim`, `clap`, `bass`, `guitar`, `pad`. The environment is delegated and the parser leaves
it out of the song, so the song view and the PDF needed no change. The writer edits the text (`withStyle`,
`withStyleName`): a track line still reading as its track is kept as written. `grid/` holds `ChordProGridBars`, the
written bars the song view's `GridBars` now draws from, and `ChordProGridPlayback` on the same bars (its playing-order
rulings, trailing `x3` counts among them, are in `grid/CLAUDE.md`). Deferred: the style names in the song summary, with
the picker (step 8); `part` and fills keep the room the format leaves them.

- The style model and its reader: the environment, the directive, the tokens, two-bar patterns; total, as the parser is
  (an unreadable step is a rest, an unknown instrument a muted track). And its writer, for the Backing screen's Save,
  which round-trips a style read from a file byte for byte when unchanged.
- `ChordProGridPlayback`: a grid run into the bars in the order they are heard, each a list of (chord, beats), with
  repeats, voltas, `%`, `%%`, multi-chord cells (`C~G`), and holds, a strum row's strokes attached to the bars above.
  `GridBars` in song-view moves onto it where it can, so drawing and playing never disagree.
- The summary reads the style names a song defines (for the picker).
- Tests: every token, every bar-line kind, nested voltas, a grid with no chords (nothing to play), a 3/4 grid, a strum
  row, writer round trips.

### 3. The engine (`:libs:metronome`)

**Done:** the hit type (`InstrumentHit`, with a course's second strings), the pluck voices (the bass among them) and the
electric piano, one-shot phrases mixed on the click's clock with a fade for a stop, hits reported as heard, and a
phrase that stops as its last hit is heard while the engine keeps it sounding until it has rung out.

**Also done:** the accompaniment, built on them.

- `MetronomePattern` has an `accompaniment` (`Accompaniment`: `AccompanimentTrack`s of `AccompanimentHit`s, each an
  `InstrumentHit` at a tick, `TICKS_PER_BEAT` = 480 a click, wrapped into the loop; a level per track; `bars`; the
  reference pitch; `countInBars`) and `isClickSounding`. Nothing of a chord, a grid, or a style reaches it; a hit's
  duration stays in milliseconds, set by the arranger for the tempo. The loop's bars are counted with the click's, from
  bar zero of a start or an update from the next bar, so a backing joining a playing click comes in on the next bar's
  beat one, and an update from the next beat (a mixer change, a tempo step, the clicks toggled) keeps its place.
- The sequencer hands a beat's hits out with its click, in that beat's tempo, so a tempo change reaches both on the same
  beat. An accompaniment left out of an update from the next beat fades at once (its layer switched off); one left out
  from the next bar plays to the bar line and fades there; muting the clicks touches no hit. The stop under a phrase
  fades it with the clicks. `canSound` / `hasUnmutedBeat` count the accompaniment; `MetronomeBeat.accompanimentBar` is
  the loop's bar (null in the count-in), for the lit bar.
- Each distinct hit is rendered once on the engine's thread (its level a gain), its reverb included, and kept while the
  loops after it use it. The drums, the pad, and the reverb are in step 1's note, with the render cost.
- Tests: golden checksums for the new voices and the reverb, the reverb's linearity, the same samples however a dense
  backing is chunked, the hi-hat's cut, a backing's fade from a later frame; on virtual time, a backing started mid-click
  lands on the next bar, each layer toggles without the other, a tempo change reaches both from the next beat, a loop
  wraps without a gap or a doubled hit, the count-in sounds with the clicks off, and the beats carry the loop's bar.
- Left for the controller (step 6): stopping the engine once both layers are off (the engine stops only when asked).

### 4. The arranger (`:presentation:music`, `ui/backing`, pure)

- Playing order + style + time signature + voicings + transposition and capo → the accompaniment; voice leading and
  humanizing here. A guitar track's notes come from `ChordVoicing.soundingNotes`, as the chord sheet's do.
- Chord changes inside a bar, as "What plays" rules them: a step takes the chord sounding at its start, a hold or a
  held chord ends at a change and the new chord is struck on it.
- Tests: each role on major, minor, seventh, and slash chords, a pattern longer than the grid, voice leading across a
  progression, two and four chords in a bar, a change on a half beat between steps (held tracks follow it, struck ones
  from the next step), a capo with and without Capo keeps the key, the same input giving the same hits.

### 5. The built-in styles

- Written in the format as files in `composeResources/files`, read by the same reader: boom-chuck, waltz, strum, folk,
  pop, rock, ballad, and worship pad. Each judged by ear on the spike's speakers; a test reads every one without a
  problem.

### 6. The controller (`:presentation:state` and `ui/metronome`)

- Backing state beside the click's in `MetronomeContext`: which grid or which screen, whether the clicks sound, the four
  stop rules, following the grid's stretch while it plays. Built with the Backing screen as the first place that plays,
  but for both: the song's grid (step 9) is one more source of the same ChordPro, not a second path.
- The per-device mixer preferences and the Features switch (on by default); breadcrumbs for start, stop, why it
  stopped, and which style kind (built-in or custom, never a name).

### 7. The Backing screen: the groovebox, played

The first place a backing is heard, and the test bench for the voices and the styles: step 1's listening and step 5's
judging happen here, on the S9, an iPhone, and laptop speakers, while it loops.

- `:presentation:feature-backing`, its navigation entry and icon (a main screen beside the Metronome), and its draft:
  the ChordPro text of "Where it is stored", kept on the device, starting from a built-in style over a short grid.
- The step grid with the playhead, track add / remove / instrument / mute / solo / volume; the chord lane, a bar per
  cell, split into beats and halves; the tempo, time signature, and key; play / stop and the click. Every edit goes
  through `:libs:chordpro`'s writers into the draft's text and reaches the engine from the next bar (a mute or solo
  from the next beat).
- A grid writer in `:libs:chordpro` (`grid/`, `explicitApi`): the chord lane's edits (a bar's chords and beats, add,
  remove, repeat) written as a standard `{start_of_grid}`, a grid read from a file round-tripping byte for byte when
  unchanged, and a grid written by it read back the same by `ChordProGridBars` and `ChordProGridPlayback`. Tests as
  step 2's.
- The style picker: the built-ins, loading a copy. Within the pinned-height budget at 360 × 640 dp.
- Strings in every language; the root `CLAUDE.md`'s product rules gain the screen's line, the packages their
  `CLAUDE.md`s.
- A UI test: the screen plays its draft and lights the step; an edit reaches the engine from the next bar; the Features
  switch takes the screen away.

### 8. The groovebox, saved

- **Save as song** (asking for a title, adding `{title}` to the draft's text), opening it in song details. **Edit
  backing** on a song (from its menu until step 9 gives it a place in the dock): the song's grid and style loaded,
  **Save** writing them back, the unsaved-changes question on leaving, a song with several grids picking one.
- The summary reads the style names a song defines, for the picker, which offers the library's styles beside the
  built-ins (deferred from step 2).
- The editor: the backing environment in the Shortcuts' Grid menu (a built-in's text to start from) and the directives
  reference; **Chart from chords**, the section at the caret as a grid of one bar per chord change for the user to
  correct (derived from the song's own chords, so it keeps the Shortcuts' "scaffolding, not music" rule).
- UI tests: Save as song writes a file the song view plays the same; Edit backing and Discard leave the file unchanged.

### 9. In a song

- The grid's play button, the lit bar (animated), the key, the dock sheet's mixer section, Edit backing in the dock.
- A UI test (`tools/screenshots`): a grid's play button starts the engine with the expected accompaniment and lights a
  bar; the Features switch takes it away.

### 10. Later, if asked

- More drum sounds, parts and fills by section (pattern slots and chaining on the groovebox), swing, a tempo ramp for
  practice. (The electric piano is built.)

## Estimate

In agent time, calibrated on steps 2 and 3 (about 26 and 19 minutes, pure library code with tests); UI steps cost more
(strings in every language, UI tests, the dock). The owner's listening (voices, reverb, and styles on the S9, an iPhone,
and laptop speakers) comes on top, on the groovebox once step 7 lands.

- **The groovebox playing** (steps 4 to 7), built-in styles only: 4 to 5.75 hours, about 3.5 to 5 hours by the clock
  with steps 4 and 5 run in parallel.
  - Step 4, the arranger (chord changes inside a bar included): 40 to 60 minutes. Step 5, the built-in styles: 15 to
    25 minutes. Step 6, the controller: 45 to 60 minutes. Step 7, the groovebox and the grid writer: 1.75 to 2.5
    hours. Fixes after the hand check: 30 to 60 minutes.
- **The groovebox saved** (step 8): 1 to 1.5 hours more.
- **In a song** (step 9): 1 to 1.5 hours more, the controller and the arranger already serving it.
