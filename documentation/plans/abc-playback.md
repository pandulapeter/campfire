<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: ABC tunes in the backing

**Status:** built on 2026-12-14 but for the roadmap entry's list: steps 1 to 5 and 7 (a tune's style chip and the
Visual pane's parts aside), and step 6 (the note lit by the beat, the page following its staff system). Written
against the code on 2026-12-09 (66f589c9c), after the backing's lyric sections sung over a grid and their `times`. A song's `{start_of_abc}` tune plays at its place in the
backing, as a grid does: the band on its chord symbols, and its notes on a melody voice of their own. `ui/` is the
`com.pandulapeter.campfire.presentation.ui` package, in whichever `:presentation` module holds it, as in the root
`CLAUDE.md`.

**Since written** (checked again against c8442c97b, 2026-12-10): the backing's tempo and meter per section (its meter
map), fills, and swing are built, so what this plan said waits for them applies from the start, and the decisions on
tempo and meter below are rewritten for it; Edit backing is now the song editor's Visual pane. A song's backing plays
once to the end of its last bar and stops (`Accompaniment.isPlayedOnce`), while the Backing screen loops. The engine
renders a sound keyed by its voice and notes only, a hit's level and length applied as it is mixed, an update's sounds
one at a time while the old loop plays on, kept in 16 bits. The melody is played on the engine's existing held `TONE`
voice first (below), not a new one. The plan for picking which sections From a song takes (issue 49) takes grids only.

## Feasibility: feasible, no blocker

- **The notes and their times exist, computed by the renderer already bundled.** abc2svg's core gives every note its
  MIDI pitch while it reads a tune (`note.midi`, which `campfire-abc-host.js` already moves for tablature), its time and
  length in ABC units (`s.time`, `s.dur`), its place in the text (`s.istart`), and its chord symbols (`s.a_gch`); it
  hands the whole model to a `user.get_abcmodel(tsfirst, voice_tb, …)` hook before drawing anything (checked in the
  bundled `abc2svg-1.js`), and draws nothing when the user object has no `img_out`.
