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
the format is read and written, each grid of a song run in playing order (step 2, but the summary's style names). A
review of all three before anything was built on them (the foundations review, below) changed the stored format, the
grid's reading of a bar, and how the engine renders and keeps its place. The arranger (step 4) turns a grid's bars and a
style into that accompaniment, and the built-in styles (step 5) are written. The controller (step 6) plays a ChordPro
text's grid as a layer of the click's engine, with the per-device mixer and the Features switch. The groovebox is
built (step 7): the Backing screen plays a draft of its own, its style edited on a step grid with track controls and its
progression on a chord lane, both written through `:libs:chordpro`'s writers and heard from the next beat, with its
tempo, time signature, key, and click, its strings in every language and a UI test. The owner has played the groovebox
for a while and is happy with how it sounds (the listening of steps 1 and 5, done). Step 8 is under way (the owner's
ask: named sections with repeat marks instead of one endless row of bars, and the easiest way both to write a new song
on the groovebox and to work on the groove of a song that has its chords already). Built: sections, section kinds
shared with the editor, Groove over Chart on one page, Undo and Redo, patterns of 1, 2, 4, or 8 bars, grooves in
the library's data layer (storage, sync, export, import, backup, and Delete library), the Visual / Text toggle
with its problems drawn, steps per beat on the step grid, and saving grooves: the picker's Built-in, Yours, and From
songs, the groove's origin and its `*`, Save, Save as new…, Save as song…, and Start over, Edit backing, and Chart
from chords: step 8 is done. Step 9 is built and measured (a groove per section, in the song's one meter and
tempo; a song's grids played, lit, and regrooved on its screen). Step 9b is built: lyric sections sung over a grid,
hidden grids, and Edit backing's chart of a song's parts. Step 9d is built: the editor's Visual pane, the song edited
as it is drawn. Next: the rest of the loose ends in a song (step 9c, the owner's asks after playing it among them; Edit
backing joined with Edit song is built). Step 10 is built but the new drums' listening: fills, strum strokes on the
step grid, and swing. No release ships until the
feature is whole. Asked for in [issue #15](https://github.com/pandulapeter/campfire/issues/15) (a boom-chuck guitar to practice bluegrass leads over),
planned wider: any style, from a strummed guitar to a worship pad over drums. `ui/` is the
`com.pandulapeter.campfire.presentation.ui` package, in whichever `:presentation` module holds it, as in the root
`CLAUDE.md`.

## Decisions

### What plays

- **Only a grid plays.** A chord over a lyric says where it changes, not how long it lasts, and a backing that changes a
  bar early is worse than none. A `{start_of_grid}` says it bar by bar, so the grid is the one source of the chords;
  nothing is ever guessed from the lyrics. The editor and the Backing screen help write one.
- **A bar is a bar of the time signature, whatever is written in it**: the engine loops bars of one length, so a
  grid's cells divide their bar evenly and are not beats (`| C G |` in 4/4 is two beats each, `| C . . G |` three and
  one, two cells in 6/8 two dotted quarters). `:libs:chordpro` stays meter-free: a heard bar gives its chords and
  strokes as fractions of the bar (`chordSpans`, `strokeSpans`), which the arranger scales. A chart cannot write a bar
  of another length; a `{time}` or `{tempo}` inside a grid changes nothing heard (a loop has one of each: the ones in
  force at the grid's first line).
- **Chords change inside a bar too**, wherever a cell or a part of one (`C~G`) starts. A pattern is written per bar,
  never per chord, and the arranger fits it to the changes:
  - A struck step (a hit, an accent, or a role) plays the chord sounding at its start.
  - A hold (`-`) or a held chord (`~`) ends at a change, and the new chord is struck on the change itself, even between
    steps, so a pad or a held bass never sounds the old chord over the new one.
  - A change between two struck steps is heard from the next of them on the tracks that only strike (a strum, a drum);
    the style's subdivision decides how tight it follows, as a player's would.
  - A bass's first note on or after a chord change, inside a bar or at its bar line, is the new chord's root, whatever
    role its step names; its later notes play their own.
- **A style is data, never code.** A style is a few **tracks**, each an instrument playing a **pattern** of steps per
  bar. A melodic pattern names chord roles (root, third, fifth, seventh, octave, the whole chord, the chord held), which
  the arranger turns into notes for whatever chord the grid names; a drum pattern names hits. Boom-chuck, a waltz, a rock
  beat, a ballad, and a worship pad are the same mechanism with different data, and the built-in styles are written in
  the same format a user writes, so customizing adds no second path.
- **A style says the meter it is written for** (`time="3/4"`, 4/4 where it says none): twelve steps are triplets in
  4/4, sixteenths in 3/4, or eighths in 12/8, and nothing else in the file can tell. A style plays only a grid of its
  own meter; over any other the automatic style of that meter plays instead, and the picker offers only the styles that
  fit. The groovebox's time signature is the style's: changing it refits every bar by beats (cut after the last, or
  filled with rests) and writes the attribute.
- **What a style cannot be played as written falls to the nearest thing that can**, never to silence or a wrong note:
  a role the chord lacks (`7` on a triad, `3` on a power chord) plays the root (`8` for `7`); `strum` over a grid with
  no strum row plays a plain strum (down on every beat); an instrument Campfire does not know is a muted track.
- **Synthesized, never MIDI or samples.** No platform-neutral MIDI synthesizer exists (the web has none; iOS would need a
  SoundFont), and samples bring a download, a license, and a size. Pure Kotlin voices, seeded and deterministic like
  `ClickSynthesizer`, keep the README's claim that every sound is synthesized in Kotlin. v1 voices:
  - **Guitar**: a plucked string (Karplus–Strong), strummed across a real guitar voicing; the ukulele, mandolin, and
    banjo of the sheets strum close chords in their own registers.
  - **Bass**: a filtered pluck.
  - **Pad**: detuned oscillators, a slow attack, a low-pass filter.
  - **Keys**: the FM electric piano of the sheets (step 1), struck and dying away; and a **drawbar organ**, held like the
    pad; a **vibraphone** and a **marimba**, struck bars by modal synthesis: all four play the pad's close, voice-led
    chords.
  - **Drums**: kick, snare, closed and open hi-hat, rim, and clap, synthesized; a drum machine, not a played kit.
  - One shared **reverb** (Freeverb-style) on the mix; a pad without one sounds cheap.
  - What synthesis does badly (acoustic piano, bowed strings, brass, distorted guitar, a played drum kit) is never
    offered.
- **It must not sound mechanical**: chords move to the nearest inversion at each change (voice leading), and every hit
  gets a small seeded variation in time and loudness (humanizing), the same every run so tests can checksum it. In
  time a hit is only ever moved later: the engine plays a hit with the beat its tick falls in, so one moved before its
  beat would be lost on the first pass.
- **One clock with the metronome.** The backing is a layer of the metronome engine's session, not a second player: one
  sample-accurate clock, one audio output, one media session. Clicks and instruments are voices on it, so they cannot
  drift.
  - A backing started while the click plays comes in on beat one of the next bar (`update(fromNextBar = true)`).
  - The click started while a backing plays only unmutes the clicks on the running clock.
  - Each control toggles its own layer; the engine stops when both are off. The media session's stop stops both.
  - One tempo and time signature: the song's with its existing overrides (setlist, library, the Tempo sheet). While a
    backing plays, the click follows the grid's stretch of the song (its `{tempo}` and `{time}`), not the page being
    read, so paging to the melody's tab changes nothing heard.
- **Loops**: the grid in playing order (repeats, voltas, `%`, and `%%` expanded) after a count-in of clicks, even
  with the clicks off, until stopped. A section where no chord sounds (a drum intro, a break) plays its bars with the
  drums alone, once a chord sounds anywhere in the chart. The bar being heard is lit. The count-in is the engine's (`Accompaniment.countInBars`,
  bars of clicks from bar zero of the count that sound whatever `isClickSounding` says): only the running clock can sound
  the clicks for exactly one bar and then stop them, which the arranger, handing over one pattern, cannot. The controller
  asks for the device's count-in when the backing starts from silence (`UserPreferences.backingCountInBars`: Off, 1 bar,
  or 2 bars, one segmented choice in the Backing section, one bar by default, never synced or in a file), none when it
  joins a playing click (whose bar is the count-in). No step is lit while it counts; vibration follows the clicks heard.
- **It sounds what the song sounds**: transposition applied, and the capo raising the pitch unless Capo keeps the key is
  on (`ui/playing`). Guitar tracks are voiced from the guitar's standard-tuning shapes (the song's `{define}`, then the
  player's pick, then the app's first, as `ui/chords` orders them), else a close voicing of the chord's tones; the
  player's own instrument never changes the backing.

### Where it is stored: ChordPro, always

- **Everything that describes the music is in the song file**, so it travels, syncs, exports, and goes into a shared
  link with the song, like `{time}`. Nothing of it is a preference.
- **ChordPro first, Campfire's additions last.** Whatever ChordPro already says is said its way: the chords are a
  standard `{start_of_grid}` (bars, cells, `C~G` halves, repeats, voltas, `%`, the `|S` strum row, and its `shape`), the
  tempo, time signature, and key are `{tempo}`, `{time}`, and `{key}`, and the title is `{title}`. Only what ChordPro has
  no word for, the style, is Campfire's, in `x_` **directives**, which the specification tells every application to
  ignore completely where it does not handle them. So a backing's song opens in any ChordPro app as a song with a grid,
  losing only the style, and a song written for another app plays here once a style is named.
- **Never an environment.** The specification treats an environment it does not know as lyrics, so a
  `{start_of_x_…}` would print its track lines in every other app (the first format did this; the foundations review
  replaced it before anything shipped). A directive is also one line that nothing else can swallow: an environment left
  unclosed hid the rest of the song.
- **The groovebox has no format of its own**: its whole state is such a ChordPro text (the header, its sections as
  labelled grids, and the style), read and written by `:libs:chordpro`, so built first and alone it still makes nothing a song cannot hold.
- **A style used as it ships is named**: `{x_campfire_backing: <id>}` in the header. Built-in ids are stored values:
  never renamed.
