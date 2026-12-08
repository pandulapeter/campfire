<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# The 73rd review: the backing tracks since the 72nd, and the plan for the rest

Reviewed at `cfc99bd0f` (2026-12-08), a day after the 72nd sweep of the same feature. Angle, the owner's ask: is what
landed since (charts of named sections, patterns of 1, 2, 4, or 8 bars, grooves as library files with their sync,
export, import, and backup) and the plan for the remaining steps fast, intuitive, and able to scale, with its code
quality and test coverage. Five reviewers (engine, format, Backing screen, grooves storage, the plan), a docs check,
four plan writers, three challengers, and a regression read of the fixes. Nothing was run on a device or in a browser.

## Headlines

- **No data loss found in the grooves' sync, index, older versions, or backups.** Three import and backup bugs: one
  unreadable groove refused the whole library backup, and two different grooves of one batch could both replace one
  library file (both fixed); a backup restore drops a groove whose style has no name (plan 30).
- **A pattern is counted across the whole loop, not from each section** (plan 01): a fill drifts through the form, the
  loop grows to up to eight times the chart (rearranged on every edit), and an edit that changes the chart's length can
  jump the playhead. Two reviewers found it independently.
- **The playhead recomposes every cell of the step grid on every step** (plan 20): 768 cells for an 8-bar pattern of
  six tracks, eight times a second at 120 bpm. The chord lane's share of the same was fixed.
- **Each edit parses the draft seven to nine times** (plan 21) and reads its sections twice per section (plan 10).
- **The plan document was a step behind the code**: corrected, and the design gaps in the steps still to build are
  plan 40.

## Fixed during the review

- `dab3eb0d8` Correct what the grooves' file extension is said to keep out of an older version's import.
- `5bd4eefbb` Correct what the Backing screen's documentation says is pinned at its top.
- `1c3b53f3b` Skip a groove that cannot be read instead of failing the library's grooves and its backup.
- `f03a51a98` Number a second imported groove wanting the same library groove's name instead of letting Replace write over the first.
- `32596e9a3` Relabel a chart section whose start of grid is written over several lines without leaving its old label behind as a grid line.
- `ec6f19c40` Keep a chart section's label typed with a line break or braces on its start of grid line.
- `72eddd65f` Close a chart section left open when it is moved, so the lines it passes stay out of it.
- `75d48d310` Hear at most a loop's 4,096 bars of a backing chart whose grids together run longer.
- `708e771df` Recompose only the lit section's bars of the Backing screen's chart as the beat moves.
- `e554d4e36` Give a Backing chart section's name the full 48 dp touch target.
- `36eee1039` Recompose the Backing screen's chart only when its lit bar changes, not on every beat.
- `62b80c9e0` Still ask about an imported groove taking a library groove's name when a copy of that library groove comes before it (the regression read's catch in `f03a51a98`).
- `7874d9dab` Split the Backing screen's chord lane into its section head, its bars, and its Add section button.
- `8ae58e44d`, `95b1f8f04` Bring the backing tracks plan up to date with what step 8 has built so far.

## Index

| Plan | Fix | Severity | Lane |
|---|---|---|---|
| 01 | Restart a style's pattern where each section starts, so the loop is the chart's own length | medium | E |
| 02 | Play a section where no chord sounds as its bars, once the chart has a chord | medium | E |
| 03 | Move a section past the grids the chord lane hides | low | E |
| 04 | Measure what each draft edit costs to arrange, then lighten it | low | E |
| 05 | Pin the order sections and passes play in, and the click toggled around a start and stop | low | E |
| 10 | Read a text's grid sections in one walk | low | C |
| 11 | Write down for step 10 why a section's groove cannot be a line before its grid, and pin what a start line keeps | low | C |
| 12 | Pin the section edits over line endings, lyrics between grids, wide and counted rows, and strum rows | low | C |
| 13 | Say what a repeat taken off a section leaves of a final or double bar line, and pin it | low | C |
| 14 | Find the `label` and `shape` attributes by walking the attributes | low | C |
| 20 | Light the playing step in the draw phase, so a step recomposes nothing | medium | U |
| 21 | Read the Backing draft once per text | medium | U |
| 22 | Scroll the Backing page while a lifted section is held near its edge | medium | U |
| 23 | Keep each chart section's state with the section, so its bars do not slide after a move | low | U |
| 24 | Open a drum cell's dropdown from the keyboard, and offer its choices to a screen reader | low | U |
| 25 | Pin the chart's section edits and the pattern length with tests | low | U |
| 30 | Keep every groove of a library backup, and save none without a name | medium | G |
| 31 | Rename a groove from its file as read under the write lock | medium | G |
| 32 | Judge a run's deletions per collection too | medium | S |
| 34 | Pin the grooves' sync, rename, and planning behaviour with tests | low | G |
| 40 | Write the review's design notes into the backing tracks plan | medium | D |

## Lanes

