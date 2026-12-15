<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# The 80th review

Reviewed commit `07b319e6ad` on `main`, 2026-12-14 and 15. Angle: the 96 commits since the 79th sweep (`0f0287092b`), which
are the editor's Visual pane parity work, the ChordPro library's new edit functions, chord change lines, grid breaking
and wrapping, and the 79th's four plans as CI landed them; the Visual pane as a user edits on it (what a song loses or
garbles); and whether the cut of the `CLAUDE.md` files to rulings lost any. Thorough: five area reviewers, two docs
agents, live runs on the Android emulator (360 × 640 dp, Gboard), the desktop (offscreen), and the web build in Chrome.

## Headlines

- **A song turned by column froze the app as it opened at a large text size** on a narrow phone, and froze it again
  on every reopening, the size being saved (found by the Android run; reproduced in a unit test). Fixed.
- **Android: picking a keyboard suggestion on a Visual pane line after a backspace garbles the words**
  (`bright ab teh starz` becomes `bright abhe Starz rz`). The Text pane is not affected. Plan 09.
- **Typing into a tab, a tune, or a text block of a song saved with Windows line breaks saved nothing**, with no
  message (found by a reviewer and by the desktop run's UI test independently). Fixed.
- **Emptying a tab went on typing in the start line of the item after it**, garbling that one. Fixed, with a UI test.
- **Sync: a first sync into an empty folder that is cut short deletes the demo files not yet uploaded** on its next run
  (introduced by the 79th's plan 01 as CI landed it, `4643168c5d`). Nothing a user wrote goes with them. Plan 01.
- A page break or a note moved past a tune was written into the tune; a grid shape naming an absurd bar count crashed
  the editor on opening the song. Both fixed.
- The `CLAUDE.md` cut lost 9 of about 395 rulings, invariants, and traps (7 clearly, 2 borderline). All put back.

## Fixed during the review

`07b319e6ad..c35b2d96d0`, landed on local `main`, not pushed:

- `1cd2dbf53a` Fix a crash in the song editor on a grid whose shape names more bars to a line than a number holds.
- `db671b41ca` Give the lines after a line colored inside a colored stretch their color back on the editor's Visual pane.
- `0ea888ae58` Move a page break, a note, or a picture past a tune or a text block whole on the editor's Visual pane, rather than into it.
- `3e019958f4` Keep what is typed into a tab, a tune, or a text block on the editor's Visual pane in a song saved with Windows line breaks.
- `066dcb9c2b` End typing on the editor's Visual pane once a tab, a tune, or a text block is emptied, rather than go on in the first line of the item after it.
- `4c3538c5d0` Put back three rulings the cut of the editor's Visual pane's CLAUDE.md lost.
- `a3fd56e662` Put back in the song details CLAUDE.md that an archived setlist's song still asks about chord names.
- `5ff9a4331a` Put back in the dock's CLAUDE.md that the metronome mark is never drawn again before the tempo.
- `5fcba4f6f8` Put back in the iOS app's CLAUDE.md that the launch screen's color matches the first frame.
- `7ddc3e414c` Put back in the desktop app's CLAUDE.md that an AppImage has no link scheme or menu entry until it is integrated.
- `d6abd95e91` Put back in the chord grid's CLAUDE.md that the song view reads a two bar repeat per run and playing per environment.
- `f99b96daa0` Put back in the workflows' CLAUDE.md why the iOS compile job links nothing.
- `6a9f9b6a31` Offer a color's end among the colors in a color change's sheet on the editor's Visual pane, so that an end opened can stay one.
- `e7503170fd` Wait for the Add menu to open before testing that it offers no bars with the backing tracks off.
- `eb4c480643` Wrap the over-long lines of the notes on demo files left behind by a first sync.
- `ef23b026ba` Give the lines after a colored line the reader's color where the stretch before it had already ended.
- `94fbbc485d` Write only what was typed into a tab, a tune, or a text block on the editor's Visual pane, leaving its line breaks as its file wrote them.
- `046582191c` Fix the app freezing as a song turned by column opens at a large text size.
- `c35b2d96d0` Give the tempo, key, and color sheets of a change on the editor's Visual pane the side padding the time signature's has.

`ef23b026ba` and `94fbbc485d` fix what the regression read found in the review's own fixes (a colour closed with the
colour of a stretch that had already ended; a typed edit rewriting the line breaks of an item in a file of mixed ones).
`046582191c` was made in a lane of its own from the Android run's trace.

## Index

| Plan | Fix | Severity | Lane |
|------|-----|----------|------|
| [01](01-remember-a-first-syncs-decision-to-upload-the-demo-library.md) | Remember in the sync index that a first sync decided to upload the demo library | medium | S |
| [02](02-write-a-visual-pane-picture-only-at-the-line-it-was-asked-for.md) | Write a picture the Visual pane asked for at the line it was asked for, found again when the lines moved | medium | P |
| [03](03-take-out-a-none-directive-a-rename-no-longer-needs.md) | Take out a section's "plays nothing" directive when a rename leaves the name that needed it | low | P |
| [04](04-read-and-write-a-parts-own-tempo-and-time-in-its-whole-lead.md) | Read and write a part's own tempo and time signature anywhere in its lead, and take back the restoring line on a clear | medium | C |
| [05](05-keep-a-tempo-or-time-line-after-an-unended-part-its-own-unless-the-next-part-starts-directly-below.md) | Keep a tempo or time line after an unended part in that part | low | C |
| [07](07-swap-a-moved-lyric-line-with-the-next-line-of-its-stanza-leaving-what-stands-between-in-place.md) | Swap a moved lyric line with the next line of its stanza, leaving what stands between in place | low | C |
| [09](09-draw-a-visual-pane-lines-field-from-its-own-text-so-the-keyboard-never-sees-it-change-unasked.md) | Draw a Visual pane line's field from its own text, so that the keyboard never sees it change unasked | high | V |
| [10](10-hand-a-typed-lines-focus-straight-to-the-tab-or-tune-its-add-writes.md) | Hand a typed line's focus straight to the tab or tune its Add writes | medium | V |
| [11](11-take-a-colours-end-out-with-the-colour-it-closes.md) | Take a colour's end out with the colour it closes | low | V |
| [12](12-hide-the-text-toolbar-while-a-menu-of-the-typed-lines-row-is-open.md) | Hide the text toolbar while a menu of the typed line's row is open | low | V |
| [14](14-keep-the-visual-panes-place-when-the-window-turns-while-a-line-is-typed.md) | Keep the Visual pane's place when the window turns while a line is typed | low | V |

There is no plan 06, 08, or 13 (08 and 13 were fixed during the review), nor 15 or 16: it was dropped before it was written (below).

## Lanes

| Lane | Area | Plans, in order | Files owned |
|------|------|-----------------|-------------|
| S | Sync | 01 | `data/sync/**` |
| C | The ChordPro library's edit functions | 04, 05, 07 | `grid/ChordProBlockTimings.kt`, `ChordProSectionTimings.kt`, `GridSectionTiming.kt`, `ChordProSongBlocks.kt`, `SongBlock.kt`, `ChordProBlockLines.kt`, and their tests |
| P | The Visual pane | 02, 03 | `EditorImagePlace.kt`, `ImageLines.kt`, `EditorBacking.kt`; for 03 `grid/ChordProSungSections.kt`, its test, and one sentence of `grid/CLAUDE.md` |
| V | Typing on the Visual pane (the Android run's findings) | 09, 10, 11, 12, 14 | `songView/LyricLineFieldWords.kt`, `PaddedWords.kt` (new), `LyricLineField.kt`, `SongLineWithChords.kt`, `RememberLyricLineField.kt`, `visual/VisualLyricLine.kt`, `PartLines.kt`, `VisualSourceField.kt`, `KeptAboveKeyboard.kt`, `CoveredTextToolbar.kt` (new), `workbench/VisualSectionEdits.kt`, `VisualChangeSheetHost.kt`, `grid/ChordProBlockChanges.kt` with a new `ChordProBlockChangeRemovalTest.kt`, `EditorVisualAddTest.kt` |

**Merge order: S, C, P, V.** S stands alone. C changes library functions the Visual pane reads, so it lands before P,
whose plan 03 edits the same package's notes. V is cut from `main` once P has landed, not from the start: its plan 09
and P's plan 02 both edit `ui/visual/CLAUDE.md`, and it touches the most shared UI files.

Shared files: lane C edits no `CLAUDE.md`; only plan 03 edits `libs/chordpro/.../grid/CLAUDE.md`; `ui/visual/CLAUDE.md`
is edited by 02 (lane P) and then 09 (lane V, after it). Plan 05 (lane C) owns `ChordProBlockChangesTest.kt`, so plan
11's tests are a file of their own. Within lane V, 09 and 12 both edit `VisualLyricLine.kt` and
`RememberLyricLineField.kt`, in that order. No plan adds a string.

## The challenge

Three agents that did not write the plans tried to break each fix. 02, 05, 07, and 14 came back sound; the rest amended:

- **01**: the stored decision could itself be lost (it first reached disk after the first upload had landed), so the
  pass now reports it before applying anything; and a Stop after the engine completed left it set, so the completed
  index clears it.
- **03**: its condition as written was always true; both texts are now read with the directive taken out. It now says
  that a "plays nothing" a player wrote by hand is taken out too where only the old name needed it.
- **04**: its test's first verse lacked its end line; the same drop of a restoring line is extended to grids
  (`ChordProSectionTimings`), so that resetting a grid's tempo and a lyric part's leave the same text.
- **09**: the cause was checked against Compose 1.13's own sources and holds (the keyboard reads the field's drawn
  text, `visualText`, and is told of it only on the field's own edits, so padding that returns a frame later shifts its
  offsets left). The transformation is now remembered per field rather than by a constant key, and the notation read
  live.
- **10**: its UI test now raises the keyboard and fails before the fix.
- **11**: nested coloured stretches as the review's own `withLinesColored` fix now writes them are covered and tested; a
  directive written for one instrument between a start and its end is skipped.
- **12**: the plan as written would not have worked on Android, where Compose 1.13 shows the toolbar through its new
  context menu and never reads `LocalTextToolbar`; Android now filters the menu's components, iOS keeps the wrapper. If
  the emulator shows an empty bubble, the plan stops and reports: there is then no clean fix.

## Decisions

| Plan | Question | Recommended default | Answer |
|------|----------|---------------------|--------|
| 01 | The fix adds a field to the sync index (per device, never synced, never in a backup; older builds ignore it). Store the decision there, or work it out from the folder's contents with nothing stored? | Store it (option A): working it out breaks on a Drive file without a checksum and does not fix the edited-demo form | store it in the sync index (the owner, 2026-12-15) |

Taken without asking, since a ruling already covers each: 04 drops a tempo or time line before the next part where a
reset leaves it repeating the value in force (`grid/CLAUDE.md`: "a value the section would play anyway takes its line
away"); 03 takes out a `none` the new name no longer needs (the same file: No backing writes `none` only where the
section would otherwise be bound).

## Checked and found solid

- Chord change lines on screen and in the PDF: right-to-left lines, wrapped lines, other notations, no work added with
  the option off, page cuts untouched; rendered at 800 × 600 and as a three page PDF with every line at its chord.
- Grid breaking (`ChordProGridRowBreaks`): idempotent, bars heard unchanged, hand-laid rows with trailing text, a margin,
  or strum rows left alone; the even wrap never adds rows.
- The chord row token writer, the picture attribute writer, lyric word edits, styled text (reversed selections,
  brackets at a stretch's edges, twice restoring the original), the part name field, the change sheets, note sheets.
- Sync: the deletion guard, an edit beating a deletion, a user's setlist keeping a demo song, the marker across
  restarts, reconnects, and accounts.
- The new preferences' defaults and an older build reading them; every string key in all fifteen languages (1,713 each).
- On the emulator: typing at a line's end and mid-word, suggestion picks with no backspace before them, moves across
  parts, pictures from Photos, change chips, the part sheet, rotation with sheets open, and process death keeping the
  draft; no crash in logcat but the freeze above.
- The new UI tests: every wait bounded, no candidate for the macOS hang.
- The web build: typing, Cmd+B / I / U, and line moves on the Visual pane, with no console error.
- The `CLAUDE.md` files near the changed code: no false claim in 77 (sampled: about 20 read in full).

## Dropped after verification

- **The selection row under the keyboard at a system font scale of 2.0 on the smallest phone** (15): one scroll reveals
  it, and nothing is lost.
- **A picture's image on Visual opening the viewer rather than its sheet** (16): intended; the item's head opens the
  sheet, as a tab's and a tune's does.
- **The selection handles covering a line's More button**: Compose's own popups, with no API to move them.

- **06, blank lines drifting when an item is moved down and back up**: reproduces, loses no content, and follows from the
  documented rule (blank lines stay where they stand); exact reversal would need the move to remember where it came
  from. Not worth the code.
- **The first part's tempo cannot be reset**: by design, the opening part's tempo is the song's.
- **`println` calls in `VisualPictureSheetHost`**: the feature's breadcrumbs, not leftovers.
- **Prettify writing LF into a CRLF file** and **an edited picture attribute losing its quotes**: noted by the desktop
  run, neither loses anything; not planned.