- **The order a tune is heard in is abc2svg's own, from the same tag and license.** `util/sndgen.js` (LGPL-3.0-or-later,
  v1.23.7, 941 lines) is `ToAudio().add(first, voice_tb, cfmt)`, which marks the symbols with play times and the repeat
  and volta jumps (`ptim`, `pdur`, `rep_p`, `rep_s`, `P:` parts), and `abc2svg.play_next(po)`, which walks them in the
  order heard and calls `po.note_run(po, s, midi, time, duration)` per note, ties joined and grace notes placed. It
  touches no audio API, no DOM, and no timer unless asked to sleep or report (`po.tgen`, `po.onnote`, `po.onend`). It is
  not bundled today (the module CLAUDE.md: "not the playback and page modules"), and its build output `snd-1.js` is
  the wrong thing to bundle: it adds the Web Audio and Web MIDI players, a SoundFont parser, and `follow.js`, which
  assigns a global `user` at load and would throw in QuickJS and JavaScriptCore. So `tools/abc2svg/update.py` gains one
  output of its own, `sndgen-1.js`, from `util/sndgen.js` alone, built as every bundled file is (the license header, the
  tag's `jsmin.js`), the source unmodified. The author's permission for the App Store (`THIRD_PARTY_SOFTWARE.md`) names
  abc2svg, of which this is a file.
- **Every platform has the engine** (`AbcScriptEngine`: QuickJS on Android and the desktop, JavaScriptCore on iOS, the
  page's own on the web), so no platform plays less. A tune the engine refuses (too long, too many voices, a failed
  start) plays nothing, as a grid with no bar is no play.
- **The sound is the backing's own engine, never abc2svg's.** `sndgen-1.js` only turns the tune into a list of notes
  (pitch, start, length, in the order heard); abc2svg's Web Audio, Web MIDI, and SoundFont players are never bundled.
  The notes become hits on the metronome engine, so a tune is timed by sample count with the click and the band, on
  every platform alike, and mixed, muted, and stopped as every other track is.
- **The engine already plays arbitrary notes at arbitrary ticks**: an `AccompanimentHit` is an `InstrumentHit` (MIDI
  notes, a duration in milliseconds, a level, a voice) at a tick of `TICKS_PER_BEAT` = 480 a click,
  `Accompaniment.shortBars` already plays a bar of fewer beats (a pickup, a tune's last bar), and `Accompaniment.spans`
  switches tempo and meter at a play's first bar. A held voice exists (`InstrumentVoice.TONE`, a fundamental with three
  falling harmonics held for its hit's duration, the phrases' voice for an instrument the app has no voice for). A
  sound is rendered once per pitch, whatever the note lengths and the tempo (held voices up to 16 s), so a melody adds
  one small sound per pitch it uses. A melody is one more track.
- **What is not there**: `:libs:chordpro` reads no note lengths (`AbcBars` reads chord symbols and bar lines for the
  importer's grids, on purpose), and the drawn notation is a list of shapes with no link to the text
  (`NotationDrawing`); abc2svg's `anno_start` / `anno_stop` hooks give each drawn symbol's box with its `istart`, which
  is how abc2svg's own player lights notes, so a lit note is buildable.

## Decisions

### What plays

- **A tune is a play, like a grid**, at its place in the one heard order (`ChordProPlays.playsOf`): its bars in the
  order abc2svg plays them (repeats, voltas, and `P:` parts expanded), the band playing its chord symbols as a grid's
  bars, and its notes on the melody track. A tune with no chord symbol plays its melody over the drums alone where a
  chord sounds anywhere in the song, else alone, as a chordless grid does. A song whose only play is a chordless tune
  now plays (`backingLoopOf` returns a loop where any play sounds a chord *or a note*).
- **abc2svg is the one source of the tune's timing and pitch**, never a second reader in Kotlin: it already decides how
  the staff is drawn, and a native reader would disagree with it on the first tuplet, tie across a volta, grace note,
  or `L:` change. `:libs:chordpro` stays engine-free: it says where a tune stands and what it is called; the caller
  hands the plays the tune's heard bars (step 3).
- **What sounds is what the staff shows**: the notes moved by the staff's transposition (the file's `{transpose}`, the
  reader's sounding transposition, the key change the tune stands after, and its own `%%transpose`), added in the host
  as the tab fretting adds `tr_sco`, since abc2svg's `%%transpose` moves only what is drawn. The staff always sounds,
  and the band sounds by `backingPitchOf` (shapes plus capo); a test pins that the two agree for every capo case.
- **Every voice of the tune sounds** on the melody track, a percussion voice (`perc`, `percmap`) left out; chord
  symbols are read from the first voice holding any, as `AbcBars` reads them. A score of several parts is played whole
  whatever part is drawn (the part shown is the reader's view, not the music); its notes in a part not drawn are not
  lit.
- **Bars are read from the bar lines heard**, in the tune's meter: a bar of the meter plays as written; a **pickup**
  (`D |` in Amazing Grace) or a last bar shorter than the meter (`d2 |]`) is a short bar of its beats rounded up, a
  pickup's notes placed at its end and a last bar's from its start; a bar longer than the meter is split at the meter's
  length. **A pickup is the end of a bar**: the engine clicks it as the signature's last beats, unaccented, so a tune's
  last short bar and its next pass's pickup read as one bar, and a count-in before a loop starting on a pickup is that
  many beats shorter, the pickup landing on the count's last beat ("1, 2, A-maz-ing"). This is the one engine change
  (step 2), and charts get it too.
- **A tune is a span of the meter map, as a section is**: it plays in its own `M:` (a 6/8 jig inside a 4/4 song
  switches the click at its first bar and back after it), at the tempo in force at its place (the `{tempo}` before it,
  else the song's, with the per-device override; the tune's first `Q:` only where no `{tempo}` is in force, converted
  to the click's beat). Its style is a grid's: its own, else the song's, each only where it fits the tune's meter,
  else the automatic one. Unlike a grid, a tune carries no `{time}` or `{tempo}` lines through the section edits: its
  own fields travel with it. **Still no play** (no chip, nothing heard): `M:none`, and a tune changing `M:` inside it
  (one span a play; several are later). A `Q:` inside the tune changes nothing heard; the host fixes the walk's rate,
  so an event's time is a position in whole notes, never in seconds.
- **Not followed, as abc2svg's own player does not follow them**: D.C., D.S., Coda, and Fine; dynamics and
  articulations (every note at one level, humanized as the arranger humanizes, only later); `%%MIDI` programs,
  `%%MIDI gchord`, `%%playbeats`, and `%%playswing` (the band is the style's; `chord-1.js`, `drum-1.js`, and `swing`
  are never loaded).
- **A block of several tunes (`X:1`, `X:2`) plays them in order**, one play.

### The melody voice

- **The engine's existing held voice, `TONE`**, plays the melody: no new synthesis, no new golden checksum, and nothing
  more to render. A guide melody must stand apart from the band, and the keys, the vibraphone, and the plucked strings
  are the styles' own (a melody on the keys under Soul's keys is mush); a plain held tone already does. Two voices of
  the tune on one pitch at once sound one note (a held tone struck twice beats against itself, `ChordPhrase`'s rule).
  **A voice of its own (`LEAD`)** in the same `ToneSynthesizer` family (a soft attack, a delayed gentle vibrato, a
  reverb send: a whistle or an ocarina, never a piano or a violin, by the backing plan's rule) comes only if the owner
  hears `TONE` lost under a style's `PAD` or `ORGAN`.
- **A mixer row of its own**, `BackingMixKind.MELODY` (`melody`, a stored id: never renamed), its volume and mute per
  device like the others, so the player who sings or plays the melody turns it off; on the Preferences' Backing page
  only while the library holds a tune (or always: the owner's, below).
- Nothing about the melody is written in the file: ABC already says every note.

### Where it is stored

- **Nothing new is needed in the file**: the tune is the source, its `M:`, `L:`, `K:`, notes, and chord symbols say
  everything. Two existing stored values reach it:
  - **Its style**: a `{x_campfire_style: …}` line inside the block, as the first line after `{start_of_abc}`, as in a
    grid, written by the same style chip; absent, the song's style plays. It is already a reference wherever it stands
    (`BACKING_FORMAT.md`), so a rename or a removal reaches it today. A directive with a colon is a directive inside a
    delegated environment, so the parser keeps it out of the tune's lines and abc2svg never sees it.
  - **Sung over a tune** (if in v1, below): `{x_campfire_over: <label>}`, `times` included, with its own style line,
    the label being the tune's `{start_of_abc: label=…}`, else its first `T:`. **A grid answering to the name wins**, so no file already
    written changes what it plays.
- An older version, or another program, draws the tune and plays nothing of it: it plays less and loses nothing. The
  Backing tracks switch hides the chips and the melody row as it hides the rest.

### On the song's screen

- **The tune's heading has the play and style chips**, as a grid's does (`BackingPlace` gains `Tune`), on the heading
  the part picker shares; a tune with no heading gets a chevron-less one, as a lone unlabelled grid does. The chips
  appear once the tune's performance is read (it arrives as data, like its rendering), never on a tune that cannot play.
  Play from here, Space, the loop, the count-in, stop, and the four stop rules are a grid's.
- **The note heard is lit** (a tint behind its head and stem, crossfading as the lit bar does), and the page follows
  the system holding it, as a grid line is followed; a note's box comes from the rendering, keyed by its `istart` in the
  tune as written, so the part cut and the format lines are mapped back as `AbcMessages` maps messages.
- **Edit backing's chart** shows a tune as one row ("Tune · Amazing Grace", its style), not editable there: the tune is
  edited as text in the editor.

### Left out

- Editing a tune's notes on the groovebox; a hidden tune (a hidden grid is the way to a progression nobody sees);
  naming a slice of a tune; looping one tune while practicing it (a section loop would cover it); MIDI or SoundFont
  output; percussion voices; lyrics lit syllable by syllable in the staff (the note is lit, and its syllable is under it).

## Ruled by the owner (2026-12-09)

Each as recommended:

1. **Sung over a tune is in the first version**, as the last step: a verse's lit chord and line are matched as today,
   while its notes are lit only in the tune drawn above.
2. **The melody voice is a new `LEAD`**; a tune's `%%MIDI program` picks nothing in the first version. *Revised
   2026-12-10:* the existing `TONE` voice first, `LEAD` only if it does not stand apart (the melody voice, above).
3. **The melody is on by default**, at a level under the band's (0.7), its row shown always while Backing tracks is on.
4. **A tune of another meter than the song's is silent** until the meter map serves it. *Since built:* it plays in its
   own meter; only `M:none` and a meter changing inside a tune stay silent.
5. **The pickup falls on the count-in's last beats** (the engine change of step 2).

## Where it hooks in today

- **The engine host**: `campfire-abc-host.js` (`campfireRender`, the user object, `abc2svg.loadjs` through
  `hostLoadModule`, the `%%beginjs` guard, `campfireRetune`'s `tr_sco` arithmetic), `AbcRendererImpl` (the limits,
  `AbcZeroDurations`, `PageFormat`, `AbcMessages`), the engines (`QuickJsAbcScriptEngine`, `IosAbcScriptEngine`,
  `WebAbcScriptEngine`; the build generating iOS's and the web's scripts from `jvmSharedMain/resources`), the API
  (`AbcRenderer`, `AbcRendering`, `AbcSystem`), and `tools/abc2svg/update.py`.
- **The tunes of a song**: `ChordProLine.Verbatim` (environment `abc`, its selector), `abcTunesOf` and `AbcTune` (text
  and key-change offset, `ui/notation/AbcTuneOffsets.kt`), `abcPartsOf` / `abcTuneWithPart` (`AbcParts.kt`),
  `NotationChordSpelling.semitones`, `NotationCache`, `NotationEngineWarmUp`, and the drawing (`NotationDrawing`,
  `NotationDrawingParser`, `DrawNotationSystem`).
- **The plays**: `ChordProPlays.playsOf`, `SongPlay` (`bars`, `sung`, `style`, `times`), `PlayableGrid`,
  `GridPlayedBar` (`chords` as cells, fractional ones allowed; `line` and `bar` for lighting), `ChordProSungBars`,
  `SungOverDirectives.matches`, and the section writers (`withSectionStyle`, `withSungOver`).
- **The loop**: `backingLoopOf` (`BackingLoop.kt`, its spans `BackingLoopSpan` and `barsIntoSection`), `arrangeBacking`,
  `BackingShortBars.kt`, `BackingTiming.kt`, `BackingMixKind`, `BackingTrackMixes`, `BackingPlayer`, `MetronomeController`
  (which builds it, and would hand it the performer), and `backingPitchOf`.
- **The engine**: `Accompaniment` (`shortBars`, `countInBars`, `startBar`), `InstrumentVoice`, `InstrumentSynthesizer`,
  `ToneSynthesizer`, `Reverb`'s sends, the sequencer's bar lines and accents.
- **The song's screen**: `BackingPlace` and `headedBackingPlace` (`ui/songView/GridBacking.kt`), `SongPageBacking`,
  `SongGridBacking`, `SongBackingPlayback`, `songSectionPlayStateOf`, `BackingFollow`, `backingFollowTargetOf`,
  `SheetMusicPartPicker`, `SongLyricsNotations`.

## Steps

### 1. The performance (`:libs:abc`)

- `update.py` builds `sndgen-1.js` from `util/sndgen.js` alone (a rule of its own beside `build.ninja`'s, run the same
  way; at the bundled tag it still rewrites every file byte for byte); the host loads it once, before the first
  performance. The module `CLAUDE.md`, `abc2svg_notice.txt` (if it lists files), and the About screen's entry say
  that the playback generator is bundled too.
- **`AbcRenderer.perform(tune, transposition): AbcPerformance`**, never throwing, as `render`: the host reads the tune
  with a user object with no `img_out` (no drawing) and a `get_abcmodel` hook that marks the tempo symbols unplayed,
  runs `ToAudio().add` and `play_next` with a play object that never sleeps (a `tgen` past any tune, no `onnote`, a
  `setTimeout` stub) and collects each `note_run` (voice, `istart`, the notes, start and length in whole notes), each
  bar line heard (its time and `istart`), each chord symbol (its text, time, and `istart`), the meter and its changes,
  and the first `Q:`. The `%%beginjs` guard, the limits, and `AbcZeroDurations` apply; a cap of events (as
  `MAX_SYSTEMS` caps a rendering) ends a runaway repeat. Offsets are in the tune as passed, the format lines taken off.
- The transposition is the staff's, added to each pitch as `campfireRetune` adds `tr_sco`.
- Tests on the real engine of every platform (desktopTest, iosSimulatorArm64Test, wasmJsBrowserTest): Amazing Grace's
  pitches, times, and bars (a pickup of one beat, a tie into the last bar of two); `|: :|` and `|1 |2`; `P:ABAB`; a
  triplet; grace notes; a mid-tune `Q:` moving nothing; `L:1/8` against `L:1/4`; a transposition and a `%%transpose`;
  two voices; a `%%beginjs` ignored; a refused tune. Timed on the desktop and the Lenovo tablet, cold and warm, beside
  a rendering of the same tune.

### 2. The pickup (`:libs:metronome`)

- `Accompaniment.shortBars` learns which end a short bar is: a pickup's beats are the signature's last (clicked and
  accented as those), and a loop whose first bar is a pickup is counted in for as many beats fewer. Tests on virtual
  time as step 3 of the backing plan: a one-beat pickup in 3/4 after a one-bar count-in clicks "1, 2" then the pickup
  unaccented; a last bar of two beats and the next pickup clicked as one bar; a short bar at the start (a chart's)
  unchanged.

### 3. A tune's bars (`:presentation:music`, `ui/backing`, pure)

- `tuneBarsOf(performance, timeSignature)`: the heard bars as `GridPlayedBar`s (cells: the bar's length in the tune's
  units; each chord symbol's run until the next, as cells; a bar before the first symbol chordless), with the short
  bars and pickups, the overlong bars split, and the melody's notes per bar (fractions of the bar, MIDI notes, lengths,
  `istart`, voice). Null for `M:none` or a tune changing its meter. Chord names through `:libs:chordpro`'s chord
  reader; an annotation (`"^Fine"`) is none.
- Tests: Amazing Grace in 3/4 (eight bars: a pickup, six whole, and a short last), a chord changing mid-bar, a tune with
  no chord symbols, a repeat, a 6/8 tune in a 4/4 song (its bars in 6/8), a tune changing `M:` (null), a half-beat
  pickup in 4/4.

### 4. Plays and the loop

- `:libs:chordpro`: the parser numbers abc environments as it numbers grids (an ordinal on `ChordProLine.Verbatim`, or
  the section's); `ChordProPlays.playsOf(song, tuneBars)` takes the caller's bars per tune (a function, so the library
  stays engine-free) and puts each tune's play at its place, a `PlayedTune` source naming it (beside `PlayedGrid` and
  `PlayedTab` in the sealed `PlaySource`), its `bars` the tune's (so spans, `shortBarsOf`, and the matching read it
  unchanged). The tune's name for the directive is read natively (`label`, else the first `T:`, through
  `AbcFieldValues`), grids answering first. Writers: `withSectionStyle` on `{start_of_abc}`.
- `backingLoopOf` asks the performer (an app-wide LRU cache of performances, keyed by tune, offset, and transposition,
  which the song's screen shares), arranges a tune's bars as a grid's, its timing (`BackingSectionTiming`) from its
  `M:` and the tempo in force, and adds the melody track: each note a `TONE` hit at its tick, its length in
  milliseconds at its span's tempo, humanized only later. `BackingMixKind.MELODY` and the Preferences' row.
- Tests: the Amazing Grace song (the tune, a tab, a hidden "Verse" of sixteen bars, two verses sung over it) gives plays
  tune, verse, verse; the loop's spans, short bars, and melody hits; a 6/8 tune's span between two 4/4 sections; a
  chordless tune alone plays; the melody pitch equals the band's for a capo with and without Capo keeps the key;
  breadcrumbs (a tune played, its notes and bars counted, why one was left out: meter, refused, empty).

### 5. On the song's screen

- `BackingPlace.Tune`, the chips on the tune's heading (and a heading for a tune without one), the style chip writing
  the start line's attribute, play from here, Space, and stop; the performance read when the tune is (with the warm-up),
  the chips shown once it is. Edit backing's chart row for a tune. Strings in every language.
- Tests: `songSectionPlayStateOf` with a tune; a UI test (`SongTunePlaybackTest`): the tune's chip plays the song from
  the tune, the verses after it, and Space stops it.

### 6. The note heard, lit and followed

- The host's render adds `anno_stop` boxes (note, rest, and bar symbols: `istart`, the box) per system to
  `AbcSystem`; the drawing keeps them in its units, mapped back to the tune as written through the part cut and the
  format lines. The heard event (`HitEvent`, a cue lead early) names the melody note's `istart`; the drawing tints its
  box; following targets its system.
- Tests: the boxes of Amazing Grace land on its noteheads (a drawing test); the part cut maps offsets back;
  `backingFollowTargetOf` with a tune; the UI test lights a note and follows the system.

### 7. Sung over a tune

- The directive's name lookup gains tunes after grids; the sung section plays the tune's bars and melody `times` times,
  or as many passes as its chords take where it writes none (the automatic times grids have); Edit backing's lyric row
  offers tunes among the grids to sing over. A section is bound by its label alone only to a hidden grid, never to a
  tune; a tune labelled `none` is never sung over (the name is reserved); the editor's problem for a name that finds
  no grid or style finds tunes too. Tests: a verse sung over Amazing Grace's tune
  plays it, its chords lit over the syllables as today; a grid and a tune of one name play the grid.

## With the backing's meter map (built)

- A tune's `M:` and tempo are its span (decisions, above). Later: a tune changing `M:` or `Q:` inside it as several
  spans, which the performance already reports.
- The pickup (step 2 here) is the first non-default bar shape the map must keep (a span's first bar can be a pickup).
  A song's backing now plays once and stops, so a last short bar meeting the next pass's pickup happens only where a
  play repeats: a tune sung over `times` times, and the Backing screen's loop.
- Fills: a tune's last bar takes a fill as a section's does. Swing: a tune's notes are not swung by the style (its
  rhythm is written); only the band is.

## Estimate

In agent time, calibrated as the backing plan's (pure library code with tests about 20 to 30 minutes a step; UI steps
more, with strings in every language and UI tests). The owner's listening to the melody on `TONE` comes on top.

- Step 1, the performance on four engines with the bundled module: 1.25 to 2 hours (three engines' tests, the
  update script's own rule, the timing).
- Step 2, the pickup in the engine: 30 to 45 minutes.
- Step 3, a tune's bars: 30 to 45 minutes.
- Step 4, plays, the loop, the tune's span, and the mixer row: 1 to 1.5 hours (no new voice).
- Step 5, the song's screen: 1 to 1.5 hours.
- Step 6, the lit note and following: 1 to 1.75 hours (mapping offsets through the part cut is the risk).
- Step 7, sung over a tune: 30 to 60 minutes.
- Fixes after the owner's hand check: 30 to 60 minutes.
- **In all**: 6.25 to 10.25 hours; 4.75 to 7.25 for a first slice without steps 6 and 7 (the tune heard and its chip,
  nothing lit in it). The biggest unknown is step 1: `sndgen-1.js` on QuickJS and JavaScriptCore is untried.
