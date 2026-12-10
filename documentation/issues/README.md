<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# The 77th review: backing tracks before 6.0.0

Reviewed commit: `e9d231c2c` (`main`), 2026-12-10. Angle: the whole backing tracks feature before its first release: the
Backing screen, the song editor's Visual pane and its Text shortcuts, song details' groove sheet and play chips, the
groove picker and library grooves, the file format (frozen once 6.0.0 ships), the arranger, and the audio engine; UX and
wording, scale (long songs, large libraries), UI and engine performance, and bugs. The owner asked separately for a
faster way to fill the step grid than a list opened on every cell (plans 47 and 48).

## Headlines

1. **A groove sheet's edits can be lost or falsely refused** (01, 02): its writes are not awaited or ordered, so a close
   racing an edit, or a sync landing meanwhile, drops the edit or says the file changed.
2. **The format freezes with gaps** (10, 12, 13, 15, 16): a later version's lines inside a groove block are not carried
   with the block; a bar's opening hold cannot tie over the bar line (the owner's report); swing is decided by a rule the
   specification does not state; `none` is not reserved. Each is cheap now and impossible after the release.
3. **Filling the step grid is slow** (47, 48): every melodic cell opens a list of up to eleven values.
4. **A backing cannot be discovered from a song with chords and no chart** (35), and **library grooves can be saved but
   never renamed or deleted** (36).
5. **A long song's backing holds about 100 MB of rendered sound, 200 MB during a transposition** (23, 24), and a
   transposition stalls the web build for a quarter of a second.

## Fixed during the review

`e9d231c2c..7e3cb1253` on `main` (not pushed), each verified by the commit checks:

