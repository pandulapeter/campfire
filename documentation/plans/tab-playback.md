<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: tabs in the backing

**Status:** planned, nothing built. A `{start_of_tab}` block heard as part of a song's backing: its notes on a plucked
voice at their place in the song, the band under the chords named over its staff, lit and followed as a grid is.
Builds on the backing (`ui/backing`), whose song playback and sung sections it extends; `ui/` is the
`com.pandulapeter.campfire.presentation.ui` package, in whichever `:presentation` module holds it, as in the root
`CLAUDE.md`.

**Since written** (checked again against c8442c97b, 2026-12-10): the backing's tempo and meter per section (its meter
map), fills, and swing are built, so what this plan said waits for them applies from the start, and a tab of another
meter than the song's plays in its own (below); Edit backing is now the song editor's Visual pane. A song's backing
plays once to the end of its last bar and stops (`Accompaniment.isPlayedOnce`), while a tab's chip off the song's order
still loops it. A sung section takes as many passes as its chords where it writes no `times`, a section is bound by its
label alone to a hidden grid, and `none` is a reserved name. The ABC plan (`abc-playback.md`) changes `SongPlay` too:
whichever lands first makes its source sealed (step 2), and the other adds its case to it.

## Feasibility

**Feasible; no blocker.** The engine, the voices, and the tab reading it needs exist; what is missing is one reader
(time from columns) and one more kind of play.

- **The engine plays any pitch at any tick**: an `AccompanimentHit` is an `InstrumentHit` (MIDI notes, a duration in
  milliseconds, a level, an `InstrumentVoice`) at a tick of `Accompaniment.TICKS_PER_BEAT` = 480 a click
  (`:libs:metronome:api`, `model/`), so eighths, triplets, and sixteenths of any meter land exactly. The plucked voices
  a tab is written for are there (`GUITAR`, `BASS`, `UKULELE`, `MANDOLIN` with its course partners, `BANJO`). A single
  note is one distinct sound rendered once (0.1 to 0.5 ms on the desktop, step 1's note), whatever its lengths and the
  tempo (a sound is keyed by voice and notes; level and length are applied as it is mixed, and an update renders its new
  sounds one at a time while the old loop plays on), so a solo of thirty pitches adds little. **Nothing new in the
  engine.**
- **A tab's pitch is already read**: staff lines (`ChordProTokens.isStaffLine`), systems (`ChordProTabWrapper.systems`,
  `barColumns`), fret positions (`ChordProTabTransposer.fretRanges`, ASCII digits only, repeat counts left out), string
  names (`ChordProStaffNames.staffPrefix`), and each system's tuning in real octaves (`ChordProTabRetuner.readSystem`,
  private today: a named staff, else the standard tuning `TabPlayer.assumedTuning` picks, null where nothing says).
- **The drawing can be addressed**: a tab is drawn on its monospaced columns (`TabEngraving`, `TabStaffGeometry`), so a
  bar and a moment (a column where a note starts) have a place on the page. The drawn tab is moved to the player's
  instrument and cut into rows, but moving keeps every bar line and every moment in order (`ChordProTabColumns` widens a
  column, never merges two), so the heard bar *k* and moment *i* are the drawn bar *k* and moment *i*.
- **What the engine cannot do**: glide a pitch (bends, slides, vibrato) or sound a harmonic. Those are played without
  the glide or not at all (below); no synthesis is added for them.
- **Real tabs, measured** (the rule below run by a throwaway script over every tab block): the owner's debug library
  holds 331 songs, 3 with tabs (7 blocks). **33 of 34 bars read**: Amazing Grace's picking pattern 6 of 6 (3/4, six
  eighths a bar at columns 1, 3, …, 11 of 13), House of the Rising Sun's five instrument versions 5 of 5 each (6/8,
  the bass's two notes a bar as dotted quarters), Poison's riff 10 of 11 (4/4 assumed, eighths, `4h5` read), its last
  bar (`|--7--|`, one chord in five columns) ambiguous and silent. The UI tests' songs: The Long Road North's Intro riff
  0 of 4 (nine slots of two columns in a 4/4 bar: one onset is a column off) and its Solo 4 of 8 (its second system is
  that intro again); the one-chord and bar-less tabs of Shir Hamusika and The Music Song silent. So a carefully written
  tab plays, and a sloppy one is silent rather than wrong.