| Lane | Area | Plans, in order | Files owned |
|---|---|---|---|
| C | `:libs:chordpro` grid sections | 12, 13, 14, 11, 10 | `libs/chordpro/.../grid/` (but `ChordProGrids.kt`), `syntax/ChordProEnvironments.kt`, `GridShapes.kt`, `ChordProGridSectionsTest.kt` |
| G | grooves storage | 31, 30, 34 | `GrooveRepository` and its fakes, `GrooveLocalSource*`, `domain/.../grooves/`, `GroovePlanner`, `ImportGrooves*`, `TwoDeviceSyncTest` |
| E | engine and arranger | 01, 02, 03, 04, 05 | `presentation/music/.../ui/backing/`, `ChordProGrids.kt` and its test, `ChordLane.kt`, `StepPlayhead.kt` |
| U | Backing screen | 20, 24, 21, 22, 23, 25 | `presentation/feature-backing/`, `ContextClick.kt`, `tools/screenshots/.../backing/` |
| S | sync deletion guard | 32 | `data/sync/implementation/.../run/DeletionGuard*` |
| D | the plan document | 40 | `documentation/plans/backing-track.md`, `documentation/ROADMAP.md` |

**Merge order:** C, G, and E start together from the same commit and land in that order (C and G are small and others
read their results; E's `ChordLane.kt` and `rememberLitStep` are what U builds on). **U is cut from `main` after E has
landed** (20 after 01, 21 after 02 and 03). S is independent and lands whenever its decision allows. D last, since
plans 01, 02, 11, 21, and 31 each add a sentence to the same document.

**Shared files:** `documentation/plans/backing-track.md` (01, 02, 11, 21, 31, and 40 add sentences in different steps),
`libs/chordpro/.../grid/CLAUDE.md` (02, 10, 13), and the Backing screen's `CLAUDE.md` (20, 21, 22, 24): each lane adds
or rewords only its own sentences, and a conflict is merged word by word keeping both. Plan 34's call of
`GroovePlanner.plan(…)` takes the signature plan 30 leaves.

## Decisions

Awaiting the owner; the recommended option is first, and a plan is written for it.

1. **Where a pattern restarts (plan 01).** (a) At each section's start, running on through its repeat passes, the loop
   always the chart's own length; a pattern longer than a section never plays its later bars there (a 4-bar one-section
   chart under an 8-bar pattern plays bars 1 to 4 until the section is lengthened). (b) At every pass. (c) As today,
   counted across the loop.
2. **A section with no chord (plan 02).** (a) Plays its bars (the drums, where the style has any) once any chord sounds
   in the chart, on the Backing screen and in songs. (b) Only on the Backing screen's draft. (c) Stays skipped.
3. **The deletion guard (plan 32).** (A) Also asks when a run would delete more than half of one collection and at
   least five of its files; the cost is that a second device is asked after five or more files of one collection were
   deleted or renamed elsewhere. (B) Leave grooves out of the count. (C) Leave it.
4. **Step 10's scope (plan 40, note 14).** (b) A groove per section only before the release, tempo and meter per
   section after it. (a) Both, with the engine work it needs.
5. **Leaving the Backing screen with a groove unsaved (plan 40, note 15).** (a) No question on the main screen (the
   `*` marks it and the draft is kept); ask only under Edit backing on a song, as the editor does. (b) Ask Save,
   Discard, or Cancel as the plan says.

Taken without asking, each having one sensible answer: a dragged section scrolls the page (22) rather than collapsing
the sections; a styleless `.groove` picked by hand is skipped and one from a backup kept (30); a new groove is not
saved under a blank name (30); the lost `|.` is documented and pinned (13); grooves stay out of `SyncSimulationTest`,
whose one `Random` would shift every recorded seed (34).

## The challenge

Ran on all twenty code plans. Amended: 01 (the engine's `passBars` and the one-section exception cut; `:libs:metronome`
untouched), 02 (a drumless style plays silent bars), 10 (the one-permutation move cut), 11 (cut down to a paragraph for
step 10 and two pin tests; no decision now), 12, 14 (the fix rewritten: the image directives' walk reads another
grammar), 20 (the recomposition-count test cut), 21, 22 (the lifted section moved by the scroll's consumed distance in
the same frame), 23 (one pure function instead of a key matcher), 24 (the callers and the test's key input), 30 (the
blank-name refusal only for a new groove), 31, 32 (the rule's cost traced), 34. Sound: 03, 04, 05, 13, 25. Dropped: none.

## Checked and found solid

The sequencer's per-beat hit index and the renderer's cache (neither grows with the loop); mix changes never
rearrange; the click toggle's state machine; `chordBefore` and `heldOverBarLines` across sections; the passes rules and
their round trip; `BackingRefit` per bar; the grooves' names (NFC, the byte cap, case-only renames), their sync on both
providers with no extra round trip, an older version leaving `grooves/` alone, the import's limits and "nothing written
before Import", backups, and Delete library; the screen's one undo history, its sheets over removed items, edits made
to the draft as it then is, and the playhead's wake-ups; every `CLAUDE.md` of the area (no false claim).

## Dropped after verification

- A shared "library document collection" for grooves and setlists: about a third of the groove source overlaps, the
  two differ in substance (decoded and rewritten JSON against text kept as read), and the planners share nothing.
- A memo of guitar voicings between edits: `ChordVoicings.default` already caches 256 shapes.
- A vertical swipe starting on a section's drag handle dragging instead of scrolling: the setlists' own pattern.
- Grooves not counted in the Settings library size row: as documented.
