<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# 72nd review: the backing tracks, and the plan for what is left of them

Reviewed at `3d72b242d` on `main` (2026-12-07), as the owner asked: is the backing track work, and what is planned
for it, a quality addition that is useful, stable, and reliable. Five reviewers (the engine, the stored format, the
arranger and the controller, the Backing screen, and the plan for steps 8 to 10), a check of the notes for false claims,
plan writers who proved the findings with probes, and challengers who tried to break every fix. Nothing was run on a
device: the voices are still unjudged by ear and the web path unheard, as the plan says.

Another session lands backing work on `main` meanwhile (the Backing screen's floating pill came during this review), so
every plan is carried out against the code as it then is, found by the quoted snippet.

## Headlines

- **The web played no backing at all**: every damped guitar, bass, or pad hit threw (a source stopped before it was
  started) and ended the scheduling loop with the click. Fixed in the review; nothing tests the web output, which plan
  01 changes.
- **A backing could start on a screen with no control for it** (the screen left while the loop was being arranged, 09),
  and **a click could be left playing on the Backing screen with nothing to stop it** (08).
- **The stored format lost what it could not read**: a style line typed by hand was not found by its own name (fixed),
  unquoted attributes became the name (16), and a step token this version does not know became a rest on any rewrite (17).
- **The Backing screen threw work away with no way back**: no undo (22), a time signature browsed and put back lost
  beats for good (21), and two edits in one frame dropped one (20).
- **The bass played the wrong note at a chord change** (15), a slash chord lost its root (12), and a held pad swelled
  at every bar line (14): all three adopted by the owner.
- A dense style clips (167 of 384,000 samples in a rock loop with a pad, 05); the web copies up to 9 million samples
  one call each on the page's thread (04).

## Fixed during the review

`f55bef937..a79b81d78` on `main`, verified (unit tests and `BackingFlowTest`), not pushed:

- `f55bef937` Correct the metronome notes: only M toggles the click, never Space.
- `36f6b9b8b` Correct the backing tracks plan: a tap toggles a drum step and opens a melodic step's dropdown.
- `d0f57d5bb` Stop a damped backing hit on the web after it is started, so the first guitar, bass, or pad hit no longer
  ends the playback.
- `b7db7ef6a` Count a long hit's frames without overflowing at high sample rates.
- `3296e90a6` Keep the Backing screen's lit step in place through an edit, a mute, or a volume change.
- `9851e9bf0` Find a backing style typed by hand by the name it is read back with, and pass over a backing line that
  names nothing.
- `57ed123ad` Plan Chart from chords as a sheet with bars per chord, and what Edit backing writes into a song.
- `a79b81d78` Light the Backing screen's first step when a backing starts with no count-in (found by the regression
  read of the fixes above).

## Index

| # | Plan | Severity | Lane |
|---|---|---|---|
| 01 | Ramp a web backing hit down from where its damping is, and test the web output in the browser | medium | E |
| 02 | Start a late held web backing sound part way in | low | E |
| 03 | Keep a backing's rendered sounds across play and stop | medium | E |
| 04 | Copy a web sound into its buffer in chunks | medium | E |
| 05 | Keep a dense backing from clipping | low | E |
| 06 | Stop with a reason when a backing cannot be rendered | low | E |
| 07 | Stop the web click when the browser interrupts its audio | low | E |
| 08 | Leave the click playing on a backing's stop only where the backing joined it | medium | M |
| 09 | End a backing still being arranged with every lifetime stop, and survive an arranging failure | medium | M |
| 10 | Stop a backing a rebuilt view model cannot adopt | low | M |
| 11 | Start and stop the backing with M on the Backing screen | low | U |
| 12 | Play a slash chord's own root as its octave | low | M |
| 14 | Hold a sustained chord over one bar line | low | T |
| 15 | Play the new chord's root on a bass's first note after a chord change | low | M |
| 16 | Read a style line's attributes as ChordPro writes them | medium | F |
| 17 | Keep a step token this version cannot read | medium | T |
| 18 | Rename every style line of a name, and hand step 10 its format rules | medium | F |
| 19 | Find the endings after a closing repeat in one backward pass | low | F |
| 20 | Make every Backing screen edit a function of the current draft | low | U |
| 21 | Refit the style from where the time signature sheet opened | medium | U |
| 22 | Undo and redo the Backing screen's edits | medium | U |
| 23 | Keep a removed track's or bar's sheet on what it showed | low | U |
| 24 | Say when no built-in style is written in the draft's meter | low | U |
| 25 | Tell a screen reader each step's track and choice in words | medium | U |
| 26 | Lay the step grid and the chord lane out left to right in every language | low | U |
| 27 | Tell two tracks of one instrument apart in their heads | low | U |
| 28 | Leave a locked track's row out of the shared sideways scroll | low | U |
| 30 | Fit a bar of eight steps beside the head at 360 dp | low | U |

## Lanes

| Lane | Area | Plans, in order | Files owned |
|---|---|---|---|
| F | the format | 16, 18, 19 | `libs/chordpro` |
| E | the engine | 01, 02, 04, 07, 05, 03, 06 | `libs/metronome`, `gradle/karma.config.d` |
| M | the controller and the arranger | 09, 08, 10, 12, 15 | `presentation/music` (`ui/backing`, `ui/metronome`) |
| U | the Backing screen | 20, 21, 23, 11, 22, 24, 28, 26, 27, 30, 25 | `presentation/feature-backing`, the shortcut tables, `BackingFlowTest`, `strings.xml` |
| T | what crosses the lanes | 17, 14 | `BackingStep` and every `when` over it; the arranger's sustain |