- **What real tabs are for**: of the three, two are picking patterns shown once for the whole song (Amazing Grace,
  House of the Rising Sun), one an intro riff (Poison). A tab played at its place by default would put six bars of a
  demonstration in front of Amazing Grace's verses; so playing in the song is asked for, not assumed (below).

## Decisions

### What plays

- **Only what is written plays, still.** A tab writes pitch exactly and time only by column, so time is read the way
  the tab convention writes it, and a bar the columns do not settle plays no notes:
  - **Bars** are the spans between a system's bar lines, each a bar of the meter in force at the tab's first line (the
    grid's rule: one `{time}` and `{tempo}` a play). A system with no bar line is one bar.
  - **Moments** are the columns where a fret number starts on any string of the system (a two-digit fret's first
    column); letters between them (`h`, `p`, `/`, `\`, `s`, `b`, `r`, `~`) are techniques, never moments.
  - **A bar is read on a lattice**: *n* steps (a division the meter offers, the groovebox's `BackingStyle.resolutionsOf`:
    1 to 4 a beat, a compound meter's own) of *s* columns each, starting at the bar's first or second column (one pad
    dash after the bar line, as tabs are written), filling the bar to within one step. Every moment must sit on a step.
    The coarsest *n* that places every moment is taken; **where two placements of that *n* disagree on any moment's
    time, the bar is unreadable**. Amazing Grace: *n* 6, *s* 2, from column 1, in 13 columns.
  - **An unreadable bar plays no notes** but keeps its length and its chords, so the band and the count go on and the
    editor marks it (`ChordProProblems`); **a tab with no readable bar has no play chip**.
- **A note rings to the next note on its string, else to its bar's end** (the voice's release then dampens it). A
  hammer-on, a pull-off, a slide's target, and a bend's or release's target are struck softer at their own moment
  (legato, no glide); a muted `x`, a harmonic (`<12>`), and a ghost note's parentheses play nothing: less, never wrong.
- **A repeat is read where it is unambiguous**: `x<n>` after a system's last bar line (already a count to
  `fretRanges`) plays the system *n* times, and a `|:` … `:|` pair inside a system plays its bars twice, as a grid's
  simple repeat does. Voltas and anything else are plain bar lines, marked.
- **The tab is heard as written, on its own instrument**: pitch from its own tuning (`readSystem`'s), the voice its
  instrument's (`TabTuning.instrument`: guitar, bass, ukulele, mandolin, banjo; a seven- or twelve-string is the guitar;
  another instrument, or a tuning nothing settles, makes the tab silent). Frets count from the capo, as the song's shapes
  do, so the song's capo and transposition move it exactly as they move a grid (`backingPitchOf`, `ui/playing`'s rule),
  in the octave written. The page shows the tab moved to the player's instrument, sometimes an octave away; the notes
  and their order are the same, so the light follows.
- **Of a group of tabs for several instruments, the one shown plays** (`ChordProTabs.select` with the reader's
  `TabPlayer.selectors`): the reader hears the part they are looking at. A keyboard or a violin, which hides tabs,
  hears the tab `select` falls back to (guitar), nothing lit. This is the one place the player's instrument changes
  what is heard; the band is still voiced for the standard guitar.
- **The band under a tab plays only the chords named over its staff.** A name takes effect at the first step at or after
  its first column within its bar (names stand on the pad dash, Amazing Grace's and Poison's alike); a name repeated
  is no change. The band is the tab's own groove where it names one, else **none**: the song's groove strumming under a
  picking pattern or a riff doubles it, so a tab is heard alone (with the click, if on) until a groove is picked for it
  on its chip. A tab with a groove and no names plays it as a chordless grid does: the drums alone.
- **The mixer gains a Tabs row** (`BackingMixKind`, a stored id `tab`), the cheap answer to "I play the riff myself";
  the band's plucked strings stay on the `guitar` row.

### Where it is stored

- **One `x_` directive inside the tab**, the way `{x_campfire_over}` lives inside its section:
  `{x_campfire_tab: play="true"}` plays the tab at its place in the song, and a `{x_campfire_groove: <name or built-in
  id>}` line inside the tab names its groove, as in a grid (already a reference wherever it stands, `BACKING_FORMAT.md`).
  Read as a style line's value is; stored values: the directive name and `play`; each written only where it says
  something, the play line as the tab's first line and the groove line after it. A directive and not an attribute on `{start_of_tab}`: ChordPro's reference
  implementation drops a tab's label beside any attribute but `cc` and `name` (the root `CLAUDE.md`), and every program
  ignores an `x_` directive completely, so a tab block stays free text everywhere else. An older Campfire ignores it:
  it plays less and loses nothing.
- **A tab without `play` is shown and not played at its place**: a demonstration (Amazing Grace's picking pattern) by
  default, since most tabs met are one, and no song's backing changes until its file says so.
- **Its chip still plays it**: a tab not in the song loops alone from its chip (its bars, its groove, its count-in), a
  learner's loop of the pattern; a tab in the song plays the song from there, as a grid's chip does. Same reader, same
  arranger, one play in the loop instead of the song's.
- **A lyric section may be sung over a tab**: `{x_campfire_over: Riff}` finds a grid by that name first, else a tab
  labelled so (step 6); its chords over the lyrics are matched to the tab's named chords, as to a grid's.
- Nothing of a tab's backing is a preference, but the Tabs row of the mixer.

### Where it is played

- **A tab's heading** (its label's fold row, or the "Tab" heading of a paragraph of one tab) gets the play chip and the
  groove chip, as a grid's (`GridBackingControls`); read only mode keeps play. The played tab's chip names the song's
  section as a grid's does; a tab heard lights **its bar and its moment**: the bar as `GridBarLight` lights a grid's,
  and the frets of the moment heard in the chord colour, worked out from `heardBeat` and the tempo as the groovebox's
  playhead is (`StepPlayhead`), never reported per note. Following, play from here, Space, and the move at the next bar
  line work unchanged, the tab being one more play.

### Left out

- **A tab as a groove** (the picking pattern applied to every chord of the song): a pattern's notes are one chord's
  fingering (Amazing Grace's G picks the low E, its C the A string), and turning them into roles that fit other chords is
  a guess of which string is the root's. The groovebox writes a picking pattern as roles already (`R . 5 . 8 . 3`);
  playing the pattern alone in a loop (above) is the use a demonstration has.
- Bends, slides, and vibrato as glides; harmonics; palm-muting and let-ring lines; rhythm written under the staff
  (stems, `q e s` letters, counts) and tabs whose spacing is not even: all silent where they decide timing, played
  plain where they only colour a note.
- Editing a tab's notes on the Backing screen: the editor's text and Tab button stay its way in.

## Where it hooks in today

- **Tab text**: `ChordProLine.Tab` (`text`, `continuesEnvironment`, `label`, `selector`, `notice`); runs and systems
  (`ChordProTabs.runsOf`, `ChordProTabWrapper.systems`, `barColumns`); frets (`ChordProTabTransposer.fretRanges`,
  `fretNumbers`, `chordWords` for the names over the staff); tunings (`ChordProTabRetuner.readSystem`, `StaffSystem`,
  `instrumentOf`); `TabPlayer`, `TabTuning` (`model/`). Unlike `ChordProLine.Grid`, a tab line has no `environment`
  ordinal, which a play needs to be named by.
- **Plays**: `ChordProPlays.playsOf` and `SongPlay` (`grid: PlayableGrid`, `sung`, `groove`, `times`, `bars`), read by
  `backingLoopOf`, `songGridBackingOf`, the chord lane, `shortBarsOf`, and `ChordProSungBars`; `gridNamed` for
  `{x_campfire_over}`.
- **Arranging**: `arrangeBacking` over `GridPlayedBar`s (`chordSpans`), `BackingLoop` with `grooves` and `spans`
  (`BackingLoopSpan`), `BackingPitch` and `backingPitchOf`, `BackingMixKind`, `BackingSource`.
- **The song's screen**: `BackingPlace` (`Grids`, `Sung`), `headedBackingPlace`, `GridBacking` and `LocalGridBacking`,
  `GridBackingControls`, `GridBarLight`, `SongHeardBar`, `SongRows.gridLines`, `BackingHeardLine`; the tab drawing
  `SongTabBlock`, `TabStaffLines`, `ChordProTabWrapper.wrapLines` (rows of `TabRowLine`, which say nothing of the source
  columns they came from).
- **Writers**: `ChordProSungSections` (the model for a directive inside a block), `withSectionGroove`, the grid
  relabel's carrying of `{x_campfire_over}`; problems in `edit/ChordProProblems` drawn by `FieldProblems`.
- **Edit backing's chart**: the parts in order with what plays under each (step 9b's chart rows).

## Steps

### 1. The reader (`:libs:chordpro`, `tabs/`, `explicitApi`)

- `ChordProLine.Tab.environment` (the tab environments counted from 0, as a grid's), and `{x_campfire_tab}` read into
  the tab (`play`, and its groove line), kept out of `ChordProMetadata.custom` and never drawn; the serializer's round trip held.
- `ChordProTabPlayback.tabsOf(song, player)`: each tab environment as a `PlayableTab` (environment, label, selector,
  instrument and tuning, `isPlayed`, `groove`, the `{tempo}` and `{time}` in force, its heard bars with repeats
  expanded), each `TabPlayedBar` its moments (a fraction of the bar; each note its string, MIDI pitch, and whether it is
  struck or legato), its chord spans as a `GridPlayedBar`'s, and whether it is readable. `readSystem` and the tuning
  logic opened to it, not copied.
- Tests: the lattice on every real tab above (Amazing Grace, House of the Rising Sun's five, Poison with its last bar
  unreadable, The Long Road North's intro), a bar of two equal readings and one of two disagreeing ones, each technique,
  a two-digit fret, a system with no bar line, `x3` and `|: :|`, chord names on the pad dash and between steps, an
  unnamed staff, a tuning nothing settles, a selector group.

### 2. The plays (`:libs:chordpro`, `grid/`)

- `SongPlay` plays a grid or a tab (a sealed source: `PlayedGrid` / `PlayedTab`, which the ABC plan's tunes join as
  `PlayedTune`, `bars` the band's chords either way,
  a tab's notes beside them), in `playsOf(song, selectors)`: a played tab at its place, of a group only the one
  `select` keeps. Every consumer reads `bars` as today; `shortBarsOf` never shortens a tab's bar.
- Tests: Amazing Grace's tab (not played) and its hidden grid's verses give the verses alone; with `play="true"` the
  tab's six bars first; a selector group plays the reader's; the ordinal of each play stays unique.

### 3. The arranger and the mix (`:presentation:music`, `ui/backing`)

- `arrangeTab`: a tab's notes as one engine track on its instrument's voice, ticks from the moments, durations to the
  next note on the string or the bar's end at the tempo, legato softer, the song's pitch (`BackingPitch`) applied,
  humanized as every track (later only); the band from `arrangeBacking` over the tab's chord bars in its own groove, or
  none. `backingLoopOf` takes the reader's selectors in `BackingSource`, and a source of one tab alone (its chip off the
  song's order). `BackingMixKind.TAB` and its row in `BackingSection` (strings in every language).
- Tests: Amazing Grace's first bar's six hits at ticks 0, 240, …, 1200 of 3/4 at the right pitches; a 6/8 tab's span
  between two 4/4 sections; capo and transposition; a mandolin's partners; no band without a groove; drums alone over a
  nameless tab with one; the Tabs fader touching only the tab's track; the same input giving the same hits.

### 4. Writers and problems (`:libs:chordpro`, `edit/`)

- `withTabPlayed(environment, isPlayed)` and `withTabGroove(environment, groove)` writing, editing, or removing the
  directive as the tab's first line and the groove line after it, every other byte kept; a groove renamed or removed
  reaches its groove line, as it does already; a tab
  relabelled carries the `{x_campfire_over}` naming it.
- Problems: an unreadable bar (its range, "the notes of this bar fall on no even division of the bar"), a tuning nothing
  settles, a repeat Campfire plays plainly; strings in every language. The highlighter learns `{x_campfire_tab}`.
- Tests: write twice changes nothing; a tab inside a verse; problem ranges on Poison's last bar.

### 5. The song's screen (`:presentation:song-view`, `:presentation:music`)

- `BackingPlace.Tab(environment)` from a tab's heading in `headedBackingPlace`; the chips; `SongHeardBar` naming a tab;
  `ChordProTabWrapper.wrapLines` saying each row's source column range, so the bar heard is found in the drawn rows;
  the moment's frets lit (`TabMomentLight`, beside `GridBarLight`); `SongRows` giving tab rows to `BackingHeardLine`.
  The groove picker writes through `withTabGroove`; "Play in the song" and "Not played in the song" in the chip's
  groove sheet header write `withTabPlayed`. Breadcrumbs: a tab started, alone or in the song, its readable and
  unreadable bar counts, never its content.
- Tests: the light's column ranges through a retuning and a wrap (pure); a UI test (`SongTabBackingTest`): Amazing
  Grace's tab plays alone from its chip and lights its moment; marked played, the song's backing starts with it and
  follows into the verses.

### 6. Edit backing's chart, and sung over a tab

- The chart lists a tab at its place: its name, "tab", its bars drawn as a grid section's (the chords named, notes not
  edited), its sheet the groove, **Play in the song**, and nothing that would write its notes.
- `gridNamed` falls to a tab of the name; the sung matching reads the tab's named chords, its automatic times
  included; the sung section's sheet lists tabs among the grids to be sung over. A section is bound by its label alone
  only to a hidden grid, never to a tab; a tab labelled `none` is never sung over; the editor's problem for a name that
  finds no grid or groove finds tabs too.
- Tests: the chart's row for each real tab; a verse of Poison sung over its riff plays it and lights its chords.

### 7. Documentation

- The root `CLAUDE.md`'s product rules (a tab plays where its file asks, as written, silent where its columns do not
  say when), `chordpro/tabs`, `grid/`, `ui/backing`, `ui/tabs`, and `songView` `CLAUDE.md`s.

## With the backing's meter map (built)

- **A tab is a span like any play**: read in the meter and tempo in force at its own first line (the `{time}` and
  `{tempo}` before it, the reader's rule), so a tab in 6/8 inside a 4/4 song switches the click at its first bar and
  back after it. Its groove, where it names one, plays only if it fits that meter, as a grid's. Tested in step 3.
- **Swing**: a tab's off-beat moments swing with the groove under it (one feel for the band and the riff); a tab with
  no groove plays straight. The rule is written here, with the tab in its tests.
- **Strum tokens**: none needed by a tab; the muted stroke's 40 ms chuck is the sound a muted `x` would take if it is
  ever played.
- Fills: a section's last bar before a tab may fill as before any other span; nothing more.

## Ruled by the owner (2026-12-09)

Each as recommended:

1. **A tab plays at its place only when its file says `play="true"`**: two of three real tabs are demonstrations, and
   no song changes until its file does.
2. **The stored names** are `{x_campfire_tab}` with `play`, and the tab's `{x_campfire_groove}` line, never renamed.
3. **No band under a tab** until a groove is picked for it.
4. **Of several instrument versions, the one shown plays.**
5. **An unreadable bar is silent alone**, marked in the editor; the rest of the tab plays.
6. **The moment heard is lit**, not the bar only.
7. **A tab's chip off the song's order loops the tab alone.**
8. **Sung over a tab is in the first version** (step 6's second half).

## Estimate

In agent time, calibrated on the backing's build (its format and engine, pure library code with tests, took about 26 and
19 minutes; UI steps cost more: strings in every language, UI tests); step 9b, of a similar shape, was planned at 2.5 to
4 hours.

- Step 1, the reader: 45 to 75 minutes (the lattice, the techniques, the tuning opened, the real tabs as tests).
- Step 2, the plays: 40 to 60 minutes (a sealed source through every consumer of `SongPlay`).
- Step 3, the arranger and the mix: 40 to 60 minutes.
- Step 4, writers and problems: 40 to 60 minutes.
- Step 5, the song's screen (the chips, the bar and moment light through the wrapper, following, the UI test): 1.5 to
  2.5 hours.
- Step 6, Edit backing's chart and sung over a tab: 1 to 1.5 hours.
- Fixes after the owner's hand check: 30 to 60 minutes.
- **In all: 5.5 to 8.5 hours**, about 4.5 to 7 by the clock with steps 3 and 4 run in parallel after step 2. Hearing a
  riff on the plucked voices is the owner's listening on top.