- `e39778512` Drop the backing format notes' claim that nothing reads the groove line.
- `136286638` Leave an M typed into a field of the Backing screen or the editor to the field instead of playing the backing.
- `7ef30b8e9` Let go of a backing's rendered sounds a minute after a start the audio refused or could not render, as after any stop.
- `afc20a2d1` Leave no stray line break behind when the editor takes a groove line off the end of a song with Windows line endings.
- `2c5e5bb25` Keep Prettify from moving a groove into one left open at the top of the song, which cut that groove's later tracks off.
- `ea0212842` Check a groove's bars in the editor against the same step grid the groovebox opens it on, leaving tracks it cannot edit out.
- `f58ce2668` Keep the groove picker's tab when the app is recreated, and compare its rows with the playing groove without reworking it for each one.
- `9aa866177` Stop the section drag handles of the Backing screen and the editor from reporting their place on every scroll frame.
- `45c59bbc4` Measure the chord names of a chart's bars once rather than again whenever the window is resized.
- `9a6f49507` Open the Backing screen's style picker with the keyboard down, so it no longer covers the grooves it is opened to browse.
- `884689ade` Find library grooves of the same name in one pass when the groove picker lists them.
- `4da997dab` Spell out in the backing format notes how names, times, empty track headers, turnarounds, and hidden grids are read.
- `cacb17335` Name the groove picker's strings, a string comment, and a log line after grooves rather than backing styles.
- `19997c611` Call a groove's starting point by that name in the code, as the app does, rather than a preset.
- `0b4309b05` Measure a chart's chord names again when the text size or the display's scale changes.
- `9bc24a6d6` Correct two notes that still said the groove picker opens with the caret in its search.
- `a9ddeddd9` Stop the clicks with a groove stopped on a song's groove sheet or in the editor, where they played on with nothing to stop them. (The owner's report.)
- `c0bd94ee9` Show how far a chorus has played on its card's title, as the other sections' pills do. (The owner's request.)
- `ef5239467` Keep the part a backing plays in view when the text size changes while it plays. (The owner's request; no UI test of its own.)
- `9afd42c20` Set every groove apart by a blank line when the editor's Prettify tidies a song. (The owner's request; plan 11 keeps the spacing.)
- `23e02d26a` Play and stop the Backing screen's backing with Space whatever is focused, unless a field is being typed in. (The owner's request.)
- `7e3cb1253` Fill a playing section's pill and a chorus card's title smoothly through each beat instead of a bar at a time. (The owner's request.)

## Index

| # | Plan | Severity | Lane |
|---|---|---|---|
| 01 | Await and serialize the groove sheet's writes | high | S |
| 02 | Write the groove sheet's edits over a change that touched other lines | medium | S |
| 03 | Take New groove out of the song editor's Visual menu | high | S |
| 04 | Run the Backing Text view's Shortcuts on the whole draft | medium | S |
| 05 | Search both fields of the Backing Text view as one draft | medium | S |
| 06 | Work out the Shortcuts' caret context once typing rests | low | S |
| 07 | Say why nothing plays when a backing has no chord to play | medium | S |
| 10 | Carry a later version's lines inside a groove block with the block | high | F |
| 11 | Move each song's grooves to its own top in a file of several songs | low | F |
| 12 | Read a groove line as the section's while an over line heads it | low | F |
| 13 | Decide the swung subdivision by the groove's own played tracks, and specify it | medium | F |
| 14 | Find sung-over grids by name through maps built once per reading | medium | F |
| 15 | Reserve the groove name `none` as no groove | low | F |
| 16 | Hold a sound over the bar line where the next bar opens on a hold | high | F |
| 20 | Keep unchanged grid rows and lane sections skipping on an edit | medium | W |
| 21 | Light a fill only in the bar that plays it | low | W |
| 22 | Scroll the step grid's rows without an overscroll each | low | W |
| 23 | Render a backing update a sound at a time | medium | E |
| 24 | Keep rendered backing sounds in 16 bits | medium | E |
| 25 | Start the web clock at the first schedule | low | E |
| 35 | Offer a backing from the Tempo sheet of a song with chords and no chart | high | S |
| 36 | Rename and delete library grooves from the groove picker's Yours rows | high | W |
| 37 | Leave a section's sung-over and groove lines out of its "Other lines" | medium | F |
| 38 | Say "bars" for what a part is sung over, and cut the explanations to a line | medium | W |
| 39 | Name the automatic groove on the editor's pill; mark song details' groove chip | medium | W |
| 40 | Name an unlabelled grid after its section in the Visual pane | medium | W |
| 41 | Wrap the groove pills and the step grid's footer | medium | W |
| 42 | Widen the track heads with the text size | medium | W |
| 43 | Fold the Visual pane's development note into its hint card | low | W |
| 44 | Keep the workbench's controls beside their content on a wide window | low | W |
| 45 | List songs of other meters in From a song…, disabled | low | W |
| 46 | Name a compound meter's tempo marking by its felt beat | low | W |
| 47 | Stamp a track's current value with one tap, from a value strip | medium | W |
| 48 | Put a track's current value on every step or beat, or clear it, from its sheet | low | W |
| 49 | Pick which sections of a song's chart From a song… takes | medium | W |
| 50 | Hide the Backing screen's library writes in read only mode | low | W |
| 51 | Hand a song's playing backing over to its groove sheet instead of stopping it | medium | W |
| 52 | Add the second, fourth, and sixth as groove steps (`2` `4` `6`) | medium | W |
| 53 | Set the Backing Text view's Groove and Chart apart, and give it Shortcuts of its own | medium | W |

## Lanes

| Lane | Area | Plans, in order | Files owned |
|---|---|---|---|
| E | the engine | 23 → 24 → 25 | `libs/metronome/**` |
| F | the format | 10 → 11 → 12 → 14 → 37 → 13 → 16 → 15 | `libs/chordpro/**`, `documentation/BACKING_FORMAT.md`, in `presentation/music/.../ui/backing`: `BackingFeel.kt`, `BackingSounds.kt`, `BackingHeldChords.kt`, `BackingTiedBars.kt` (new), `BackingArranger.kt`, `BackingLoopGrooves.kt`, `SongGrooves.kt`; for 15 alone `GrooveNameSheet.kt`, `GrooveSavingHost.kt`, `SongGrooveSheet.kt` (workbench) and `chordProField/FieldProblemReason.kt` |
| S | state and hosts | 01 → 02 → 07 → 03 → 35 → 04 → 05 → 06 | the rest of `presentation/music/.../ui/backing`, `MetronomeController.kt`, `presentation/state/**`, `presentation/feature-editor/**`, `presentation/feature-song-details/**`, `presentation/feature-backing/**` (the Text view), `chordProField/TypingRequest.kt`, `chordProToolbar/**` |
| W | the workbench | 20 → 21 → 22 → 36 → 39 → 41 → 42 → 44 → 47 → 48 → 52 → 50 → 51 → 38 → 40 → 43 → 45 → 49 → 46 → 53 | `presentation/song-view/.../ui/workbench`, `ui/chart`, `ui/groovePicker`, `ui/visual`, `presentation/design-system/**`, and what its plans name elsewhere |

E, F, and S run in parallel from the same start. **W is cut from `main` after F and S have landed**: 36 calls 15's
`isReservedName`, 21 reads the arranger after 13 and 16, 46 and 50 edit `EditorBackingPage.kt` and
`BackingScreen.kt` after 03 and 35, 40 relies on 37, 51 builds on 01's `SongGrooveEditing` and 07's `BackingPlayer`, 52
on lane F's format files, and 53 on 04, 05, and 06's Text view. Within W, 52 follows 47 and 48 (their strip, list, and
sheet list the new steps), and 53 comes last.

**Merge order: E, F, S, W.** E touches nothing the others do; F is what S and W build on; W touches the most shared UI.

**Shared files:** the 15 `strings.xml` (F: 15; S: 07, 35; W: 36, 38, 45, 47, 48, 52), each lane adding its keys inside the
backing group and never reordering; `presentation/music/.../ui/backing/CLAUDE.md` (F and S, different paragraphs); a
conflict is merged keeping every key and sentence of both sides. File size budgets to keep: `MetronomeEngine.kt` is at
500 lines (23 moves the renderer's keeping to `RendererKeeper.kt`), `WebAudioOutput.kt` must stay within 500 after 24
and 25, `MetronomeController.kt` reaches 499 with 07.

**Translations:** since `692376845` every language but English calls a groove its word for "style" (stílus, Stil,
estilo, …); a new string about a groove is translated with that word, never the loanword.

**Outside the app:** the website screenshot `tablet-backing` (`tools/screenshots/.../Website.kt`) taps the groove pill
reading "Boom-chuck" and picks "Pop": a plan that changes the pill's text or the picker (39, 41, 36) keeps its two
constants current. The website's help pages (`/support/backing-format/`) restate the format: they need a pass once lane
F lands.

## Decisions

The owner answered 16, 35, 36, and 47 on 2026-12-10: the recommended option each time (a bar's opening hold continues
the bar before; a row in the Tempo sheet; a menu on the picker's Yours rows; the value strip, a tap stamping at once).
On the same day the owner took the recommended option for 02, 10, 12, 13, and 15 too; 03, 24, 43, and 50 are taken as
recommended (UI and internal choices), as are the two rows without a plan.

| Plan | Question | Recommended |
|---|---|---|
| 02 | A sheet's edits against a file changed elsewhere | merge by lines, refused where the grooves would not add up |
| 03 | New groove in the editor's Visual menu | take it out (the pill's picker has it) |
| 10 | What a groove block carries | a closed block's own `x_campfire_` and `#` lines |
| 12 | A groove line under an over line | the section's |
| 13 | What decides the swung subdivision | the groove's own played tracks, finer notes moved in proportion |
| 15 | The name `none` | reserved, played as silence |
| 16 | A bar's opening hold | continues the sound of the bar before |
| 24 | The memory of rendered sounds | 16-bit storage |
| 35 | Offering a backing on a song with chords and no chart | a row in the Tempo sheet |
| 36 | Managing library grooves | a menu on the picker's Yours rows |
| 47 | Filling the step grid faster | a strip of the track's values; a tap stamps the current one |
| 50 | The Backing screen in read only mode | hide its saves and the rows' Rename and Delete |
| 51 | Where a song's backing handed to its groove sheet picks up | the next bar line, at the sheet loop's first bar (taken as recommended, a UI choice) |
| 52 | Which pitch `2` `4` `6` play | the chord's own, else a default by its quality, never the key; a minor chord's sixth the minor one (the owner, 2026-12-10) |
| — | Desktop output latency (about 100 ms on the JVM's mixer) | accept and document; no plan |
| — | Linking the website's help pages from the app | not in this sweep; the owner's call |
| 43 | The development note inside the hint card loses its warning look while the hint shows | as planned, unless the owner minds |

Noted, no plan: the Add track list puts Bass and Guitar 15th and 16th, after 14 drums.

## The challenge

Five fresh agents challenged every plan after it was written. Sound: 03, 04, 05, 14, 20, 21, 25, 37, 43, 44. Amended
(each plan's `**Challenged:**` line says what changed): 01 (the unchanged-file rule would have brought the false message
back), 02 (a groove-level check after the merge), 06, 07, 10 (copy over a same-named block; lines inside `abc`), 11
(the editor's two other block walks), 12 (the flag works in both reading modes), 13 (a sixteenth fill in swung eighths),
15, 22, 23 (`yield()` gives the page no turn on the web: a `delay(1)` each 8 ms), 24 (the web saves a quarter, not half),
35 (the one-shot waited on nothing; the browser's Forward), 36 (a rename would have overwritten the draft's unsaved
edits), 38, 39 (the chip can wrap a heading and cost a page), 40, 41, 42, 45, 46, 47 (a list pick is a one-off; the
`m` token at 200%; no crossfade), 48 (no duplicate row where a beat is a step), 50 (the section pickers were left open).
Dropped: none. Plan 16 was written from the owner's report during the challenge and challenged alone: amended (the tie is read by
`stepSoundsOf` so that swing and short bars apply to it, chains of held bars, a bass's root answered once, and the tie
across the loop's wrap; the engine needs no change, and no shipped groove or fixture opens a bar on a hold).
 Plan 49 (the owner's request, written and challenged the same way): amended (the picked song is held as picked, so a
sync cannot empty the checklist; the two sheets' closes on Take; rows keep the chart's numbering).
Plans 51, 52, and 53 (the owner's reports during execution) were challenged after lanes F and S landed: all three
amended (51 hands over only a backing on the engine; 52 narrows the value strip's label padding; 53 keeps Key change
and drops `BackingTextEditing.active`).

## Checked and found solid

The exit paths of a pending write on every platform; the metronome's sample-count timing under a backing; the engine's
stop, update, and tempo-change ordering; the arranger's determinism and its goldens; the groove picker with 500 library
grooves; the frozen format fixtures' round trip; `@Immutable` on the step grid's models; undo and redo across the three
hosts; read only mode on song details and the editor; the breadcrumbs of every backing action.

## Dropped after verification

- Grooves re-parsed per recomposition: about 2 ms, and the import listing does not open every file.
- A refit moving only the changed steps: it would move every step.
- The groove sheet closing before the built-ins are read: it waits.
- The step grid drawn on one Canvas: a rewrite for a gain plan 20 gets by skipping.
- Dimming observers, the iOS feed thread "leak", a silent output on a refused start: not reproducible in the code.
- The Text view's heading clipped under a one-time hint; swing "hidden"; "Previous chord", "G" against "G · · ·", and
  Remove's place in the track sheet: deliberate, or a harness artefact.
- The old directive names no longer read: no release wrote them.

## Measurements

- Parsing 4,096 sections that name their grids: 2.43 s; problems of 1,024: 437 ms, 2.56 s where each verse names its
  grid (plan 14).
- A cell tap on a 512-cell grid: 33–38 ms against about 21 ms once unchanged rows skip (plan 20).
- A transposition of a 200-bar backing: 258–299 ms in headless Chrome, 67–110 ms on the desktop (plan 23); 98 MB held,
  197 MB during it (plan 24). No rendered sample reaches full scale (peaks 0.25–0.82), so 16-bit storage clips nothing.