**Merge order: F, E, M, U, T.** F, E, and M run together, cut from the start. U is cut from `main` once M has landed
(09 and 11 both edit `MetronomeController`; 20 to 22 edit `ui/backing`'s draft files and notes). T is cut once all four
have landed: 17 edits the format, the arranger, and the screen's step files, and 14 changes `stepSoundsOf` after 15.

Shared files: `ui/metronome/CLAUDE.md` (M, then 11 and 22 in U), `ui/backing/CLAUDE.md` (M, U's 20 to 22, T),
`backing/CLAUDE.md` (F, then 17), `documentation/plans/backing-track.md` (30, and the step 9 and 10 notes of 08 and
18): each lane adds its own sentences and keeps every other's.

## Decisions

Taken by the owner on 2026-12-07:

- **No release guard**: the Backing screen stays on `main` with its switch on; no release is tagged from `main` until
  the feature is whole (against the recommendation of debug builds only).
- **Everything first**: steps 8, 9, and 10 all land before the first release (against the recommendation to trim). So
  no shipped version ever reads a file a later step writes, and plan 18 shrank to one writer fix and step 10's rules.
- **Chart from chords is a sheet** with a bars stepper per chord; **library-wide styles** stay in step 8 (against the
  recommendation of the groovebox's style alone).
- **The arranger**: a bass roots a new chord (15), a slash chord keeps its root (12), a held pad is held over one bar
  line and no engine change is made (14).
- **Undo and Redo are buttons on the click's pill**, the tempo stepper giving up its plus and minus where the row is
  too narrow, plus the keys (22).
- **In Hebrew the whole grid is a sequencer**: steps, bars, and the track heads left to right, heads on the left (26).

Defaults taken without asking, each written into its plan and the owner's to overturn: the rendered sounds are let go
60 s after the output closes (03); a soft knee above 0.8 (05); a failed render stops as `OUTPUT_FAILED` (06); any
interruption stops the web click (07); a backing a rebuilt view model finds is stopped (10); M plays and stops the
backing (11); a style is its style and track lines, with no version attribute (18); a line in an empty style menu
(24); a 64 dp head of two lines (27); a 33 dp smallest step (30).

Left open in the plan for the step that meets it (`documentation/plans/backing-track.md`): what Stop of a song's
backing does to clicks the dock sounded, the mixer under Performance mode, and a counted count-in (step 9); one meter
for all of a style's parts, and a multi-part style listed once (step 10).

## The challenge

Every plan was challenged by an agent that did not write it. Amended: 01 (the test launcher's name, state shared
between tests in one page, the Linux runner's clock checked first), 02 (the fade-in fought the damping), 05 (a stop
test's bound, the knee as a choice), 06 (iOS cannot render before its session is active), 07 (a new session read the
old one's suspend as an interruption), 08, 09 (catches `Throwable`), 11 and 22 (one shortcut scope between them; the
controls row measured), 12 (a seventh in the bass keeps its octave), 14, 15 (takes over the waltz case), 16 (the image
tokenizer would have misread lines that read today), 17 (a closing brace among the steps; the bar count cut locked
tracks), 18 (rescoped by "everything first"), 23 (the sheet's levels too), 25, 26. Sound as written: 03, 04, 10, 19,
20, 21, 24, 27, 28.

## Checked and found solid

- No backing preference is synced; older preference files read with sound defaults; the draft and the mixer are
  debounced and flushed on the way out.
- The engine's threads: the renderer and the queued update on the engine's own, the sequencer and mixer on the
  output's, commands through channels; counters hold for days; no NaN source in the filters; stop and close in every
  order traced.
- Byte-for-byte round trips of unchanged text (CRLF, no final newline, odd spacing, continuations); idempotent second
  writes; transposition, Prettify, the highlighter, and the parser leave the three directives alone; grid playback is
  bounded (4,096 bars).
- Loop length (the lcm guarded), humanizing (later only, seeded), registers within MIDI range, voice leading that
  cannot drift, every built-in style dividing its meter and being the style it is named for.
- The screen: mute and solo by index through removals, state-based guards, the playhead's maths, the 360 × 640 dp
  pinned budget, every backing string in all fourteen languages.
- Memory, measured: a 12-chord six-track loop holds 28 to 36 MB, 49 MB at a key change; it renders in about 90 ms on
  the desktop. No shrinking is planned.

## Dropped after verification

- **A two-bar pattern counted from each chord change** (was 13): over a chord a bar, as the Backing screen's own
  starting grid is, the second bar of a two-bar guitar, bass, or pad pattern would never play, and the lit bar would
  part from the heard one. The waltz bass it was for is fixed by 15.
- **The chord lane shown for a draft with no style** (was 29): the screen cannot make such a draft (a style pick
  always writes one, Remove keeps a track); only a build with no readable built-in or a preference edited by hand.
- **Shrinking the rendered sounds**: the estimate of 60 to 70 MB measured at half that.
- Not planned, low: the lists the feed thread allocates each chunk; `x_campfire_style-guitar` and `{meta:
  x_campfire_style}` spellings reaching `ChordProMetadata.custom` (nothing reads them); the guitar's off-beat chuck
  striking the bass strings and the ballad's arpeggio falling back a tenth (for the owner's listening); arranging on
  the web's one thread (unmeasured; 04's second step is where it would be met).

## From the plan's review, not planned here

A hotfix tagged from `main` would ship the half-built screen (the owner's call: none is tagged). Suggested for step
10's listening: a Shuffle built-in in triplets, and mandolin and banjo tracks on the voices that exist. Release-time:
the store listings, the website, and the screenshots name the Backing screen; the picker's style names are English.