- **A style of the song's own is a style line and its track lines** in the file, and the directive then names it; a
  style of the song's own wins over a built-in of the same name:

  ```
  {x_campfire_backing: Driving rock}
  {x_campfire_style: name="Driving rock" time="4/4"}
  {x_campfire_track: kick: x . . . x . x .}
  {x_campfire_track: snare: . . x . . . x .}
  {x_campfire_track: hat: x x x x x x x x}
  {x_campfire_track: bass: R . . R 5 . R .}
  {x_campfire_track: guitar: . . X . . . X .}
  {x_campfire_track: pad: ~}
  ```

  A style line opens a style, and every track line after it, up to the next style line, is one of its tracks, wherever
  it stands; the writer keeps the block together, after the `{x_campfire_backing}` line. One track a line: its name
  (the instrument, or `name instrument` where two tracks share one), then the steps of a bar, `|` between the bars of a
  longer pattern. The tokens (`.` rest, `x` / `X` hit / accent, `R 3 5 7 8` chord roles, `-` hold, `~` the chord held
  for the bar, `strum` to follow the grid's own `|S` row) are in `backing/CLAUDE.md` with their tests. A fill is a
  track header word (`kick fill:`) and swing an attribute of the style line (step 10); parts were dropped there.
- Campfire draws none of the three directives in the song view or the PDF (they are the player's data, like
  `{define}`'s numbers), never transposes or converts their values, and keeps the style's lines out of the song
  summaries; the editor shows them as the directives they are.
- **A section's own groove is an attribute of its grid's start line**: `x_campfire_backing="<name or built-in id>"` on
  `{start_of_grid}` (`{start_of_grid: label="Chorus" x_campfire_backing="Funk"}`), a stored value, so Move, Duplicate,
  and Remove carry it, and a rename or a removal of its style renames or removes it. A grid without it plays the song's
  groove. A file then holds a style block for each groove it plays, a built-in played as it ships named by its id alone.
  Whether ChordPro's reference implementation takes the unknown attribute silently is unchecked (its CLI was not at
  hand).
- **Reusing a style copies it.** Picking a custom style for a song writes its lines into that song, so a song never
  depends on another file to sound right, and a shared song plays the same on another device. The styles offered are the
  built-ins, then the library's grooves, then the styles the library's songs define (read with the song summaries), each
  of those named with the song it came from.
- **Per device, never in the file:** volume per instrument kind and mutes (the cheap answer to "I play the bass part
  myself"), on the Preferences' Backing page and its Settings tab.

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
    Tracks are added, removed, and given an instrument; a pattern is 1, 2, 4, or 8 bars, picked from a
    pill's dropdown beside Add track (`StepGridFooter.kt`).
  - **The chord lane** under it, a chart of named sections (step 8): each a bar per cell (tap to pick its chord, add,
    remove, repeat), its repeat signs drawn; a bar
    splits into cells (and a cell into halves) for a change inside it, each part its own chord. The pattern plays over
    it, the arranger voicing each role for the chord sounding at that step.
  - **Edits are heard while it plays**: every change reaches the engine as an update from the next beat
    (`update(fromNextBar = false)`), which keeps the loop's place in the progression, so it never stops, skips, or
    starts over (an update from the next bar would restart the chord lane at its first bar on every tap, and is only
    how a backing joins a playing click). What already rings is left to ring; a mute or solo goes the same way.
  - **The playhead is drawn, not reported**: the engine reports beats as they are heard (with the loop's bar), and the
    lit step moves between them by the tempo, so no event per step crosses from the audio thread.
  - **At 360 dp**: a row per track with a head of the instrument alone (its mute, solo, volume, and instrument in a
    sheet the head opens), all of a pattern's bars in one sideways row (a bar line between them, so a two-bar
    pattern is simply wider); eight steps fit whole at 33 dp, and the rest of the row scrolls sideways under pinned
    heads, a plain scroll never paged. One resolution for the whole grid (eighths, triplets, sixteenths), a track
    written coarser shown spread over it and written back as it was until edited; a track that does not divide into
    it is played and shown locked.
  - **A style is a starting point**: picking a built-in or a library style loads a copy onto the grid (a groovebox's
    kit), never a link to it.
  - The tempo, time signature, and key, play / stop, and the click around the grid; within the pinned-height budget at
    360 × 640 dp, the grid scrolling under them.
  - **The file stays the truth**: the step grid edits the style's text (`withStyle`) and the chord lane edits the
    grid's (a grid writer in `:libs:chordpro`, keeping lines as written, as `withStyle` does), and both are read back
    by the readers the song view plays from, so the groovebox and a song can never disagree. The chord lane offers
    only what a grid can say. Its working state is that ChordPro text (a header, its sections' grids, and the style's lines),
    held normalized (`BackingStyle.normalized()`, so a write is never repeated or grown), kept on the device like the
    editor's draft, so it survives a restart and is never synced until saved; Save as song
    adds a `{title}` and nothing else. Mute and solo are the session's, never written; the per-device mixer is the one
    in a song.
  - Opened from the main menu, it starts from its last state and writes nothing but what **Save** (a groove, into
    `library/grooves`) and **Save as song** write, the latter making a song of it (asking for a title), which then opens in song details.
  - Opened on a song (Edit backing), it edits that song's backing only: **Save** writes the grid and the style back into
    the file, and leaving with changes asks save / discard / cancel, as the editor does. Nothing but Save writes.
  - A song's grids are its sections there, all of them (step 8). A song with no grid starts from Chart from chords
    (step 8), a section for each sung section with chords; a song with no chords either, from an empty four-bar Verse.
  - On a song the key is shown, not edited (transposition is the dock's, per device), the tempo pill is the song's
    existing per-device override and writes nothing, and the time signature writes the `{time}` in force at that grid
    (the header's only where the grid has none of its own): `ui/playing`'s rule that only the time signature is written.
  - Its working text is the song's file, kept in one slot of its own, like the editor's draft (surviving a restart), never the
    Backing screen's draft, which an Edit backing must not overwrite. Every writer keeps the lines it does not edit, so
    the groovebox changes only the grids, the style, and `{time}`; Save asks first where the file changed on disk
    meanwhile.
  - A style still equal to a built-in's (normalized) is saved as `{x_campfire_backing: <id>}` alone, in a song and by
    Save as song: "a style used as it ships is named", so a built-in corrected later reaches the
    songs that use it, and the file stays clean in other apps.
- **Customizing a pattern** is the groovebox's step grid; the style's lines in the editor stay possible, but they are
  no longer the way in, which is why they may be directives rather than something pleasant to type.

### Switches and the rest

- **A Features switch, "Backing tracks"**, on by default, removes the Backing screen, the play buttons, Edit backing,
  and the mixer; it only hides. It is no gate for unfinished work: no release ships until the feature is whole, so it
  is on from the first commit that adds the screen. With every main screen off, Settings is the root as today (`ui/navigation`).
  Switched off, sync, export, import, and Delete library keep carrying the grooves, and the import review keeps its
  groove rows.
- Performance mode keeps the play buttons (playing writes nothing) and hides Edit backing and Save; on the Backing
  screen it hides Save, Save as new, and Save as song, as it hides every way to change the library, and the draft's
  edits stay.
- **The backing's lifecycle is the click's** (`ui/metronome`): it never outlives the screen it was started on; the
  Backing screen is a third screen allowed to play.
- **Last (step 10), after the backing in a song:** more drum sounds, a tempo and meter per section, a fill per style,
  strum strokes on the step grid, and swing; a style's parts and their chain were dropped, a section picking its groove.
  Not planned: a tempo ramp for practice. The keys (the FM electric piano, the keyboard's voice in the sheets since step
  1), a drawbar organ, a vibraphone, and a marimba are playable in a groove; what synthesis does badly is never offered.

## The foundations review

Before the arranger, everything built so far was reviewed against how the groovebox and a song will drive it, and fixed
where it would not have held. What it changed, so that nothing is built against the old shape:

- **The format** became `x_` directives, with a `time` on the style, idempotent writers, and header-matched track
  lines (the environment printed as lyrics elsewhere, swallowed the song when unclosed, and made the scanner and the
  parser disagree inside a grid).
- **The grid** counts cells that divide a bar, reads `shape`, never reports a stroke past its bar, and offers a song's
  grids as one function with an identity the song view can light.
- **The engine** keeps the loop's place across updates from the next beat, renders nothing on a tempo step or a mute,
  frees the web's buffers, counts in audibly whatever the click's settings, and no longer cuts a kick with a hi-hat.
- **Still open, by design:** the voices' values and the whole web path are unheard, and the S9 and a wasm tab are
  unmeasured; both wait for the groovebox (step 7). If rendering a whole song's loop at start proves slow there, the
  remaining lever is rendering off the engine's dispatcher, which the coalesced update already isolates.

## Where it hooks in today

- Grids: `ChordProGrids.gridsOf(song)` (`:libs:chordpro`'s `grid/`) gives each grid environment of a song as one
  `PlayableGrid` (label, lines, the `{tempo}` and `{time}` in force at its first line, its heard bars), whatever blank
  lines or directives stand inside it; a heard bar is matched to the drawn one by the grid's `environment`, the `line`,
  and the bar's index, which the song view's runs keep. Chord names are those of the song passed in, so the backing
  passes the song the view draws, transposed. Under it: `GridToken` (`:libs:chordpro`'s `model/ChordProLine.kt`) and the strum rows (`syntax/GridStrums.kt`);
  `ui/songLayout/GridBars.kt` (`:presentation:song-view`) draws from `ChordProGridBars` (`:libs:chordpro`), each of its
  bars becoming a `GridBar` with beats, holds, and repeats, internal to the layout.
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
excitation's one-pole low-pass), pick position 0.13, the fundamental's ring 4.5 s to −60 dB (two body modes, 102 and 204 Hz, struck under it, and a
hit's strings struck 5 ms apart in its order), a damping release of 80 ms,
one string's peak 0.5 shared by the square root of a hit's string count. Renders a six-string strum of 2.5 s in a few
milliseconds on the desktop. On phone speakers: a Karplus–Strong low string keeps its partials over 300 Hz for long
(the loop's average takes the top off slowly on a long string, and a test checks a low E's), so no added harmonics were
needed; that is reasoning and a test, still to be judged by ear on the S9 and an iPhone. The spike starts from it.

**Also done:** the sheets play in the player's instrument's voice, so more voices exist (`PluckVoice`'s companion and
`FmVoice`, golden checksums each): the **bass** (`PluckVoice.BASS`: brightness 0.12, pick position 0.2, ring 8 s,
release 120 ms, a 12 ms attack, peak 0.45, through `PluckAmp`'s 4:1 compressor, soft clip, and 1.2 kHz speaker, so a
note held for a bar is still there at its end and starts round; a low E1 keeps partials over 300 Hz, tested), the ukulele (nylon: 0.3, 0.22,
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
  over 5 ms; the open hat of a drum hit is a sound of its own, so only it is cut. A key the drums lack is left out.
- **Reverb** (`Reverb`): Freeverb's mono half at room size 0.6 and damping 0.5, wet ×3, the tail cut at 1.5 s with a
  0.25 s fade. Sends: pad 0.45, electric piano 0.3, plucked strings 0.25 (banjo 0.2), held tone 0.2, drums 0.15, bass
  0.05; phrases play dry. It is applied per hit, not on the mix: a linear, time-invariant reverb of a sum is the sum of
  the reverbs (tested), so each distinct hit is rendered once with its tail and replayed every time round the loop, the
  stream stays the same however it is chunked, and the web plays the same room with no mixing of its own.
- **Rendering never depends on the tempo** (the foundations review): a backing sound is keyed by voice, notes,
  partners, and reference pitch only, never by level or duration, so a tempo step, a fader, or a mute renders nothing.
  A damped voice (plucks, electric piano, pad, tone) is rendered for the longest duration its key is asked for in the
  loop, rounded up to a whole second and capped at the voice's own ring (16 s for a held one). Each hit is damped as it
  is mixed, from its own end over the voice's release (guitar 80 ms, bass 120 ms, pad 0.8 s, tone 30 ms; a gain ramp on
  the web). Its reverb is a sound of its own that rings on and falls from halfway through the release, at the room's
  50 dB over 1.5 s less what the voice's ring already loses; within 6 dB in envelope of the hit rendered for its
  duration (tested). Drums ignore durations. The render cost below was measured before this, a sound per duration.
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
- The format in other apps: **settled by the specification.** An unknown environment "should always be treated as
  part of the song lyrics", while a directive starting with `x_` "should be completely ignored by applications that do
  not handle this directive", so the style is directives (step 2).

The spike ends in a note added here: the voices' parameters, render cost, the speakers they were judged on, and the
format verdict. The listening is done on the groovebox (step 7), where a voice or a style is heard while it loops; the
format verdict is in.

### 2. The format (`:libs:chordpro`, `explicitApi`)

**Done, but the summary's style names:** `backing/` reads and writes the format (`ChordProBacking`; the tokens, ids,
and rules are in its `CLAUDE.md`), as `{x_campfire_style}` and `{x_campfire_track}` directives since the foundations
review: `.` rest, `x` / `X` hit / accent (a drum's hit, else the whole chord struck),
`R 3 5 7 8` the chord's root, third, fifth, seventh, and octave, `-` the step before held through, `~` the whole chord
held to the next sounding step or the bar's end, `|` between bars, `strum` the grid's strum row. Instruments: `kick`,
`snare`, `hat`, `openhat`, `rim`, `clap`, `bass`, `guitar`, `ukulele`, `mandolin`, `banjo`, `pad`, `keys`, `organ`,
`vibraphone`, `marimba` (and step 10's drums). The directives are metadata nothing draws, kept out of `ChordProMetadata.custom` and the
summaries. The writer edits the text (`withStyle`, `withStyleName`): a track line is matched to its track by its header,
one still reading as its track is kept as written, and a style is normalized on its way in
(`BackingStyle.normalized()`), so writing twice changes nothing. Step 7 added the writers it needed: a
changed track order (`withStyle`), a style renamed (`withStyleRenamed`), and one removed (`withoutStyle`). `grid/` holds `ChordProGridBars`, the
written bars the song view's `GridBars` now draws from, and `ChordProGridPlayback` on the same bars (its playing-order
rulings, trailing `x3` counts among them, are in `grid/CLAUDE.md`), and `ChordProGrids`, a song's grids. Since the
foundations review a bar counts cells, not beats; a `shape`'s margin cells are a label, never a bar; a strum bar longer
than the bar above runs on into the next bars, no stroke past its bar; and a `%%` ending a line covers the next line's
empty first bar. Deferred: the style names in the song summary, with
the picker (step 8); fills kept the room the format left them (step 10).

- The style model and its reader: the style and track directives, the tokens, two-bar patterns; total, as the parser is
  (an unreadable step is a rest, an unknown instrument a muted track). And its writer, for the Backing screen's Save,
  which round-trips a style read from a file byte for byte when unchanged.
- `ChordProGridPlayback`: a grid run into the bars in the order they are heard, each its chords and their cells, with
  repeats, voltas, `%`, `%%`, multi-chord cells (`C~G`), and holds, a strum row's strokes attached to the bars above.
  `GridBars` in song-view moves onto it where it can, so drawing and playing never disagree.
- The summary reads the style names a song defines (for the picker).
- Tests: every token, every bar-line kind, nested voltas, a grid with no chords (silent bars), a 3/4 grid, a strum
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
  fades it with the clicks. `canSound` counts the accompaniment, `canBeFelt` only the clicks (a backing vibrates only
  by its sounding clicks and its count-in, `MetronomeBeat.isClickSounding`); `MetronomeBeat.accompanimentBar` is
  the loop's bar (null in the count-in), for the lit bar.
- Each distinct sound is rendered once on the engine's thread (its level a gain, its duration a damping as it is
  mixed), and kept while the loops after it use it. The drums, the pad, and the reverb are in step 1's note, with the render cost.
- Tests: golden checksums for the new voices and the reverb, the reverb's linearity, the same samples however a dense
  backing is chunked, the hi-hat's cut, a backing's fade from a later frame; on virtual time, a backing started mid-click
  lands on the next bar, each layer toggles without the other, a tempo change reaches both from the next beat, a loop
  wraps without a gap or a doubled hit, the count-in sounds with the clicks off, and the beats carry the loop's bar.
- **Since the foundations review:** the sequencer keeps the loop's place itself (its bar and the count-in bars left,
  moved on at each bar line). An update from the next beat that brings a loop while one plays keeps that place, wrapped
  into the new `bars`, and ignores the new `countInBars`; only a start, a loop arriving where none played, and an update
  from the next bar start at bar zero with the count-in. A change from the next bar holds the clicks' switch and any
  loop taken away from the next beat until the bar line. The count-in plays the signature's default accents on the
  beats only, at the pattern's volume, or at full volume where that is zero. Updates made faster than they render
  render only the latest. On the web, buffers no loop uses are freed, the clock starts after the first copy, and a hit
  more than 5 ms late is dropped rather than played in a burst; the web path is compiled and reasoned, still unheard.
- Left for the controller (step 6): stopping the engine once both layers are off (the engine stops only when asked).

### 4. The arranger (`:presentation:music`, `ui/backing`, pure)

**Done:** `arrangeBacking(bars, style, setting, guitarVoicingOf)` (`ui/backing`, its rules in that package's
`CLAUDE.md`) gives an `Accompaniment` of one track per style track, an unknown instrument's empty at level 0, or null
for a style of another meter, where `playedStyleOf` gives the automatic one (built in code: a waltz in 3/4 and 6/8, else
a guitar on `strum`). The grid is read from the song moved to the shapes fingered (`backingPitchOf`, `ui/playing`'s
capo rule), so a guitar track plays the shape `ui/chords` picks, raised by the capo; the other tracks' notes come from
`ChordProChords`, in a register per instrument, a pad's (and a shapeless guitar's) chord the inversion nearest the one
before. A pattern restarts at each section and runs on through its passes; the loop is the chart. Humanizing is
seeded by track and tick, moving a hit up to 10 ms later (drums 4 ms), never before its step.

- A `PlayableGrid`'s heard bars + style + time signature + voicings + transposition and capo → the accompaniment; voice
  leading and humanizing (later only, never across a beat line backward) here. Every position is a fraction of a bar
  (`chordSpans`, `strokeSpans`, a step's share), scaled by the signature's bar. A style of another meter is not
  arranged: the caller gets the automatic one. A guitar track's notes come from `ChordVoicing.soundingNotes`, as the chord sheet's do.
- Chord changes inside a bar, as "What plays" rules them: a step takes the chord sounding at its start, a hold or a
  held chord ends at a change and the new chord is struck on it.
- Tests: each role on major, minor, seventh, and slash chords, a pattern longer than the grid, voice leading across a
  progression, two and four chords in a bar, a change on a half beat between steps (held tracks follow it, struck ones
  from the next step), a capo with and without Capo keeps the key, the same input giving the same hits; a two-cell bar in 4/4 and in 6/8, a
  role the chord lacks, `strum` with and without a strum row, a style of another meter, and no hit before its beat.

### 5. The built-in styles

- Written in the format as files in `composeResources/files`, read by the same reader: boom-chuck, waltz, strum, folk,
  pop, rock, ballad, and worship pad. Each judged by ear on the spike's speakers; a test reads every one without a
  problem.

**Done, but the listening:** `files/backing/<id>.cho`, one style a file, listed in the picker's order and read by
`BuiltInBackingStyles` (`:presentation:music`, `ui/backing`): `boom-chuck`, `bluegrass` (banjo roll, mandolin chop),
`waltz` (3/4), `strum`, `folk`, `island` (ukulele, marimba), `pop`, `rock`, `soul` (keys, organ), `funk` (sixteenths),
`dance`, `reggae` (organ bubble), `shuffle` and `swing` (twelve steps a bar, the triplet feel written out until step
10's swing), `bossa-nova` (vibraphone), `ballad`, `keys-ballad`, `waltz-ballad` (3/4), `ballad-six-eight` and
`soul-six-eight` (6/8), and `worship-pad`, the rest in 4/4: every playable instrument is in at least one. The ids
are the file names and stored values; the `name` inside is only what the picker shows. A test reads each with the
reader: one named style in its meter, known instruments and tokens, bars splitting their beats evenly. The patterns are
unjudged by ear until the groovebox (step 7).

### 6. The controller (`ui/backing` and `ui/metronome`, `:presentation:music`)

**Done:** `BackingPlayer` (`ui/backing`, built by `MetronomeController` as
`backingPlayer`): `start` / `update` / `stop` of a `BackingSource` (a ChordPro text and its `BackingPitch`, so a song's
grid is one more source), `isPlaying`, `loop` (the mixed loop with its tempo and signature), `heardBeat` (the playhead's
anchor), `isClickSounding`, and `toggleClick`, which `toggleMetronome` calls under a backing. `backingLoopOf` reads the
text's first grid, its style (the text's own, a built-in by id, or the automatic one), and the shapes `selectShape`
picks for the standard guitar, off the main thread, the latest edit replacing one not yet arranged. The four stop rules
are as "One clock with the metronome" says, the engine stopping once both layers are off; any stop of the engine ends the
backing. `CampfireDestination.Backing` is the third screen allowed to play. Stored:
`UserPreferences.areBackingTracksEnabled` (on; `FeatureSwitches`, `isEnabled`) and `backingMixer` (a volume and mute per
`BackingMixKind`, `MetronomeController.updateBackingMixer`, debounced), drawn as the Backing tracks row of Settings →
Features and `BackingSection` (the count-in, the reference pitch the tuner shares, then a switch per kind and its volume,
folded away while it is off) as the Preferences' Backing page (which the Backing screen's top row opens the sheet on).
Breadcrumbs: start (style kind, signature, bars, the bars counted in or joining), stop, why the engine ended it, and the
count-in picked.

- Backing state beside the click's in `MetronomeContext`: which grid or which screen, whether the clicks sound, the four
  stop rules, following the grid's stretch while it plays. Built with the Backing screen as the first place that plays,
  but for both: the song's grid (step 9) is one more source of the same ChordPro, not a second path.
- The per-device mixer preferences and the Features switch (on by default); breadcrumbs for start, stop, why it
  stopped, and which style kind (built-in or custom, never a name).

### 7. The Backing screen: the groovebox, played

The first place a backing is heard, and the test bench for the voices and the styles: step 1's listening and step 5's
judging happen here, on the S9, an iPhone, and laptop speakers, while it loops.

**Done:** `:presentation:feature-backing`, a main screen among the tools beside the Metronome (route `backing`,
Ctrl / Cmd + its number, its own icon), gone with the Features switch. Its draft (`BackingDraftText`, `BackingDraft`) is
`{key}`, `{tempo}`, `{time}`, a grid starting as `| G . . . | C . . . | D . . . | G . . . |`, and a style of its own,
kept as `UserPreferences.backingDraft` (on the device, never synced or in the library; a new data source would have
taken a constructor parameter the view model has no room for); a draft kept without a `{key}` is in its grid's first
chord's key, written on its next edit. Pinned: the style and time signature pills, a floating pill of Undo, Redo, the
click, and Preferences, then play / stop (the tempo is now a part of its own, `BackingTempoPart`, between Groove and Chart; the click is always
offered, choosing while stopped whether the clicks sound when it starts, since a click alone would count the Metronome
tab's tempo); then the style
picker (the built-ins of the grid's meter, each loaded as a copy, the draft's own style taken out with `withoutStyle`),
the time signature (`{time}` rewritten and the style refitted by beats, `BackingStyle.refitted`), and the key (the
editor's stepper, moving the grid with `{key}`). The step grid: all of a pattern's bars in one sideways row, one
resolution (the coarsest of eighths, triplets, and sixteenths the most tracks divide into), coarser tracks spread and
written back as they were until edited, a track that cannot be edited (strum, unknown instrument, steps not dividing)
shown so and played as written; a tap toggles a drum's hit and opens a melodic cell's dropdown of steps (a drum's on a
long press or right click); the playhead is worked out from `heardBeat` and the tempo. Track
controls: a sheet per track with its mute, solo, and volume (the session's, never written) and its instrument, Add
track, Remove, and a pattern of 1, 2, 4, or 8 bars, picked from a pill's
dropdown beside Add track (`StepGridFooter.kt`); the style writers step 2 left (`withStyle` writing a changed track order,
`withStyleRenamed`, `withoutStyle`). The chord lane: the grid's written bars through the grid writer
(`ChordProGridWriter`: `barsOf`, `withBar`, `withBarAdded`, `withBarRemoved`), the bar heard lit, a bar's sheet
dividing it into parts and a part into halves, each part's chord picked from the keys and the Chords tab's qualities,
Add, Repeat, and Remove bar. Every edit goes into the draft's text and reaches the engine from the next beat, the loop
keeping its place; a UI test (`BackingFlowTest`) plays the draft, lights the step and the bar, picks a chord, and
switches the screen off. Strings in all fourteen languages besides English; the style names are the files' English
ones. Unjudged by ear: the voices and the built-in styles still wait for the owner's listening here, on the S9, an
iPhone, and laptop speakers.

- `:presentation:feature-backing`, its navigation entry and icon (a main screen beside the Metronome), and its draft:
  the ChordPro text of "Where it is stored", kept on the device, starting from a built-in style over a short grid.
- The step grid with the playhead, track add / remove / instrument / mute / solo / volume; the chord lane, a bar per
  cell, split into cells and halves; the tempo, time signature, and key; play / stop and the click. Every edit goes
  through `:libs:chordpro`'s writers into the draft's text and reaches the engine from the next beat, the loop keeping its place.
- A grid writer in `:libs:chordpro` (`grid/`, `explicitApi`): the chord lane's edits (a bar's chords and cells, add,
  remove, repeat) written as a standard `{start_of_grid}`, a grid read from a file round-tripping byte for byte when
  unchanged, and a grid written by it read back the same by `ChordProGridBars` and `ChordProGridPlayback`. Tests as
  step 2's.
- The writers step 2 left: a changed track order, a style renamed, a style removed, each keeping every other line.
- The style picker: the built-ins of the grid's meter, loading a copy. Within the pinned-height budget at 360 × 640 dp.
- Strings in every language; the root `CLAUDE.md`'s product rules gain the screen's line, the packages their
  `CLAUDE.md`s.
- A UI test: the screen plays its draft and lights the step; an edit reaches the engine from the next beat and the progression keeps its place; the Features
  switch takes the screen away.

### 8. Sections, and the groovebox saved

The owner's ask (after playing the groovebox): named sections and repeat marks instead of one endless row of bars, so
the groovebox reads like the chord charts ChordPro players know, and the easiest way both to write a new song there
and to work on the groove of a song that has its chords already. **No new format**: a section is a standard labelled
grid (`{start_of_grid: Chorus}`, `label="…"` where a name could be read as a shape), its repeats the grid's own signs,
which `:libs:chordpro` already reads and plays; so a section written here is what the song view draws, and a song's grids are the groovebox's sections.

**Sections on the groovebox** (the chord lane becomes a chart):

```
 Verse                        ×2 │   a section's head opens its sheet
 ┃: G    │ C    │ D    │ G   :┃   │   one row per written line, bar lines and repeat signs drawn
                          [+]    │   Add bar, at its end
 Chorus                          │
 ┃ C    │ G    │ D    │ D    ┃   │
                          [+]    │
 [ + Add section ]               │   a menu of names: Intro, Verse, Chorus, Bridge, Solo, Outro, Other…
```

- **A draft holds one section or more**, played in order, each with its repeats, then round from the first; one
  tempo, time signature, and style for all of them (the header's). A draft starts with one unnamed section ("Section
  1", a pencil beside it), which naming writes the label of: a label is the player's words, in their language.
- **A section is drawn as the song view draws a grid**: its name over its bars, a row per written line, its bar lines,
  repeat signs, and voltas as written; a bar opens the bar sheet as today. Add bar ends the section's last line, a new
  line once it holds four bars (one row of a chart), so a section written here prints as a chart elsewhere.
- **The section's sheet** (its head, like a bar's and a track's): the name (the usual names as chips, or typed), how
  many times it plays (1 to 4 offered, up to 8 kept: `|:` on its first bar, `:|` on its last, and a count past two, `:| x3`; offered only
  where the section writes no repeat of its own, which stays as written), Duplicate (a copy after it, of the same
  name: the chorus played again is a copy, since a grid has no recall), Move up and Move down, and Remove while
  another is left.
- **Playing lights the bar heard and its section**, a repeated section's head counting the pass (`2 / 3`).
- Every edit goes through `:libs:chordpro`'s writers into the text and is heard from the next beat, the loop keeping
  its place, as every edit on the groovebox is: the grid writer gains a text's sections (each grid's environment,
  label, and bars), and a section's add, duplicate, move, remove, label, and passes, each keeping every other line.
- The controller plays every grid of the text in order (`backingLoopOf` takes all of them, the meter and tempo the
  first's), and the lit bar is matched by its grid too; the song (step 9) plays its grids the same way, which was
  step 10's.

**Built:** the sections, all of the above (`ChordProGridSections` in `:libs:chordpro`, the chart, the section sheet, the
player taking every grid, the click toggle chosen before Play too), sections dragged into a new order, the key over the
chart (read as every song's key is), Undo and Redo (the pill's buttons and Ctrl/Cmd+Z, Shift+Z or Y, over 50 in-memory
texts), Groove over Chart on one page, the Visual / Text toggle (the draft in a file of its own, typing one undo step
per run and heard once it rests; its problems drawn, their reasons on hover), the tempo in the Chart part, pattern lengths of 1, 2, 4, and 8 bars, section kinds picked in
`SectionPickerSheet`, the first hand check's fixes, steps per beat (the second hand check's, below), and saving: the
groove picker a sheet of three tabs (the built-ins, the library's grooves, their namesakes told apart by file name, and
the styles songs define, read at scan time into `Song.backingStyles`), the groove's origin beside the draft
(`preferences/backing-draft-origin.json`) named over the step grid with its `*`, Save (Ctrl/Cmd+S; over a changed file
it asks first, checked under the write lock), Save as new… (Ctrl/Cmd+Shift+S, not on the web; Replace or another name
on a name taken), Save as song…, New groove (a blank style of the grid's meter, the chart kept, one undo step; also in
the picker's header), and Start over in the pill's three-dot menu, the picker's tabs pinned at its bottom as the
Preferences' page buttons are. Edit backing, from the song's menu (not in read only mode or an import preview): the
workbench the groovebox and it share (`BackingWorkbench`) on a `BackingSession` of its own (`SongBacking`), the song's
title over it, a back arrow, and Save (Ctrl/Cmd+S), its working text in `preferences/song-backing.json` (reopened at the
next start where unsaved), Save with `expectedText` (Save over it, or Cancel), Save, Discard, or Cancel on the way
out, a built-in used unchanged named alone (`SongBackingText`), a song with no grid opening on one empty Verse of four
bars (`startingChartOf`, the seam Chart from chords fills), sections added after the last grid's enclosing environment,
the tempo the song's override, its menu New groove and the Preferences alone, and UI tests (Discard, Save keeping every
other line, the changed file, a second start). Chart from chords (`ChordProChartFromChords` in `:libs:chordpro`): a
song with chords but no grid opens Edit backing on its sheet (the sung sections, recalls included, each a switch; each
line's chords with a bars stepper of 1 to 8 from bars per chord, 1, 2, or 4, defaulting to 2; Create writes one
labelled grid per section, a row per line, above the first section into the working text, only Save writing the file;
dismissing keeps the empty Verse), the editor's Grid menu's Chart from chords (the section at the caret, a bar per
chord, after it, one undo step) and Backing style (the first built-in of the song's meter, or the caret put on the song's own style
line), Save as new… on Edit backing (Ctrl/Cmd+Shift+S, the song's style kept as a groove, the song untouched), a
song deleted under Edit backing dropping its working text, and UI tests. **Next:** step 9.

**The owner's rulings after the third hand check (2026-12-08):**

- **Visual / Text names itself where it can**: an icon and its name in each segment where the row has the room
  (measured, never a breakpoint), the icons alone where it has not (360 dp in the long languages), the one growing into
  the other.
- **The style and time signature pills head the Groove part**, under its name at the step grid's margins, scrolling
  with the page; only the transport row stays pinned. Text shows neither, being the whole draft.
- **A section lifted for reordering fades its tone in and out slower** than a setlist's row, its whole card changing
  color; the drag itself stays as quick.

**The owner's rulings after the second hand check (2026-12-08):**

- **The toggle heads the screen.** Visual / Text sits at the start of the top row, beside the pill and play (where a
  list screen has its search and New), and the style and time signature pills get a row of their own under it, the
  whole width theirs (since moved to the Groove part's head, above).
- **Steps per beat, chosen** (built: `StepsPerBeatPicker`, named by the note a step is, quarters to sixteenths): the grid's resolution is worked out today (the coarsest of eighths, triplets,
  and sixteenths the most tracks divide into), so a style written in quarters (Boom-chuck, Waltz) shows spread over
  eighths, and nothing turns a straight groove into a sixteenth or a triplet one. A pill beside Pattern bars, under
  the rows, names the grid's steps per beat and offers what the meter allows (`BackingStyle.resolutionsOf`, gaining
  quarters: 1, 2, 3, or 4 a quarter-note beat in 4/4 and 3/4; a compound meter's own, as 6, 9, and 12 in 6/8), the
  grid opening on the worked-out one as today, quarters joining the automatic choice so a style written in quarters
  shows as written.
  - **One rule for every change**: a step keeps its time where the new grid has a step at that time, and the new steps
    between are filled as a coarser track is spread today (holds after a melodic step, rests after a hit); a step whose
    time the new grid lacks is dropped. So finer (eighths to sixteenths) is heard the same, and coarser or sideways
    (sixteenths to eighths, eighths to triplets) keeps every step on a beat or a shared subdivision. No confirmation
    (the loop is never stopped, and Undo brings dropped steps back, one undo step whatever it rewrites), but the
    dropdown marks a choice that would drop a sounding step, so the loss is never a surprise.
  - The choice is the style's, written as its tracks' steps, so it travels with the file and needs no new attribute;
    a track the grid cannot edit is left as written. A writer in `:libs:chordpro` (`BackingStyle.atResolution`), pure
    and tested both ways, beside `refitted`; breadcrumbs: the steps per beat picked. Swing (step 10) reads the
    resolution so picked.

**The owner's rulings after the first hand check (2026-12-08):**

- **Two things, one page.** The groove (Campfire's own step notation) and the chart (standard ChordPro grids) are
  different outputs, so the screen shows them as two headed parts, **Groove** (the step grid) over **Chart** (the tempo,
  the key, the sections), both in sight on one scrolling page (the owner's, after trying two tabs), under the pinned
  transport (Undo, Redo, the click, Preferences, and play; Preferences becomes the menu once Save
  as song joins it). It must stay as fun as it is: no confirmation, no mode, the loop never stopped by an edit.
- **One toggle for the page, Visual or Text** (the owner's, after trying a toggle per part; built but for the problems
  overlay, whose seam is `BackingTextPane`'s `problems`; no search, the editor's search sheet being its own screen's). "Preview"
  is the wrong word for the file's raw look, and the raw text should be editable: the draft is one ChordPro text that
  every control edits, a song before it is saved, so Text is that file, typed into, not a second thing. **Visual** is
  the groove's step grid over the chart; **Text** the whole draft in the song editor's field, everything the editor's
  text pane has that fits (its highlighting, its search, its formatting keys), every edit through the draft's history
  and heard from the next beat, as a visual edit is. A text the readers cannot make sense of plays what they can read
  and the visual side shows what it understands; nothing is lost, since the text is the truth. Typing never waits on a
  reading of the draft (`BackingDraftReading`, one parse per text): the screen and the player read the text the field
  last held still on, and the reading moves off the main thread only if one parse of a long draft is measured to drop
  frames.
  - **Syntax highlighting, errors above all, shared with the editor** (the owner's): the field, its
    `ChordProOutputTransformation`, and the token cache move from `:presentation:feature-editor` into
    `:presentation:song-view` (moved verbatim first, into packages of their own: done, `ui/chordProField`), so the
    editor and the Backing screen
    highlight one way. The highlighter
    (`ChordProHighlighter`, in `:libs:chordpro`'s `edit/` package) learns the backing lines (`{x_campfire_style}`, `{x_campfire_track}`:
    the instrument, the steps, a track's name) and a grid's cells and repeat signs; and **problems** in the error
    colour, as the editor draws ABC's today: from the backing reader (a track of an instrument Campfire does not
    play, a step it cannot read, bars that do not divide into the style's resolution, a style naming a meter its steps
    do not fill) and the grid reader (a cell it cannot read, a repeat sign left open, a count after text), each with
    its reason on hover. They show in the song editor too, so a song's backing typed by hand is checked there as well
    (problems built: `FieldProblems`, read once typing rests, reasons in a tooltip where a mouse rests).
  - **One home for the shared controls**: `:presentation:song-view`, the highest shared module, which every feature
    sees and which sees the chord pickers and section kinds below it, takes the text field and its highlighting and the
    chart's controls (`ChordLane`, the section and bar sheets, out of `:presentation:feature-backing`), each in a
    package of its own (done: `ui/chordProField` and `ui/chart`), so the roadmap's interactive editor reuses them and
    neither moves twice.
  - **Problems need positions**, which the readers do not report today: `ChordProBacking` reads totally,
    `GridSectionPasses.passesOf` answers null alike for a volta, an inner repeat, an unclosed `|:`, a `:|` with no
    `|:`, and a count followed by text, and `GridWrittenBar` and `GridWrittenLine` carry no text ranges. The step builds
    a problem reader in `:libs:chordpro` (each problem its kind and its character range), run off the main thread per
    text version and drawn as an overlay (built: `ChordProProblems`, drawn as `FieldProblems`), not inside the per-line highlighter, since a problem can
    span lines (a repeat left open, a pattern against its meter). A volta or an inner repeat, which only the section
    sheet cannot write, is no error.
  - **Typing**: a run of typing is one step of the draft's history (50 steps, one text each), and the field's own undo
    is off, so Ctrl / Cmd + Z has one owner; a typed text reaches the player once the typing rests (about 300 to 500
    ms), not on every key, so a half-typed directive never rearranges the loop. The draft is kept in a file of its own,
    as the editor's is (`EditorDraftLocalSource`), not inside the preferences document, which a debounced write rewrites
    whole and which a whole song's text would join under Edit backing.

- **Grooves are saved in the library** (`library/grooves/`, below; the data layer built), so a groove is a thing of its own, used by any
  song. The groove being edited is named over the step grid, **with a `*` while it differs from its saved version**
  (a built-in's or the library's, normalized); **Save** writes it over the library groove it came from (Save over a library
  groove passes the text the screen opened it with, and the repository writes only where the file still holds it,
  checked and written under the write lock, as the song editor's every write passes `expectedText` to
  `SaveSongContentUseCase`; where the file changed meanwhile it asks first, as Edit backing's Save does, and never
  writes over a sync download silently), and a built-in is never written: its Save is **Save as new…** (a name sheet), which the menu also offers for any groove. **Leaving the
  Backing screen asks nothing**, a groove unsaved included: the `*` marks it and the draft keeps it; only Edit backing
  on a song asks on leaving (below).
- **The groove's origin is kept beside the draft**, since the draft is only ChordPro text: a library groove's file name
  or a built-in's id, which the `*` and Save read, cleared by Save as new and by picking another groove. An origin that
  sync deleted or renamed turns Save into Save as new. A sync conflict copy (`folk (2).groove`) and a numbered import
  (`folk_2.groove`) hold the same `name=`, so the picker tells equal names apart by their file names, and Save as new on
  a name taken (compared as `LibraryFiles.isSameLibraryName` does) offers Replace or another name.
- **A section has a kind and a name of its own**: the kind (Verse, Chorus, Intro, …, the editor's section kinds) and
  an optional name ("Verse 2, quiet"). One shared picker serves the Backing section sheet and the editor's Insert
  section; in a song the kind is the environment (`{start_of_verse: label="Verse 2, quiet"}`), in a grid the label alone
  (a grid has no kind of its own), its kind read back from a label that is a kind's name (built: `ui/sections`'
  `SectionPickerSheet`, the editor's Named section beside its one-tap kind buttons).
- Count-in off by default; a sheet's Remove a plain text button; Escape closes the screen's sheets first; a dropdown's
  padding scrolls with it (all built).

**Grooves in the library:**

- `library/grooves/<normalized name>.groove`, one style per file, the style block alone (`ChordProBacking.linesOf`,
  normalized; no `{x_campfire_backing}`). **Not `.cho`**: every release's importer files a zip entry by its extension
  alone (`PrepareImportUseCaseImpl`), so a backup's `grooves/x.cho` would arrive in an older version as a song.
- A `SyncCollection` of its own (`LibraryCollections`, id `grooves`, `role = DOCUMENT`): older versions ignore an
  unknown folder on Dropbox and Drive and drop its index entries only on a downgraded device, settled by content after
  (the survey of 2026-12-08). It counts in the deletion guard. Local storage (`StorageDirectory`, every platform), a
  repository modelled on setlists', the library export and import (a `grooves/` folder in the zip, a review row as a
  setlist has), Delete library, the Android backup rules and `DeviceBackup.isInDeviceBackup`, and every `CLAUDE.md`
  listing the layout (built). **Checked against 5.8.2: it imports a backup's `.groove` entries as empty songs** (its
  importer reads an unknown extension by its content, and an `x_` directive counts as a song's); the owner accepts it,
  an old version given a new backup being rare.
- **A song holds a copy**, never a link: a song using a library groove writes the style block into the file, as a
  picked style is a copy today, so a song shared, exported, or opened in another app still plays as saved. A built-in
  used as it ships is named alone (`{x_campfire_backing: <id>}`), as now. The picker lists the built-ins, then the
  library's grooves, then the styles the library's songs define (deferred from step 2); a name used by a built-in and a
  library groove is the library's in the picker, never in a song, whose own block wins as it does today. Editing a
  library groove changes no song: the picker and Edit backing show a song's style that differs from the library groove
  of its name as the song's own, so picking the library's again is the explicit update. A song naming a style it does
  not define, neither a built-in nor in the library, plays the automatic style, as today.
- Shared links carry a song's own blocks already; a groove alone is not shared.

**Saving, both ways:**

- **The groovebox's menu** (the pill's last button becomes a three-dot menu, now that it has more than one entry):
  **Save as song…**, **Start over** (the starting draft, undoable), and Preferences. Save as song asks for a title and
  writes the draft with a `{title}` (a style still equal to a built-in's written as `{x_campfire_backing: <id>}` alone),
  then opens the song in song details; the draft stays the groovebox's.
- **Edit backing** on a song (its menu, and the groove picker opened on a song in step 9) opens the groovebox on the song: its
  title over it, a back arrow, and Save. The working text is the song's whole file, every writer keeping every line it
  does not edit, so the groovebox changes only the grids, the style, and `{time}`; it is kept in one slot of its
  own, like the editor's draft (surviving a restart), never in the groovebox's slot. Save writes the file and asks first where the file
  changed on disk meanwhile; leaving with changes asks save, discard, or cancel, as the editor does. On a song, the
  sections keep the song's order (no Move), a section added goes after the last grid, the key is shown and not edited,
  and the tempo is the song's per-device override, writing nothing (`ui/playing`).
- **Where a section is added in a song**: `ChordProGridSections.withSectionAdded` inserts only directly after a grid's
  `{end_of_grid}`, so in a song whose last grid stands inside `{start_of_chorus}`…`{end_of_chorus}` a new section would
  land inside the chorus, and nothing inserts before a section. The step builds both: a section added after a grid goes
  after the end of every environment enclosing it, and a chart is inserted at a given line (Chart from chords' chart,
  above the song's first section), each tested on a grid inside a chorus.
- **A song with chords but no grid** opens on **Chart from chords** (the owner's ruling, the backing review), a sheet:
  the song's sections in the order they are sung, recalled choruses included, each with a switch to leave it out, and
  each lyric line with the chords written over it in order (a chord repeated on the next line kept, never merged), each
  chord with a bars stepper starting at a "bars per chord" choice (1, 2, or 4) for the whole sheet. Create makes a
  section of each, named as the song names it, one grid row per lyric line, written together as a chart above the
  song's first section; nothing is written until the groovebox's Save. A song with no chords either starts from one
  empty Verse of four bars.
- The editor: a backing style's lines in the Shortcuts' Grid menu (a built-in's text to start from) and the directives
  reference, and Chart from chords for the section at the caret.
- Strings in every language, breadcrumbs (a section added, duplicated, moved, removed, renamed by kind, its passes; a
  save, a start over), and UI tests: sections play in order and light their bars; Save as song writes a file the song
  view draws with the same sections; Edit backing then Discard leaves the file unchanged; Chart from chords makes one
  section per sung section. Tests besides: a groove's origin and its `*` across a restart, a conflict copy in the
  picker, Save as new on a taken name, and a run of typing in Text mode as one undo step.

**Later, on sections** (step 10): every section its own groove, tempo, and meter (the arranger, below); looping one
section while practicing it.

### 9. In a song

- **A groove per section** (the owner's, 2026-12-08, pulled from step 10; built): on a song's screen nobody needs a
  groove editor, only to pick a groove per section and play, so the arranger and the Backing screen take it now and a
  later lane gives the song screen the picker alone; the full editor stays the Backing screen and Edit backing. In the
  song's one meter and tempo: `backingLoopOf` plays each grid in its own groove (the attribute above, else the song's,
  else the automatic style of the meter; a groove of another meter is not offered and falls back), concatenating the
  grooves' tracks into one loop whose `grooves` and `spans` (`BackingLoopSpan`, per section) say which plays where; the
  lit bar and the pass count are unchanged. The section's sheet gains **Groove** (the groove picker, "Song's groove"
  first, the default, removing the attribute), its head names a groove other than the song's, and the groove part edits
  the groove of the section last opened, or the one picked on a chip row of the chart's grooves over the step grid
  (shown only while there are two, the one heard marked), each with its own origin, `*`, Save, and Save as new. One name
  is one groove: picking a style of a name the draft holds replaces that block wherever it plays. A groove nothing
  plays any longer (its section regrooved or removed) leaves the draft with it. The session's track mix is kept per
  groove.
- **Measured first** (2026-12-08), before this step makes them reachable from every song: rearranging a whole song's
  chart on every edit, and rendering it at the start, on the owner's Lenovo tablet (YT-K606F, SM8250, Android 13: a
  profileable R8 release build compiled speed-profile, 48 kHz) and in a wasm tab (the production distribution in
  headless Chrome 158 on an M4 Pro Mac; the tablet's own Chrome was locked away), the desktop's render being step 1's.
  Charts of 4 sections of 8 bars and of 16 sections (128 bars, five progressions of slash, seventh, and suspended
  chords), one groove for the chart, the draft's own copy (measured before the groove per section above landed); medians
  of 7 to 10 warm runs over two sessions, the range in brackets.
  - **Arranging** (`backingLoopOf` whole, as `BackingPlayer` runs it): tablet 1.4 ms for 32 bars of Folk, 1.1 of
    Boom-chuck, 2.6 at most (Soul); 128 bars 4.5 Folk, 3.4 Boom-chuck, 9.0 at most (Reggae) [3.1–13]; the wasm tab a
    third of that (0.5–1.4 and 1.1–3.8). In 128 bars of Rock: parsing and the grids 1.8, the shape search 0.2,
    `arrangeBacking` 4.4. A built-in named rather than copied reads its file each time: 0.1–0.3 on the tablet, 1–19 ms
    in the tab (a resource fetch). Arranged on a CPU that had idled (as on a tap of Play): 10–23 ms and 44–49 ms.
  - **One edit** (a chord-lane cell or a step-grid step in 128 bars, arranged again whole, then rendered with the
    engine's cache): tablet 3.2–8.3 ms arranging plus 0.3–3.1 rendering; a chord changed under Worship pad renders a new
    held pad, 17 ms [17–27] (the tab 20). 32 bars: 1.5 + 0.2.
  - **The render at start** (a new `AccompanimentRenderer`): tablet 133–138 ms for 32 bars of Boom-chuck or Folk,
    up to 427 (Dance; Soul and Keys ballad 418–422, Bluegrass 358); 128 bars 150–155 Folk and Boom-chuck, up to 496
    (Keys ballad); the wasm tab 10–20% slower (151–486, 167–560). It is the synthesis of the loop's distinct sounds (28–77, 5–14
    million samples with their reverb tails), so it grows with the chords and voices a song uses, hardly with its bars.
  - **Play to the first beat heard** (`Metronome.start` with the engine's cache empty, no count-in): a bare click
    127–169 ms on the tablet, 123–265 in the tab; 32 bars of Folk 265–545 (tab 262–285), 128 bars 305–329 (tab
    284–290); Keys ballad 599–653 (tab 587–686). A count-in does not hide it: the loop renders before the output opens.
  - **Verdict**: arranging stays as it is: on Android, iOS, and the desktop it already runs off the main thread
    (`Dispatchers.Default`), and an edit costs at most a few percent of a beat (300 ms at 200 bpm), so neither a worker
    nor an incremental arranger is needed. On the web `Dispatchers.Default` is the page's one thread: an edit's 1–4 ms
    plus its render fits a frame (16 ms) but for a chord changed under a held pad, one frame late, accepted. The start
    is what costs: 0.3–0.65 s from Play to sound everywhere, so Play shows its pending state (a spinner) until the
    first beat, and on the web the page is frozen for the render (a spinner drawn before it does not turn). Not a
    blocker; the levers, if a song's Play feels slow, are rendering the first bars' sounds first, or the web's render
    in slices that yield to the page.
  - **The scan's styles** (`Song.backingStyles`): no measurable cost on the 3,000-song benchmark (the Mac, 5 runs each,
    with the read and with it taken out: start until listed 0.16 s both [0.14–0.20, 0.15–0.21], import until listed
    13.15 s and 13.22 s). The benchmark's songs hold no style, so it is the case-blind search of every file; a song
    with a style is walked again, the one cost left to it.
- **Built: the backing on a song's screen** (the owner's ruling of 2026-12-08: keep it simple, no groove editor
  there). Every grid heading that plays a chord (a header pill, a lone grid's name, a grid run's fold row) has two chips
  after it, as tall as the heading so no page is added: **play / stop** (the whole song's grids from that section on, one song at a time,
  `SongBackingPlayback`) and **the groove** that grid plays (its own filled, the song's outlined, else "Automatic"),
  which opens the groove picker ("Song's groove" first; Edit backing in its header) and writes the pick into the file
  at once (`withSectionGroove` through `SongTextStore.editSongText`, no undo: song writes have none). The play mark is a
  spinner from the tap to the first beat (arranging and rendering take 0.3 to 0.65 s), the count-in's beat number,
  then Stop; the Backing screen's Play has the same marks (`BackingPlayMark`). The bar heard is lit in the song view,
  crossfading bar to bar, read only by the line's drawing. The song's transposition, capo (`backingPitchOf`), and
  per-device tempo apply, heard from the next beat as they or the text change. A song paged away from stops; Edit
  backing and other screens stop it (`SoundLifetime`); pedal stepping is untouched (auto scroll and following: below).
- **Settled**: the dock got no play button (its chip widths are measured into the page budget); the grid's head is
  where it is read. Read only mode keeps play and hides the groove chips (a lone unlabelled grid is named, chevron-less,
  to hold its play chip); the Backing page (count-in and mix) is on song details' Preferences in every mode while
  Backing tracks is on. Grids are drawn as written; a chart from chords folds as any grid does, nothing folds by
  itself. Stop under sounding clicks: the clicks play on whichever came first (`stop()` keeps the engine where the clicks
  sound on a song, `isClickOfItsOwn`; `hasJoinedClick` decides on the Backing screen). The song-wide groove is changed by
  Edit backing alone. Space on the song's own page stops its backing while it plays, else (where it would not play and
  stop the song scrolling by itself) plays it from the loop's first bar, as that section's chip does, which names the
  key. Not reached: a backing is stopped from another page only by paging back (no key); a library
  groove picked for a section is not marked in the picker when it is reopened.
- **Built: a song charted a grid row over each sung line** (the owner's, 2026-12-09: "they should be able to play the
  entire song's backing"; the shape a PDF chart imports as, one `{start_of_grid}` per row among the lyrics). Every grid
  already played in the song's order; now every one is reached. A lone unnamed row has no heading (one per sung line
  would add pages), so the heading of its section plays it: the lyric paragraph's pill (unnamed, a chevron only) or a
  card's title, which also heads a chorus that is a grid. The section's groove chip picks one groove for every lone row
  in it (each row's start line gets the attribute), so a verse grooves as one; a row with a heading of its own keeps
  its own chips. The lit bar follows into the rows. **Short bars**: in a chart counted a cell to the beat (most bars as
  many cells as the meter's beats), a bar of fewer cells holding a beat on (`| G . |` in 4/4) plays that many beats, the
  engine's bar line and the click's accent coming with it (`Accompaniment.shortBars`, the smallest part of step 10's
  meter map); `| C G |` stays a whole bar. Not reached: the importer writes a named part (`Instrumental`) as a comment
  over an unlabelled grid, and drops the source's tempo, key, and meter line.
- **Built: play from a section, and follow the line played** (the owner's, 2026-12-09). Each play chip plays the song
  from its section's first bar after the count-in, the whole song still the loop (the engine's `Accompaniment.startBar`,
  read only where a loop starts); another section's chip pressed while it plays moves it there at the next bar line, an
  update from the next bar with no count-in (a press during the count-in ends it at that bar line). A song plays once
  (the owner's, 2026-12-09): at the end of its last bar its backing stops by itself as a stop made on that bar line
  would (`Accompaniment.isPlayedOnce`), never round to its start; the groovebox's draft and Edit backing loop. Only the section
  heard shows stop; the one pressed shows the wait until its first bar is heard. While it plays, song details keeps the
  grid line heard in view: the page turned to it as it leaves the page, in one column a calm move bringing it a third of
  the way down once it leaves the band from the top fade to three quarters down; the column's scrolling by itself is
  taken away (disabled, saying why) until it stops, nothing written. The reader moving the song (a drag, a fling, a
  wheel, a pedal or a key) suspends following until the backing enters another section, then it goes back to the line:
  looking ahead is never fought, and scroll events are only observed. The decisions are pure and tested
  (`songSectionPlayStateOf`, `BackingFollow`, `backingFollowTargetOf`), with a UI test (`SongBackingFollowTest`). Not
  reached: a scroll made in one frame with no animation (none of the app's gestures is one) is not noticed as the
  reader's.

### 9b. Sung over a grid, and hidden grids

The owner's (2026-12-09, on 100 Folk Celsius' Ohio, whose every verse and chorus repeats the intro's sixteen bars):
play the whole song without a grid row over every sung line, the chords staying over their syllables; and a grid that
is not shown, for a song with no intro to name. Built.

- **A lyric section names the grid it is sung over**: `{x_campfire_bars: Intro}`, or with a groove of its own
  `{x_campfire_bars: name="Intro" backing="folk"}` (read as a style line's value is: all quoted attributes, else the
  whole value is the name), played several times in a row with `times` (`{x_campfire_bars: name="Intro" times="4"}`:
  1 where absent, unreadable, or below 1, at most 16 as a grid's own count; written only past 1). A directive of its own, since an attribute on `{start_of_verse}` is drawn as the label by
  other programs and an unnamed paragraph has no start line. It belongs to the lyric section it stands in (an
  environment, or the paragraph it heads), cuts nothing, is no custom metadata, and is ignored in a section holding a
  grid of its own. The name is a grid's label, else the name of the section an unlabelled grid stands in
  (`{start_of_intro}`), the first match in the file, any case; a name matching nothing plays nothing. Stored values:
  the directive name and `name`, `backing`, `times`.
- **Only a grid plays, still.** The section borrows the grid's heard bars (repeats expanded), so every duration is
  written, never guessed. The loop is the song's plays in its order (`:libs:chordpro`, the one heard order the loop, the
  song's screen, and the chord lane all read, replacing their three copies): each shown grid at its place, each sung
  section's grid again at the section's place, a recalled chorus sung over a grid playing it again. A play is named by
  its grid's environment and, sung, by the ordinal of its directive in the file, so a grid played twice lights only
  where it is heard.
- **A hidden grid is a progression, not a part of the song**: `x_campfire_hidden="true"` on its start line (a stored
  value; kept by every writer as any attribute, absent when shown). It is not drawn (song details, the editor's
  preview, the PDF; a section left empty by it goes with its heading) and not played at its own place: it only lends
  its bars. So nothing ever plays that the reader cannot see. An older reader, and another program, draws the grid and
  plays it once: more shown, nothing lost.
- **On the song's screen** a sung section has the play chip and the groove chip on its heading, as a section of lone
  rows has (its pill, an unnamed paragraph's chevron-only one, or its card's title). Its groove is the directive's
  `backing`, else its grid's, else the song's; picking one writes the attribute.
- **The chord heard is lit over its syllable, and the page follows the lyric line**: the section's chords in order are
  matched to the grid's chord changes (neighbours of one name merged on both sides); where they match one to one, each
  chord over the lyrics has its bars, lit as a grid's bar is and followed as a grid line is. The matching reads every
  pass of a play. A run of one chord the grid states more often than the lyrics write it (a verse line restarting on
  `[D]` while the bars before it are still on D) is cut where a lyric line starts on it: that chord takes the statement
  opening a pass or a grid row (the last such in the run leaving one for each chord after it), and the chord before
  sounds up to there. Where they do not match, the section still plays and is followed as a whole, nothing lit. This reads the lyrics for display alone; what plays
  is the grid.
- **Edit backing's chart is the song's parts in order**, each with what plays under it: a grid with its bars as today,
  a lyric section as one row ("Verse 1 · sung over Intro", or "no backing"), whose sheet picks the grid (None first,
  the grids whose chords match the section's listed first) and the groove, and has **Times** (as a grid section's
  passes) and **Bars of its own**: a hidden grid named for the section, written directly before it, charted from its
  chords as Chart from chords charts one section, and every section of the same chords sung over it (the way a hidden
  grid is made without typing; built with the chart). A hidden grid is a section like any other
  with an eye-off mark and "Not shown in the song" on its head; its sheet has **Show in the song**, saying when off
  that it is neither drawn nor played by itself. Where lyric sections with no backing have the chords of a grid, the
  chart offers them in one press ("7 parts have Intro's chords: use its bars"), writing the `times` the match
  needs. The Backing screen's own draft has
  no lyrics and is unchanged.
- **The writers keep the names true**: renaming a grid renames the directives naming it, removing one removes them,
  renaming or removing a groove reaches a directive's `backing`, and a groove only a directive plays counts as played.
- **Chart from chords** gains **Show the chart in the song**, off by default: the sections of one chord sequence share
  one hidden grid, named for the first of them, and every such section is sung over it, so a song of seven identical
  parts gets sixteen bars to correct, once. On, it writes the chart above the song as before.
- Strings in every language, breadcrumbs (kinds and counts), unit tests for the reader, the writers, the plays, and the
  matching, and a UI test: a verse sung over the intro plays from its chip, its chord lit and its line followed, and a
  hidden grid is not drawn.

**Built:** the directive (`ChordProBlock.Section.sungOver`, a `SungOver` of name, groove, ordinal, and `times`), the
hidden attribute (`ChordProLine.Grid.isHidden`, `GridSection.isHidden`, `ChordProGridSections.withHidden`), the one
heard order (`ChordProPlays.playsOf`, a `SongPlay`'s `bars` its grid's heard bars `times` over, read by `backingLoopOf`,
`songGridBackingOf`, and the chord lane), the matching (`ChordProSungBars`), and the text side (`ChordProSungSections`:
`sectionsOf` with each `LyricSection`'s `matchingGrids`, `withSungOver`, `withSungGroove`, `withSungTimes`,
`gridNamesOf`; `ChordProOwnGrids.withOwnGrids` for hidden grids written before their sections;
`ChordProSungSuggestions`). The song's screen plays a sung section from its heading's chips (`BackingPlace.Sung`,
`SongSectionGrooves.pickSung`), lights the chord heard over its syllable (`SongSungLines.heardAt`, `SungChordLight`),
and follows its line (`SungLine`); hidden grids are left out of the render sections and the print rows. Edit backing's
chart (`SongChartParts`, `chartPartsOf`, `SungPartRow`, `SungSectionSheet` through `SungSectionSheetHost`, the hidden
head and Show in the song in `BackingSectionSheet`, `SungSuggestionRow`) and Chart from chords' switch
(`ChartFromChordsChoice.hiddenChartOf`, `SongBackingText.openedTextWithHiddenChart`) write through those. Decided in
building:

- The ordinal counts only the directives that took effect (a section holding a grid line has none), the first readable
  directive of a section counts, one read between sections heads the next, an unlabelled grid is named by its
  section's label before its kind, and a recall of a chorus holding a grid adds no play. A section is addressed for
  writing by its index among the sections the file writes once (the parser's own `SectionGroup`s).
- A line is named by its index among its section's lines as written; a recalled chorus is followed to its own place but
  lit in both, sharing the ordinal; the chips go on a section's first piece only. A chord opens a lyric line when it is
  the first chord of its line; a statement opens a row when it starts a written row's first bar on its downbeat; a run
  the lyrics write more often than the grid is left as before.
- The chart leaves recalls out: a recall plays its chorus's directive, which only the chorus's row can write, and the
  chorus's row is lit while the recall is heard. Rows are named as the song view numbers its sections whatever the
  reader's setting ("Verse 2"), an unnamed paragraph by its first words; Bars of its own names its grid that, else
  "Section n", never by the words. "No backing" also covers a name no grid answers to. The sheet offers only grids a
  name finds (an unnamed grid in an unnamed paragraph cannot be sung over); a grid not matching keeps the times set.
- Bars of its own charts a bar per chord and sings over its grid every other part with no backing whose chords are the
  same, line breaks aside; the suggestion offers each part with no backing its first matching grid. Chart from chords,
  hidden, groups the kept parts by their chords (line breaks aside), charts each group from its first part's steppers
  (a later part says whose bars it shares), and falls back to the shown chart where the sheet's sections and the
  song's lyric sections do not line up.

Tests: `ChordProSungSectionsTest`, `ChordProOwnGridsTest`, `ChordProSungSuggestionsTest`, `SongSungLinesTest`,
`ChartPartTest`, `ChartFromChordsChoiceTest`, and the UI tests `SongSungOverGridTest`, `EditBackingSungTest`, and
`EditBackingSavingTest`.

**Considered and left out:** naming a slice of a grid (bars 9 to 16 of the solo), which breaks when the grid is
edited; several grids chained in one section, which a hidden grid of its own says; and a shown instrumental section
composed of other grids, where other ChordPro programs would draw nothing: a part that is read stays written.

**Reaches step 10:** a span is a play, so a sung section's tempo is the one in force at its own place and its meter its
grid's; the directive stands inside its section, so the section edits that must learn to carry `{tempo}` and `{time}`
lines have nothing to carry for it. A song's `chain` has no use left (the lyric sections are the chain), which settles
its drop.

### 9c. Loose ends in a song

What steps 9 and 9b left, and what the owner asked for after playing them (the roadmap's notes of 2026-12-09). None
changes the stored format; each is a change of its own, in any order, before the release.

**Asked for by the owner**

- **Built: the words heard are lit, not only the chord.** A sung section lights the chord being heard
  (`SungChordLight`); the words under it stay plain. The grid gives no timing finer than a chord's statement, so what can be lit truthfully is
  the stretch of words from the chord heard to the next chord (a line's words before its first chord going with the
  statement before), in the lit chord's color, from the same `SungBars` match. A section whose chords do not match its
  grid keeps what it has today: its heading lit, no words. Lyrics-only display gains the most, having no chord to light.
  Built as `SungWords` (each matched chord's stretch, `SungHeard.words`; a chord the grid sounds over the same stretch as
  the one before is never heard, so the words run on past it), drawn by `SungWordsLight` over the line's own text in the
  chord's colour (its `{chordcolour}` where it has one), crossfading with the chord's light, in `SongLineWithChords` and
  `SongLineWithoutChords` (lyrics-only, and a sung line with no chord). Tests: `SungWordsTest`.
- **Built: a section's pill shows how far its bars have played**, so a folded section can be followed: a progress drawn on
  the pill from the bars heard of the section's play over its bars (`SongHeardBar` and `SongPlay.bars`, a sung section
  included), empty while another section plays. It moves bar by bar as the lit bar does, with no animation between
  bars that a tempo change would falsify. `songSectionProgressOf` (tested) counts the bar heard, so the last bar fills
  it; a section of lone rows counts them as one, and a recalled chorus sung over a grid starts again from its first
  bar. Drawn behind the pill's name in the lit bar's colour (`sectionProgress`); a chorus card's title and a lone grid's
  heading have no pill and show none.
- **Edit backing and Edit song become one editor**: built. The song editor's switch reads Text, Preview, and Backing
  (Split, Text beside Preview, where two panes fit; the switch takes a line of its own where its labels would not fit
  whole beside the stepper). Backing is the workbench Edit backing showed (`:presentation:song-view`'s `ui/workbench`):
  Groove, Tempo, and Chart, with the chart's lyric sections, their sheets, and the suggestion row, its Text view gone.
  Every edit there is a whole-text rewrite of the editor's field that keeps the caret, so the editor's undo history,
  Save, leave confirmation, and draft are the only ones; the tempo is the song's `{tempo}`. The song menu's Edit backing
  and the groove picker's open the editor on Backing, the route `song/…/backing` opens it there under the editor's
  address, and Edit backing's screen, its working text slot (`song-backing.json`), and its strings are gone.
- **The Play chip beside a section heading is spaced unevenly**: the gap between the heading, the Play chip, and the
  groove chip, checked on a plain section and on a chorus card, in both directions of writing. Built: a pill or a fold
  row reaches into the column's padding by an offset, which left its chips that much further off than from each other;
  what follows a heading is drawn moved by as much (`HeadingWithPartPicker`'s `headingOverhang`), so every gap is 8 dp,
  a card's title (no overhang) already was.

**Left by the build**

- **The suggestion row's button reads badly** ("Sing it over it", "Sing them over it"). Built: "Use its bars", in
  every language, one string for any count.
- **Built: a hidden grid's chords come after the song's own** in the dock's and the chords sheet's list, since a sung
  section's chords name them already: it adds only a chord its sections do not name, last, and never decides the order
  or a spelling (`ChordProChords.forEachName`).
- **A song's ending is a Stop's**: the last chord rings for about 100 ms and fades over 20 ms. A longer ring-out at a
  song's own end, if the owner finds it abrupt by ear.
- **Built: a chip pressed just before the song's end wins over the end** and plays its section: pressed in the last
  bar it moves the backing there at that bar line; pressed once the end's bar line is rendered (about 100 ms before it
  is heard), at the bar line after, a bar of nothing of the loop between (`MetronomeEngine.endPlayedOnce`).
- **Built: a song edited while it plays so that it becomes shorter than the bar heard ends there**, from the next beat
  as a stop then would, never wrapping round once first (`MetronomeSequencer`).
- **The keyboard shortcuts sheet names Space by the reading setting, not by the song**: a song with no grid still
  reads "play the backing". Built: song details says whether the page it reads has a backing (`SongSpaceBackings`, by
  the screen's id), and the sheet and the system lists name Space by the song on top (`ShortcutFeatures.hasSongBacking`),
  by the Backing tracks switch alone where no song is on top.
- **Undo after Bars of its own, with the section's sheet still open**, may leave the sheet showing the grid that Undo
  removed; not reproduced. A UI test of that order settles it either way. Built (`EditBackingSungTest`): it passes, as
  the order cannot happen: a sheet counts as an overlay, so Ctrl / Cmd + Z is not heard under it (`undoBackingByKey`)
  and the pill's Undo is under its scrim; the bars stay until the sheet is closed, and Undo then takes them away and the
  part's sheet opened again shows no backing.
- **The chips' backdrop on a chorus card** is the card's, so the chips match the other sections' in shape and size but
  not in the color behind them; evened out only if it reads as a difference.

### 9d. The Visual pane: the song edited as it is drawn

The roadmap's interactive editor beside the text, joined with the editor's Backing pane (the owner's, 2026-12-09): the
pane grows from a chart of the song's parts into the song itself, drawn as it reads and edited in place, and its
segment is renamed **Visual** (Text, Preview, and Visual; Preview stays read only). The groove and the tempo stay at
its top, as the Backing pane has them; nothing of a song is stored differently, every edit being written into the
editor's text, one undo step each, with the caret kept, as the pane's edits are today.

- **A lyric section is drawn with its lines and chords**, not only as its row: its head keeps what the Backing pane's
  row offers (Sung over, Times, Groove, Bars of its own, `SungSectionSheet`) and gains Rename (the kinds' chips and
  Other, as a grid's), Duplicate, Repeat (a `{chorus}` recall after it), Move, drag, and Remove, the lane's controls and
  their haptics reused. Moving a section takes its `{tempo}` and `{time}` lines with it (step 10's ruling).
- **A chord** is tapped to open the bar sheet's chord picker (`BarChordPicker`, Previous chord included) with Remove;
  dragged, it moves over another syllable of its line, its first character kept over the column it lands on (the
  chords-keep-their-columns rule); a tap between letters on a line adds one there.
- **A line** is added under another (a sheet with the line's words, the chords then placed by tap); a bar is added to a
  grid as the lane does today. Words are typed on Text: the pane edits chords and structure, never prose in place.
- **Grids** stay the lane they are today, in the song's order among the lyric sections, and Move, which the Backing pane
  left out, comes back now that a lyric section moves too.
- Lit while playing as the song view is (the bar, the chord, and the words heard, step 9c).
- Breadcrumbs for every edit by its kind (never words or chord names), strings in every language, and UI tests: a chord
  picked, moved, and removed; a section renamed, duplicated, recalled, moved with its tempo, and removed; a line added;
  each undone by the editor's Undo.

**Built** (`ui/visual`, `:libs:chordpro`'s `ChordProSongBlocks` and `ChordProLyricChords`), with these decisions:

- The pane draws the text's blocks in the order it writes them (a section written once, a `{chorus}` between
  sections), so a recall is a part of its own, moved and removed as one; its sheet has no name and no Repeat. A block
  holding a grid and lyric lines is drawn as its grids, its words left to Text.
- Rename writes a kind as its environment with no label (the song view names it in the reader's language); Other is a
  label in the kind picked, else the one the section is, else a verse; a paragraph renamed becomes an environment.
- Repeat is offered for a chorus only, as `{chorus}` recalls a chorus alone.
- Add line is under a section's lines, after its last; a line between two others is typed on Text.
- A line the text continues over several (`\`) is drawn, never edited in place.
- The pane is still offered only while the Backing tracks are on, as the Backing pane was.

### 10. Fills and feel

- **More drum sounds**, synthesized like the rest: low, mid, and high toms, a crash, a ride, a shaker, a tambourine, and
  a cowbell, each a new instrument id (a stored value, never renamed) and golden-checksummed.

  **Done, but the listening:** `lowtom`, `midtom`, `hightom`, `crash`, `ride`, `shaker`, `tambourine`, and `cowbell`
  (`BackingInstrument`, after `clap`), on General MIDI keys 45, 47, 50, 49, 51, 82, 54, and 56 (`DrumSynthesizer` also
  takes 41, 43, 48, 57, 59, and 70). Toms: a sine settling from a third above 95, 135, and 190 Hz within 25 ms, dying
  over 0.25, 0.2, and 0.16 s, with a stick's click, 0.7. Crash: the hats' metal under more noise, through one
  difference, over 0.55 s, 0.45. Ride: the metal twice differenced, a 40 ms ping onto a 0.6 s wash, with bell partials
  at 2,960 and 4,370 Hz, 0.35. Shaker: noise band-passed at 5.5 kHz, swelling over 8 ms, gone over 30 ms, 0.3.
  Tambourine: noise band-passed at 7.5 kHz, three rattles 20 ms apart, over 0.1 s, 0.4. Cowbell: the click's recipe at
  the machines' 540 and 800 Hz, over 90 ms, 0.45. A golden checksum per drum (`DrumSynthesizerTest`); the groovebox
  offers them in Add track and the track sheet. No built-in style plays them; **unjudged by ear**: heard by Add track
  on the Backing screen. A version before them plays such a track muted and writes it back as it was.
- **Built: tempo and meter per section, the engine** (the owner's, 2026-12-08: built before the release, with the grooves
  per section below). The `Accompaniment` names its tempo and meter map (`spans`: `AccompanimentSpan`s, each a first
  bar, a signature, and a bpm; a bar none covers plays the pattern's own); the loop indexes beats by each bar's own
  beats; the sequencer switches its timing at a span's first bar (the beats, their accents, and the frames of their
  ticks), the count-in counting in the span of the bar it leads to; `MetronomeBeat` carries the bar's `timeSignature`
  and `bpm`, which the step grid's playhead moves by; an update from the next beat keeps its place across the map (a
  meter shorter than the beat reached passing the bar line); a loop played once ends at its last span's end, the bars
  after it in that span's meter and tempo. `BackingPlayer.loop` gives the map in its accompaniment instead of one tempo
  and signature, the arranger naming one span (the first grid's) until the bullet below. Tested on virtual time
  (`MetronomeSequencerSpanTest`, `MetronomeAccompanimentTest`): a change of meter and tempo at a span's bar line, the
  wrap from the last span to the first, the count-in in the first span's, an update across spans, and a loop played
  once ending at its last span. A span in a signature other than the pattern's clicks that signature's default
  accents; the arranger bullet decides whether it carries the player's own.
- **Built: tempo and meter per section, the arranger** (the owner's, 2026-12-08: "a mini DAW without recording"). The groove
  per section is built (step 9, the start line's attribute, decided 2026-12-08); what stays is a section's own tempo and
  meter, reaching the engine at the section's first bar (one clock, the click following, as a song's later tempo does),
  `backingLoopOf`'s spans gaining each its tempo and meter, the picker then offering a section the grooves of its own
  meter. To settle first: `{tempo}` and `{time}` are standard directives and cannot move into the start line, so a
  section's tempo and meter are lines before its grid, which Move, Duplicate, and Remove leave behind; either the
  section edits learn to carry the directives standing directly before a start line, or the tempo and meter take
  attributes too. Decided (the owner's, 2026-12-09): the section edits carry them, the standard `{tempo}` and `{time}`
  lines standing directly before a start line moving, duplicating, and going with their section, so other ChordPro
  programs still read them. Built as `ChordProSectionTimings` (every edit keeping every other section in the tempo and
  meter it played in, by lines of its own where needed; the section opening the song has none, its tempo and meter being
  the song's), each play of `backingLoopOf` in its grid's `{time}` and the `{tempo}` in force at its place (a sung
  section too), a span at its first bar where either changes, a groove only where it fits the play's meter. The
  section's sheet sets both (the song's tempo stepper and a time signature pill, after Show in the song and before the
  Groove, in the scrolling column, so the pinned height stays the header's), its head names them, its groove picker
  offers its meter's grooves, and the lit step counts the beat's meter. A song's per-device tempo scales every later
  tempo by its ratio, as the click does.
- **Parts and the chain: dropped** (decided in step 10, the default of the 72nd review standing): a section picks its
  own groove (step 9) and a song's sections are played in their order (9b), so a style's parts and the chain naming
  their order have no use the arranger does not cover. Neither was ever read or written: no reader is removed, and a
  file holding them (several style lines of one name, a `part` or `chain` attribute) plays its first style line's
  tracks, the others kept, renamed, and removed with it, an attribute kept as written (`ChordProBackingStyleWritersTest`).
- **Built: fills**: a one-bar fill per style, played in a section's last bar before another groove or section begins
  (the defaults taken in the 72nd review, kept):
  - **Membership is closed**: a style is its style lines and track lines, nothing else. Swing is an attribute of the
    style line (`swing="0.6"`); a fill is a track header word (`kick fill:`, which a reader that does not know it takes
    for a muted track of an unknown instrument; no release ships before step 10, and 5.8.x ignores every `x_` directive).
    No new `x_campfire_*` directive joins a style, so nothing joins `ChordProMetadata.custom` and no writer can orphan a
    line.
  - **No version marker**: what a later version adds degrades to "plays less, loses nothing" for an older reader, or
    takes a new directive name (`backing/CLAUDE.md`, "Later versions").
  - **The track sheet keeps its instrument row** for a track of an unknown instrument, so a typed `kik:` stays fixable;
    a fill's header (`kick fill:`) shows the name the user would be overwriting.

  Built as `BackingTrack.isFill` / `fills` / `fillOf` over the reader's unchanged model (name `kick`, instrument
  `fill`), so every writer handles a fill as the track line it is (`ChordProBackingFeelTest`). The arranger plays a
  groove's fills, each its first bar, in the last bar of every play heard (before the next play or the loop's wrap; a
  play of one bar plays none), in place of the track each fills, the other tracks playing on (`fillBarsOf`,
  `isHeardIn`; a song played once ends on its fill). A fill of no track (`crash fill:`) plays alone there. The
  groovebox (decided here, kept simple): a track's sheet has a "Fill in a section's last bar" switch, which writes the
  track's first bar as its fill right after it (off takes it away); the fill is a row of one bar under the grid's first,
  headed "Kick fill", its sheet with no instrument (its track's); removing or re-instrumenting a track takes its fill
  along. A track of an unknown instrument is headed by its header as written. `ChordProProblems` marks a fill's
  instrument where Campfire does not play it.
- **Built: strum patterns on the step grid** (the owner's, 2026-12-08): a step track could not say a stroke's
  direction, so a guitar's D-DU-UDU was only downstrokes, while a song's strum row (`|S`) plays its upstrokes softer
  and its muted strokes as a chuck. The stored tokens are `u` (an upstroke, `BackingStep.Upstroke`) and `m` (a muted
  stroke, `MutedStroke`), lowercase only so `U` and `M` stay a later version's; struck as `strumSoundsOf` strikes the
  strum row's `u` and `x` (`UP` and `MUTED` emphasis: softer and from the top, a 40 ms chuck), offered after the whole
  chord in a guitar's, ukulele's, mandolin's, and banjo's cell dropdown. An older reader keeps them as steps it cannot
  read (`ChordProBackingFeelTest`). **Decided: the chord lane does not show or edit a grid's strum row, and Add track
  offers no `strum` track**: a strum is written in steps now, so a `strum` track has no use on the groovebox; one
  written by hand still plays the strum row and stays "not editable here".
- **Built: swing**: `swing` on the style line, the off-beat's delay as a share of a triplet's (`swing="0.6"`, 0 to 1,
  `BackingStyle.swing` in hundredths; written only where it swings, rewritten with the meter; an unreadable one is
  straight), so 1 is the triplet's long-short. The arranger moves every off-beat step at the style's resolution (every
  second step where a beat holds an even number of them: eighths or sixteenths; triplets and quarters stay straight)
  later, a sound's start and end alike (`BackingSwing`, `canSwing`), humanizing after it. The groovebox's control is
  the shared `Stepper` beside the time signature pill ("Swing 60%", a tenth a press, reset to straight, a run of
  presses one undo step), folding away where the resolution cannot swing.
- **Built:** strings in every language, breadcrumbs (`Backing track fill added` / `removed`, `Backing swing set: <n>`),
  and UI tests (`BackingFeelTest`): a fill switched on plays in the last bar before each section changes, swing moves
  only the off-beats, and a strum upstroke is picked from a cell's dropdown; the grids played in order lighting each
  grid's bars is `BackingSectionTimingTest`'s. A part switched on the groovebox went with the parts.

## Estimate

In agent time, calibrated on steps 2 and 3 (about 26 and 19 minutes, pure library code with tests); UI steps cost more
(strings in every language, UI tests, the dock). The owner's listening (voices, reverb, and styles on the S9, an iPhone,
and laptop speakers) comes on top, on the groovebox once step 7 lands.

- **The groovebox playing** (steps 4 to 7), built-in styles only: 4 to 5.75 hours, about 3.5 to 5 hours by the clock
  with steps 4 and 5 run in parallel.
  - Step 4, the arranger (chord changes inside a bar included): 40 to 60 minutes. Step 5, the built-in styles: 15 to
    25 minutes. Step 6, the controller: 45 to 60 minutes. Step 7, the groovebox and the grid writer: 1.75 to 2.5
    hours. Fixes after the hand check: 30 to 60 minutes.
- **Sections and the groovebox saved** (step 8): 6 to 9 hours more after the rulings of 2026-12-08: the two parts and
  their previews (1.5 to 2), section kinds shared with the editor (1 to 1.5), grooves in the library with sync, backup,
  and import (2 to 3), saving with the leave confirmation, Save as song, and Edit backing (1.5 to 2.5).
  - The Visual / Text toggle: the shared field moved, the problem reader, and the typing history: 2 to 3 hours more.
- **In a song** (step 9): 1 to 1.5 hours more, the controller and the arranger already serving it (the groove per
  section built).
- **Sung over a grid, and hidden grids** (step 9b): built (estimated 2.5 to 4 hours: the format and the plays, the
  song's screen, then Edit backing's chart).
- **Loose ends in a song** (step 9c): the words lit, the pill's progress, and Edit backing joined with Edit song are
  built; what is left is small.
- **The Visual pane** (step 9d): built (estimated 4 to 6 hours: the blocks and chord edits in `:libs:chordpro`, the
  pane and its sheets, then its UI tests).
- **Fills and feel** (step 10): 3.5 to 5.5 hours more, the arranger (grooves, tempo, and meter per section) the most of
  it, then fills; the new drums need the owner's listening on top.
  - The engine's tempo and meter map (the loop, the sequencer, the beats, the playhead, the click, and the count-in over
    it): 1.5 to 2.5 hours more.
