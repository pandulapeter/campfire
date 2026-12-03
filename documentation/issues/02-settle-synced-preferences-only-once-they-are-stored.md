<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Settle the synced preferences only once this device has stored them

**Kind:** bug (data loss)  ·  **Severity:** medium  ·  **Platforms:** all
**Challenged:** amended — values that could not be stored are taken back, or the next run uploads them as this device's
own; what is owed covers a cancelled write; the settled base survives an attempt that fails after it
**Files:** `UserPreferencesRepository.kt` (`:data:repository:api`), `UserPreferencesRepositoryImpl.kt` and
`base/WholeDocumentRepository.kt` (`:data:repository:implementation`), `merge/MergedFolderDocument.kt`,
`merge/MergedFolderDocumentCodec.kt`, `merge/CLAUDE.md`, `preferences/SyncedPreferencesCodec.kt`,
and `scheduling/SyncRunner.kt` (`:data:sync:implementation`), `WholeDocumentRepositoryTest.kt`,
`MergedFolderDocumentTest.kt`, `SyncRepositoryImplTest.kt`, and the fakes `NotesSettingsCodec.kt`, `FakeSyncCollaborators.kt`, and `RepositoryStubs.kt` (`:domain:implementation` tests)

## Problem

`MergedFolderDocument`'s KDoc: "The device's values are changed before the document is uploaded. The other way round, an
upload followed by a write that failed would leave this device's old values looking like changes made here since, and the
next run would undo the other devices' with them". But a failed write never reaches it: `WholeDocumentRepository.persistLatest`
catches it and keeps the value in memory, and `synchronize` goes on to `onLocalSettled(effectiveRemote)` and the upload.

Another device sets a transposition; a run here applies it, the write of `preferences.json` fails (a full disk, a locked
file), and the index records the new document as the base. The app is restarted before any later preference write
succeeds and loads the old file. The next run reads the old values as changes made here, uploads them, and undoes the
other device's change everywhere. A change of this device's own whose write failed is uploaded and then reverted the same way.

## Fix

- `WholeDocumentRepository` gains a protected function that takes `writeMutex`, writes the latest data if a write is owed,
  and answers whether nothing is owed. A write is owed where a change was published (a `@Volatile` flag set by `writeData`
  and `transformAndWriteData` as they publish) and the data on show is not `lastPersistedData`. That covers a write that
  failed and one cancelled before or while it ran, with nothing to keep in step in the catch. After a write that succeeds,
  a `DataState.Failure` still holding that data becomes `DataState.Idle`; any other state is left alone. A failure is
  logged and answered with false, `CancellationException` is rethrown. `writeMutex` is not reentrant, so it shares the
  write with `persistLatest` rather than calling it.
- `UserPreferencesRepository.ensureStored(): Boolean` exposes it. `MergedFolderDocumentCodec.ensureStored(): Boolean`
  passes it on.
- `MergedFolderDocument.synchronize` calls it after the `if (mergedValues != snapshot) { … }` block and before
  `onLocalSettled(effectiveRemote)`, in every attempt, whether or not this run applied anything. On false:
  - where this attempt applied values, it takes them back with `codec.apply(snapshot, since = mergedValues)`, marking
    `writtenBySync` the same way (one helper for both). Left in memory over the old base, they would read to the next run
    as changes made here, and win over a newer change of the device they came from. A value changed here meanwhile stays.
  - it logs a line and returns null, which `SyncRunner` already reports in `SyncSummary.failedSteps`. Every later run tries
    again, so only a `preferences.json` that can never be written keeps the step failing, and says so.
- `SyncRunner` keeps the last base `onLocalSettled` told it and saves `settled?.document ?: thatBase` (starting as
  `result.index.syncedPreferences`, the revision null as now). Today a null after the device's values were settled (the
  first attempt's upload conflicted and the second could not be stored, two conflicts, or a failed upload) saves the base
  from before, and the next run takes the other devices' values for this one's, the same loss. It is what a run stopped
  there already saves.
- Say all this in `synchronize`'s KDoc (null no longer always "leaves the previous one in place") and in
  `merge/CLAUDE.md`, whose last line says any other failure leaves the base unchanged.

## Tests

- `WholeDocumentRepositoryTest`: after a failed write, and after one cancelled while it waits for the storage, a second
  attempt that succeeds stores the latest data and answers true; one that fails again answers false; with nothing changed
  nothing is written.
- `MergedFolderDocumentTest`: with a codec that answers false, nothing is uploaded, `onLocalSettled` is not called, the
  result is null, and the device holds its values from before the run; another device then changes the same value again,
  and the next run, its codec answering true, settles on that newer value.
- `SyncRepositoryImplTest`: where the upload of the preferences fails for a reason that does not end the run, the saved base
  is the folder's document (`preferencesOnTheirWayUp`, with a base older than the folder's).
