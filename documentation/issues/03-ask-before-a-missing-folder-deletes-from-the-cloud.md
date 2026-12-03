<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Ask before a library folder that is missing here deletes its files from the cloud

**Kind:** bug (data loss)  ·  **Severity:** medium  ·  **Platforms:** Android, desktop, iOS
**Challenged:** amended — a setlist saved while the question is open recreated the folder, and the next run deleted the
rest unasked, so the index remembers what was asked; only a missing folder's own deletions ask; fewer files change
**Files:** `FileStorage.kt`, `JvmFileStorage.kt`, `FoundationFileStorage.kt`, and `LibraryFileLocalSourceImpl.kt` (`:data:source:local:implementation`), `LibraryFileLocalSource.kt`
(`:data:source:local:api`), `run/LocalListingReader.kt`, `run/SyncEngine.kt`, `run/RunDeletions.kt`, `run/DeletionGuard.kt`,
`run/CLAUDE.md`, `index/SyncIndexDocument.kt`, and `scheduling/SyncRunner.kt` (`:data:sync:implementation`), and the tests
`FileStorageContractTest.kt`, `FakeLibraryFileLocalSource.kt`, `DeletionGuardTest.kt`, `SyncEngineDeletionGuardTest.kt`, `SyncRepositoryImplTest.kt`

The user decided on 2026-12-04 that sync always asks here.

## Problem

`SyncEngine`: `isLocalListingEmpty = local.none { it.key.kind.isDocument }`. The guard's rule that a vanished library always
asks applies only where songs and setlists are both gone. A missing folder lists as empty (`JvmFileStorage.listPaths`
catches `NoSuchFileException`; iOS does the same). On iOS the library is visible in the Files app: with 200 songs and 15
setlists, dragging `setlists` elsewhere makes the next run delete all 15 from the cloud, and every device follows.

## Fix

The app deletes files and never these folders, and a collection with index entries had a folder once, so a folder that is
missing while the index knows documents of it is an accident to ask about. One emptied file by file still never asks.

- `FileStorage.isDirectoryThere(directory)`, true by default, which is the web's answer (nothing outside the page can remove
  an OPFS directory, and a handle creates it). JVM `!Files.notExists(path)` (so one that cannot be checked counts as there),
  iOS `fileExistsAtPath`. `LibraryFileLocalSource.isFolderMissing(kind)` passes it on.
- `readLocalListing` asks it for every document collection (`collections.all`, filtered by `isDocument`) *before* it lists,
  so a save recreating the folder meanwhile does not hide it, and `LocalListing` carries the missing ones.
- **Remembered while the question is open.** The question stands in Settings, and a user who sees no setlists may well make
  one: that save recreates the folder, and the run it schedules, or the next launch's, would find 15 deletions out of 215 and a
  folder that is there, and delete them unasked. So `SyncIndexDocument` gains `missingFolders: Set<String> = emptySet()`
  (collection ids), `DeletionsNeedConfirmation` carries the missing collections (empty by default), and `SyncRunner` writes
  them into the index it saves with the question. `SyncEngine` adds the document's own (same `accountId` only) to the
  listing's. `SyncIndexDocument.of` leaves the field out, so a run that completes, answered or with the folder put back,
  clears it. An old index lacks the field, which `SyncPlannerUpgradeFrom520Test`'s fixture reads: no new one is needed.
- `SyncEngine` hands `RunDeletions.check` / `DeletionGuard.check` the widened answer: no document listed here at all, or a
  `DeleteRemote` in the plan for a document of a missing collection. Judged by the plan rather than the index, so a missing
  folder whose files are gone from the cloud too does not make one deleted song ask. Rename `isLocalListingEmpty` to
  `isLocalFolderLost` throughout, and reword the guard's comment and `run/CLAUDE.md`'s line on the deletion guard. Only the
  remote direction changes.

The existing question and both of its answers are used as they are: "keep" downloads the files again and creates the folder,
"delete" empties the collection's index entries, so nothing asks again. No legitimate state has the one without the other:
the index is in no device backup and goes with the app's data, Settings' deletion leaves the folders (and comes answered),
and a collection never used has no entries. A folder that was recreated before any run saw it missing is not noticed.

## Tests

- `FileStorageContractTest`: a directory is there after a write and after its last file is deleted; on a file system that can
  lack one (an open property, false in the web's subclass) it is not there before the first write, nor once deleted behind
  the storage's back.
- `SyncEngineDeletionGuardTest`: 20 synced songs and 2 synced setlists with the setlists' folder missing stop and ask; the same
  with the folder there and empty delete the 2 in the cloud without asking; a missing folder whose collection the index does
  not know asks nothing, and neither does one deleted song beside a missing folder whose files are gone from the cloud too.
  Give `FakeLibraryFileLocalSource` a settable set of missing collections, empty by default.
- `SyncRepositoryImplTest`: after that question, a setlist saved here (the folder there again) and another run ask again and
  delete nothing in the cloud; "keep" then brings the setlists back, and the saved index no longer names the folder.
