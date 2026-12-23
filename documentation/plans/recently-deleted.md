<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: Recently deleted

**Status:** not started; nothing left to decide. Builds on the Undo after deleting a song or a setlist, which is not
released yet and does not have to wait for this.

## Goal

A song or setlist deleted by mistake can be brought back for 30 days, on the device that deleted it. Today only the
message's Undo does that, for about ten seconds, and nothing of it outlives the process. The clouds are no answer: a
device without sync has none, and a file taken back out of Google Drive's trash by hand stays deleted
(`googleDrive/CLAUDE.md`).

## Behaviour

- **Deleting stays a real deletion**: the file leaves the library, its shared link ends, and sync carries the deletion as
  now. What Undo already captures is also written to the device.
- **Settings → Library gets a "Recently deleted" row**, there only while it holds something, with the count and the space
  taken. It opens a sheet, newest first: the title, song or setlist, when it was deleted, **Restore**, and the app's
  `RemoveButton` to delete it now; **Delete all** at the end. Both deletions ask first, since nothing undoes them.
- **Undo is Restore of the entry just made**, by one code path, and takes the entry out of the list.
- **Restore** does what Undo does: back into its setlists, with its saved settings, pictures, and attachments, under a
  numbered name if its own was taken. The entry goes only once the file is written, so a failed Restore can be repeated.
- **After 30 days** an entry is deleted on the next launch, with the files only it held.
- **The delete confirmations** say that it can be restored for 30 days from Settings. They stay: a deletion ends a
  shared link for good and reaches every synced device.
- **Delete library stays permanent**, and empties this list too: someone clearing a device expects nothing left on it.
- **Read only mode**, and songs switched off, hide the row.

Left out on purpose:

- **Syncing, exporting, or backing up the list**: it would need a new collection or a hidden marker, both of which older
  versions misread. A deletion that arrives by sync is listed on the device that made it, not here.
- **A Trash among the setlists, or deleted songs kept in `songs/`**: every list, search, picker, export, and import would
  have to filter them, and two devices deleting at once would conflict over the marker.
- **Styles, and earlier versions of an edited song**: neither is a deletion of a song or setlist.
- **A setting for the 30 days.**

## Technical shape

- **Storage**: `deleted/<id>.json` beside `library/`, one record per deletion: a format version, the time, and either what
  `DeletedSong` holds (file name, text, each setlist's entries, overrides) or a whole `Setlist`, `unknownFields` included. A new
  `StorageDirectory`, answered `false` in `isInDeviceBackup`; Android's backup rules are allow-lists and leave it out
  already. A record that cannot be decoded is left out of the list and logged.
- **Written after the deletion**, once the walk over the setlists and preferences has said what it removed: a full device
  has room only then. If the write fails, the deletion stands and Undo still works from memory, as it does today. A
  process killed between the two loses the entry (accepted).
- **Pictures and attachments** wait on the draft shelf, where a prune already moves what `keepForUndo` names.
  `ImageRepositoryImpl.deletedSongFiles` becomes the names the records hold, plus those of an Undo with no record:
  - read before the first prune and the launch's tidying, so a prune cut short by the process ending still moves them;
  - kept by both callers of `tidyDraftShelf` (launch and `clearDraftImages`); `prunedToDraft` alone lasts one process;
  - where the records cannot be read, nothing is tidied, as for an unreadable editor draft;
  - released when an entry goes, deleting from the shelf only what no other record, editor, or draft still names.
- **Domain**: a `RecentlyDeletedRepository`; `DeleteSongUseCase` and `DeleteSetlistUseCase` write the record, and the two
  restore use cases remove it. New use cases list, delete one, and delete all. `DeleteLibraryUseCase` deletes all.
- **Expiry** compares the device's clock with the record's time; a time in the future is kept.

## Steps

1. The records: storage, mapper, repository, and expiry, with round-trip tests (a setlist's unknown fields, an unreadable
   record, 30 days, a future time).
2. The files: holding, both tidyings, and release. `ImageRepositoryImplTest`: a deleted song's picture survives a restart
   and an editor closing, one shared by two entries goes with the last, and unreadable records delete nothing.
3. The use cases and Undo through the record. Tests: restore after a restart, a failed record write, a failed restore
   keeping its entry, and a song and its setlist both deleted, where restoring the setlist first gives the song its place
   back. One `TwoDeviceSyncTest` case: restored after the deletion synced, the song returns to both devices.
4. The row, the sheet, and the confirmations, with strings in every language, and one UI test: delete, let the message go,
   restart, restore from Settings.
5. Docs: `data/CLAUDE.md`'s layout, the pictures' rules in `data/repository/implementation/CLAUDE.md`,
   `domain/implementation/CLAUDE.md`, `ui/screens/settings`, and a line in the root's product rules.
