<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# The 68th review's plans

Reviewed at `e9701fa04` on `main`, 2026-12-04. Angle: the 14 commits since the 67th (Greek, the retrained page models), then
the device failing under the app (a full disk, locked or unreadable files, a missing folder, the process killed). Lean:
three reviewers, a docs check, a regression read, and a challenger.

## Headlines

- A song or setlist whose attributes cannot be read here is taken for a deleted one, and sync deletes it everywhere (01).
- A failed write of the preferences lets the next launch undo other devices' changes (02).
- Moving the `setlists` folder away deletes its setlists from the cloud without a question (03).

## Fixed during the review

| Commit | Message |
|---|---|
| `4119e0c62` | Find a Greek scale whose half-typed name ends in a capital sigma. |
| `b4b8068b6` | Correct the language count in the store screenshots skill. |
| `6da445f81` | Replace an existing file completely when an export is saved over it on Android. |
| `3f1815dff` | Say so when a song could not be exported on iOS. |
| `637f0f894` | Say that the device is full when a new song, a picture, or an import could not be saved. |
| `6f6b612be` | Wait for a file another program holds open on Windows. |
| `069d19148` | Update the notes on which Windows refusals the storage retries. |

## Index

| Plan | Title | Severity | Lane |
|---|---|---|---|
| 01 | List a library file whose attributes cannot be read | high (rare trigger) | S |
| 02 | Settle the synced preferences only once this device has stored them | medium | S |
| 03 | Ask before a library folder that is missing here deletes its files from the cloud | medium | S |

## Lane

One lane, S, in the order 01, 02, 03: 01 and 03 share the storage classes, 02 and 03 share `SyncRunner.kt`. It owns the files
the three plans name.

## The challenge

Run on all three plans; each was amended and none dropped. 01: the iOS read also took such a file for a missing one, and the
export would have failed on it. 02: values that could not be stored had to be taken back, or the next run uploaded them as
this device's own. 03: a setlist saved while the question was open recreated the folder and let the rest be deleted unasked.

## Decisions

- Sync always asks when a library folder is missing (the user, 2026-12-04). No decision is open.

## Checked and found solid

Greek strings, plurals, language lists, headings, and folding (no effect on other languages or on anything stored); the page
models' format; atomic writes, the sync index, transfers, credentials, and the first launch under failures; editor drafts, song
renames and deletions with their references, import staging, and the metronome's and tuner's interruptions (read, not run).

## Dropped after verification

- **A song or setlist leaves the list after one failed read**: documented behaviour (`SongRepository.refresh`). Keeping the entry
  was tried and taken back: an old setlist could then be written over a newer one that this version cannot decode.
- **Polytonic Greek titles are not folded when composed**: a documented limit (`Accents.kt`).

## Not planned (real, but too unlikely or small for their cost)

- A damaged `preferences.json` read as defaults, which sync then takes for removals of every per-song override, chord shape,
  and tag color. Writes are atomic, so it takes a bad sector or a broken hand edit.
- The iOS share inbox letting go of a shared text whose draft could not be stored: a full disk and a killed process together.
- An empty setlist left where creating one with songs fails on its second write.
