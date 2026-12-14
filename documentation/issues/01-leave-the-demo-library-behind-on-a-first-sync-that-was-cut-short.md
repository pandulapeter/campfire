<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Leave the untouched demo library behind on a first sync that was cut short, too

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** all
**Files:** `data/sync/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/data/sync/implementation/run/PlantedFiles.kt`,
`…/run/SyncEngine.kt`, `…/run/CLAUDE.md`,
`data/sync/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/data/sync/implementation/run/SyncEnginePlantedDemoTest.kt`
**Challenged:** amended — the check also requires the stored index to be this account's (as the engine's own reading of
the index does), the connection facts it rests on are stated as checked rather than left to the lane, the fixture is
named (`indexOf(…).copy(lastSyncedAt = 0)`), and a test for another account's index was added.

## Problem

A fresh install plants the demo library. When that device joins a cloud folder that already holds documents, the
untouched demo files are deleted here instead of uploaded, since the folder's owner may have deleted the demo long ago
(`withUntouchedPlantedFilesLeftBehind`). Commit `401d549e93` (reviewed at `0f0287092b`) changed how "joining" is told, so
that demo songs added back in Settings on a device that already syncs go up:

```kotlin
// PlantedFiles.kt
if (knownKeys.isNotEmpty() || remote.none { it.key.kind.isDocument }) return this
val localHashes = local.associate { it.key to it.hash }
val planted = filter { operation ->
    operation is SyncOperation.Upload && operation.expectedRevision == null && operation.key.kind.isDocument
}.mapNotNull { operation -> plantedContentHash(operation.key)?.let { operation.key to it } }.toMap()
```

"Joining" is now "the index is still empty". The index is not empty only after a finished run, though: `SyncRunner`
saves a snapshot after every finished operation (`onIndexChanged = { snapshot -> … scheduleIndexWrite(marked) }`), and
`SyncEngine` applies a plan in the order of `SyncOperation.order`, downloads (2) before local deletions (4).

So: a fresh install with the demo planted connects a folder of a few hundred songs whose owner deleted the demo. The
first run downloads part of the library, each download saved to the index, and is cut short before its deletions (the
app killed, iOS suspending it, the network dropping; a first sync is the longest run there is). On the next run
`knownKeys` is not empty, the function returns at once, and the demo songs and setlist are uploaded as new files to
every device. Before `401d549e93` the per-key test (`operation.key !in knownKeys`) survived a partly filled index. A
later pass of the same run sees the filled index as well (`prepared.knownKeys` is read from the index of each pass).
Nothing is lost, but files the folder's owner removed come back everywhere, which is what the rule exists to prevent.

## Fix

Tell a device that has synced with the folder by a run that got to its end, not by an index with entries.
`SyncIndexDocument.lastSyncedAt` is 0 ("0 when no run has finished yet") until `SyncRunner`'s `Completed` branch writes
`engineIndex.copy(lastSyncedAt = syncedAt, …)` ("Any run that got to the end, whatever files it could not move"). Checked
against the connection code, so no lane needs to again:

- A run that ends with a deletion question, is stopped, fails, or is cut short writes the engine's snapshots
  (`SyncIndexDocument.of(…, lastSyncedAt = run.lastSyncedAt, …)`), which carry the value the run started from, so a
  first run that never finished leaves 0, however many entries it saved.
- Connecting another account resets the index (`AuthorizationCompletion`: `if (document != null && document.accountId
  != account.indexKey()) { indexStore.save(SyncIndexDocument()) … }`), and Disconnect, "Move to another service"
  included, and forgetting a previous installation's connection clear it (`indexStore.clear()`), so a device joining a
  folder starts at 0. Authorizing the same account again keeps the index and its time, rightly: that device has synced
  with that folder.
- One gap: an index that could not be read at connect is left for the run (`loadOrNull()` is null, nothing is reset),
  and if it later reads as another account's, the engine ignores its entries (`document.takeIf { it.accountId ==
  accountId }`) but `document.lastSyncedAt` would still be above 0. So the check asks for both, as the engine's own
  reading of the index does.

Changes:

- In `PlantedFiles.kt`, replace the `knownKeys: Set<SyncKey>` parameter of `withUntouchedPlantedFilesLeftBehind` with
  `hasSynced: Boolean` and its first line with `if (hasSynced || remote.none { it.key.kind.isDocument }) return this`
  Rewrite the KDoc sentence "A device joining is one whose index
  ([knownKeys]) is still empty" to say a device joining is one no run of which has got to its end with this account's
  folder ([hasSynced]), so a first run cut short, stopped by a question, or failed is still joining when it is taken up
  again.
- In `SyncEngine.synchronize`, at the call
  `.withUntouchedPlantedFilesLeftBehind(local, remote, knownKeys = prepared.knownKeys, plantedContentHash = plantedContentHash)`,
  pass `hasSynced = document.accountId == accountId && document.lastSyncedAt > 0`. `document` is `synchronize`'s own
  parameter, the index the run started from, constant over both passes, so the second pass of a first run is still
  joining although the first one filled the index (`prepared.knownKeys` is still passed to `runDeletions.check`,
  unchanged).
- A file a resumed run has already downloaded is in the index and so is no `Upload` with a null `expectedRevision`; only
  planted, untouched, never-synced documents are turned into deletions, as before.
- In `run/CLAUDE.md`, the bullet "**An untouched demo file joins a folder in use by leaving**": replace "on a device
  whose index is still empty" with "on a device no run of which has got to its end with this folder
  (`lastSyncedAt` still 0, so a first run cut short after its downloads is still joining)".

## Tests

In `SyncEnginePlantedDemoTest` (`data/sync/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/data/sync/implementation/run/`),
beside `an untouched demo library joining a folder that holds documents is removed here and never uploaded`, built as
that test is (a `FakeLibraryFileLocalSource` with the planted song and setlist, a `FakeSyncProvider`, the same
`plantedContentHash`):

- `` `an untouched demo library is still left behind when the first run was cut short after its downloads` ``: the
  folder holds `song(2)` and `song(3)`, this device holds the planted demo and `song(2)` (downloaded by the run cut
  short), and the stored index is `indexOf(song(2) to theirs).copy(lastSyncedAt = 0)`; after a run the demo files are
  gone here, none was uploaded, and `song(3)` arrived. Run it once without the fix and see it fail (the lane report says
  so, nothing else does).
- `` `an untouched demo library is left behind in a folder joined after another account's` ``: the stored index is
  `indexOf(song(2) to theirs).copy(accountId = "another")` (its `lastSyncedAt` is the fixture's 1); the demo is deleted
  here and never uploaded.
- `an untouched demo library added back on a device that has synced with the folder is uploaded` keeps passing as it
  is: `indexOf` writes `lastSyncedAt = 1` and `ACCOUNT_ID`, the account `synchronize` runs as.
