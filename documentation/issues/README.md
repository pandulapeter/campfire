<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# 85th review

Reviewed commit `445ac7fbdb` on `main` (2026-12-18, the day of the 6.1.0 release). Angle: code quality and structure,
not bugs: dead code, duplication, misplaced or tangled code, names and KDoc that contradict the code, tests missing
beside tested logic. Five area reviewers and a docs check, no live run. What is safe on a release day was fixed; what
moves code between files, or cannot be compiled on the Windows laptop the sweep ran on, waits.

## Headlines

1. Nothing found that a user would notice: no bug came up on the way, and every string key, Gradle property, and
   script is in use.
2. Fixed already: six declarations nothing called any more, three helpers written twice, five comments or notes that
   said what the code does not, and nineteen members visible more widely than their one user.
3. Planned: the two search fields' clear button, written twice (01), and the song page's grid file, 707 lines (02).

## Fixed during the review

- `fc1976f50e` Remove the edit that added a lyric line under another, which the Visual pane no longer uses.
- `5ae958f5de` Remove the two link edits that only their tests called.
- `2ba88635fc` Remove the unused comparison of a section's name with a hidden grid's label.
- `72e710640b` Read a line's chord names for the scale suggestions with the chord list's own walk.
- `cf3ab549dc` Ask the chord sheet reader's one check whether a word is a chord in both places that need it.
- `f970b931bc` Move the inverse of the mix's soft knee into the test that is its only user.
- `5998c2b305` Remove a comment on the stored preferences that described a field no longer there.
- `2fc84a23aa` Say that the app's wiring builds the Google Drive provider's class rather than its public factory.
- `e4ff9b5b72` Remove the unused model of a Google Drive permission.
- `2b8930e5d4` Remove an unused lookup from the fake Google Drive.
- `abc420b290` Remove an unused import from sync's environment and say whose scopes it hands out.
- `fd171eb4aa` Say in the state holders' notes that the holders are public and exposed as internal values.
- `e3fd915d16` Describe when the song details lookup forgets its search as the code does it, and keep its and the cover search's own steps private.
- `e763d69c4d` Keep four members that only their own holders use private.
- `81b1547c8b` Give the sheets about how a song is played and the song page's preview bar names no other Composable has.
- `25a1d4f0ae` Open the onboarding from Settings without a member of the view model that only forwarded.
- `29a22df0b4` Remove the back handler library's unused entry from the version catalog.
- `17b6ceb962` Say that two of the hook's fast checks are its own rather than the tests workflow's.
- `ead7e1e4c1` Keep the New style chip of a song's style sheet private and say where it stands.
- `30dfad2793` Keep ten declarations of the song view, the music, and the shared controls that only their own files use private.

## Index

| Plan | Title | Severity | Lane |
|---|---|---|---|
| 01 | Draw the clear button of both search fields with one Composable | medium | D |
| 02 | Split the song page's grid file by what its declarations are for | medium | G |

## Lanes

| Lane | Area | Plans | Files owned |
|---|---|---|---|
| D | the shared controls | 01 | `presentation/design-system/…/ui/components` (`SearchField.kt`, `appBar/`, the new files) |
| G | the song page's grid | 02 | `presentation/song-view/…/ui/songView/grid` |

**Merge order:** D, G. They share no file; G moves the most lines, so it lands on whatever D left.

## The challenge

One fresh agent tried to break both plans; both were amended, none dropped. 01: `FIELD_HEIGHT` has five readers, not
three (`FloatingPill.kt` reads it twice), the shared height got a file of its own, the modifier chain and the comments
each call keeps are written out, and the claim that a test guards the focus order was wrong. 02: `SongGridSearch.kt` has
no room for the search (455 lines), so it gets `SearchedGrid.kt`; no `private` has to widen; the move is one commit,
since `check_sizes.py` judges a moved function against its old self only within one change.

## Decisions

None open.

## Noted, not planned

Verified, each too small for a plan of its own or without one clear form; a change in its area takes it along, or a
later sweep plans it.

- **Storage types public in an implementation module**: `StorageDirectory`, `StoredFileInfo`, `BatchRead`, `ScanEntry`,
  `ScannedFile`, `FileStorage`, `FileSink`, and `FileSource` (`data/source/local/implementation/…/storage/file`) are used
  by nothing outside the module and could be `internal`. Left for a machine that compiles iOS, whose framework they are
  exported into.
- **`WholeDocumentRepository.writeData`** is called only by its test, which reaches every write through it; the rationale
  on it belongs on `transformAndWriteData`. A rewrite of a concurrency suite.
- **The PKCE request and code exchange are written for Dropbox and for Google Drive**, and `catalogueTransport` and
  `syncTransport` are one wrapper with two exception types. Sign-in for both services: it fits the sync library
  extraction.
- **`index.html`'s last script is about 1,380 lines** that no size check covers and no test loads (the tested scripts
  are found by their `id`). Moving it into files touches the first paint, the service worker's file list, and the build
  manifest's digests.
- **`SyncServiceStarter` and `ImportServiceStarter`** (`app/android`) run one state machine twice. Foreground service
  timing: it needs a device.
- **The desktop's operating system check** is written inline in `SystemRequests.kt` and `setLinuxWindowClassName` beside
  `isMacOs` and `isWindows` in `TitleBar.kt`; and `.githooks/verify` tests "nothing but Markdown" twice.
- **Constants declared twice that must match**: `VOLTA_TEXT_SCALE` (`PrintGridRows.kt`, `SongGridLine.kt`) and
  `LIT_TRACK_ALPHA` (`LaneBar.kt`, `GridLinePainting.kt`); `referencePitch()` in `BackingPlayer` and `PhrasePlayer`; the
  placing of a tab's words and fret figures in `PrintTabEngraver.kt` and `TabStaffLines.kt`.
- **Two New style chips** end a song's style rows (`NewStyleChip`, `NewStyleRowChip`), drawn differently: one UI per
  function, but merging them changes a look, which is the owner's.
- **Past the size limits already**, so their next change moves lines out first: `ImportController.kt` (798 lines),
  `CampfireViewModel.kt` (743), `SearchableTopAppBar.kt` (559), and the Composables `ExportScreen` (373 lines),
  `SongList` (320), `SetlistList` (280), `CampfireDialog` (254), `CampfireScreens` (236), `LoadedSongEditor` (219),
  `SongDetailsPage` (210), `SongDetailsScreen` (198), `PrintPages` (183), `SongPages` (178), `SongsScreen` (162),
  `ChordsScreen` (161). At the limit: `SyncEngine.kt` (500), `LibraryFiles.kt` (499), `UserPreferences.kt` (493).
- **`:domain:implementation` depends on `:data:formats`** only to catch the zip reader's two exceptions.

## Checked and found solid

Every string key (1,731), `campfire.*` property, version and plugin of the catalog, script, and shell function is
used; no dead top-level declaration in `:presentation` (2,147 names matched), `app/`, `tools/screenshots`, or the build
logic beyond those removed; no unused import, TODO, or commented-out code in `data/` and `domain/`; the use cases are
single-method; the module dependencies follow the api and implementation split; the `CLAUDE.md` files beside the code
changed since `613eecbb16` say nothing the code contradicts; the libraries' main files are within their budgets.

## Dropped after verification

- `SectionPlace` (`chart/SectionArrangement.kt`) cannot be private: `ReorderableSections.kt` reads it through an
  inferred type.
- `ChordProBlockTimings.timingOf` and `ChordProSummary.librarySources` are called only by tests, but mirror a twin's
  surface and are named by `libs/chordpro/CLAUDE.md`: left.
