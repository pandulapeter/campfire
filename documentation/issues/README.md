<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# The 78th review: 6.0.0 pre-release check

Reviewed commit `e3a258ca8` (main), the 866 commits since 5.8.2. Angle: what a user of 6.0.0 would hit, on every
platform: area reviewers (libs, data and sync, presentation, platform shells and release plumbing, architecture and
coverage), the website against the app, a docs check, and live runs on Android, iOS, desktop, and the web.

## Headlines

- No crash, ANR, console error, or data loss in the live runs on any platform.
- 01: a first sync into a folder in use deletes untouched demo songs a setlist of the user's own names.
- 04: a PDF chord sheet with its title and artist straight over the first heading imports untitled.

## Fixed during the review

- `ae01d3abd` Keep a playing backing's rendered sounds when a render it replaced is abandoned after its last sound.
- `ec5c7e25b` Fix the song editor keeping the window size and insets it was opened with after a rotation or a resize.
- `04e4122f2` Keep the name typed into a section, groove, or note sheet, and the sheet itself, when the editor's activity is recreated.
- `bc7247cf3` Fix the indentation of the metronome controller's sound preview.
- `474e77d89` Take a number typed past a stepper's range as the nearest end of the range.
- Website (CampfireWebsite main, not pushed): the privacy policy names widget cover downloads, ABC among imports,
  "Backing screen" for "Groovebox", the tuner's guitars, and llms.txt's languages, widgets, and shortcuts.

## Index

| # | Plan | Severity | Lane |
|---|---|---|---|
| 01 | Keep planted demo songs a user's setlist names | medium | D |
| 02 | Keep the editor control row clear of the screen edge | low | U |
| 03 | Fit the selected Tools label in every language | low | T |
| 04 | Read a two-line header straight over the first heading | medium | I |
| 05 | Name a tab's instrument on the Visual pane | low | U |
| 06 | End an empty section at its own end past a grid or tab | low | C |
| 07 | Count lines one way for every line offset | low | C |
| 08 | Name the QuickJS library once in the build | low | B |
| 09 | Find a recalled chorus by its index | low | C |

## Lanes

| Lane | Area | Plans | Files owned |
|---|---|---|---|
| D | sync | 01 | data/sync/implementation, data/source/local (SetlistComparison) |
| C | chordpro | 06, 07, 09 | libs/chordpro grid/syntax/edit files named, feature-editor EditOnText |
| B | desktop build | 08 | app/desktop |
| I | import | 04 | libs/chord-sheet convert, domain/implementation importing |
| T | chrome | 03 | presentation/shell chrome |
| U | editor UI | 02, 05 | feature-editor control row, design-system SegmentedChoice, song-view visual, chordpro SongBlockContent, strings |

Merge order: D, C, B, I, T, then U, which is cut from main only after the owner's editor-grooves branch (the Visual
pane's groove UI rework) lands, since 02 and 05 quote code that branch may move. Lanes run one after another in one
worktree (other branches are building). 05 owns `strings.xml` in this sweep.

## Decisions

- 01: keep (upload) an untouched demo song that a setlist of the user's own names — the owner chose this, 2026-12-10.
- Owner checks, no plan: the Google Cloud Android OAuth client must list the Play App Signing SHA-1 (Drive sign-in on
  Play copies); the `GOOGLE_DRIVE_WEB_API_KEY` secret is missing, so the web build ships the apps' key.

## The challenge

Every plan was challenged: 01, 02, 03, 04, 05, 07, and 09 amended (each says how under its title), 06 and 08 sound,
none dropped.

## Checked and found solid

Cross-version files with 5.8.2 (backing directives survive a 5.8.2 edit, stored formats, shared links, the grooves
folder), strings in all 15 languages, credits of new dependencies, ProGuard, the Android manifest, iOS entitlements,
web routes, the api/implementation split, Koin definitions, the metronome engine's render steps, the grid playback.

## Dropped after verification

- A damaged grooves folder failing the whole backup: consistent with setlists; a missing folder lists as empty.
- Splitting `:presentation:song-view` (doubled since 5.8.2): a post-release refactor, not a fix.
- Paste "Title - Artist" read as artist first: the import review asks the user to check; a heuristic either way.
