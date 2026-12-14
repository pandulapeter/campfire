<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Remember in the sync index that a first sync decided to upload the demo library, so a resumed run never deletes it

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** all
**Files:** `data/sync/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/data/sync/implementation/run/PlantedFiles.kt`,
`.../run/SyncEngine.kt`, `.../run/SyncRun.kt` (`SyncPass`), `.../index/SyncIndexDocument.kt`, `.../run/CLAUDE.md`,
`.../index/CLAUDE.md` (only if the field needs a line there), `src/commonTest/.../run/SyncEnginePlantedDemoTest.kt`,
`src/desktopTest/resources/upgrade-6.0.0/preferences/sync-index.json` (new), `src/desktopTest/.../index/SyncIndexUpgradeFrom600Test.kt`
(new), `.../scheduling/SyncRunner.kt` (one argument). Lane: owns `data/sync/**` only.
**Challenged:** amended — the decision is reported before the pass's first operation (a kill between the first upload and
its record lost it), the completed engine index keeps it until the runner's final write (a Stop or failure while the
folder document settles saved an index with neither the flag nor a sync time), and the accepted stale case is named.

## Problem

`withUntouchedPlantedFilesLeftBehind` (`run/PlantedFiles.kt`) turns the upload of every untouched demo file into its
deletion here on a device that is still joining a folder in use:

```kotlin
if (hasSynced || remote.none { it.key.kind.isDocument }) return this
...
if (planted.isEmpty() || planted.any { (key, hash) -> hash != localHashes[key] }) return this
```

`SyncEngine.synchronize` passes `hasSynced = document.accountId == accountId && document.lastSyncedAt > 0`, and both the
"is the folder in use" and the "was one edited" questions are asked again on every pass of every run, against the
folder's current listing and the current plan. A run that is cut short (killed, stopped, offline) leaves `lastSyncedAt`
at 0 while every finished upload is already in the index and in the folder. So:

1. **Empty folder.** A fresh install with the demo library connects an empty folder. Pass 1 sees no document remotely,
   so the demo files are uploaded. The run is cut short after `song_1.cho` landed. Next run: still joining, and the
   folder now "holds a document" (the one this device just uploaded), so `song_2.cho` and the demo setlist, still
   untouched `Upload`s with `expectedRevision == null`, become `DeleteLocal`: they vanish here and never reach the folder.
   Proved with a probe in `SyncEnginePlantedDemoTest` (local `song_1`, `song_2`, `GIG` at their planted bytes; folder
   and index holding `song_1` only, `lastSyncedAt = 0`): after the run local and remote both hold `song_1` alone.
2. **One demo file edited here, folder in use.** The rule is "one edited here goes up anywhere, taking the untouched ones
   with it". Pass 1 uploads all of them; the run is cut short after the edited song landed. Next run: the edited song is
   in step, no longer an `Upload`, so `planted.any { hash != ... }` sees only untouched ones and deletes them here.
3. The same happens inside one run when a second pass occurs (a conflict from another device writing meanwhile) after a
   demo upload failed in the first pass.

Nothing the user wrote is lost (`DeleteLocal.plantedHash` is re-checked under the lock, and a setlist of the user's own
naming a demo song keeps it), but the demo library the user saw disappears from the device.

The index alone cannot tell these cases from the one commit `4643168c5d` was written for (a first run into a folder in
use cut short after its downloads): a cut-short run's downloads are indexed exactly as its uploads are, so "a remote
document the index knows" does not separate "uploaded by this device" from "downloaded from the folder".

## Fix

**Decision for the owner (a stored format gains a field).** Recommended default: option A.

- **A (recommended): remember the decision to upload.** Add to `SyncIndexDocument`

  ```kotlin
  /**
   * True once a run of a device still joining this folder (no run completed, see `PlantedFiles.kt`) decided that the
   * files the app planted go up: the folder held no document then, or one of them was edited here. Kept by every write of
   * that run and of the runs taking it up, so that a run cut short after its first uploads does not read the folder
   * those uploads made as one in use. Read only while [lastSyncedAt] is 0; [of] leaves it out, and `SyncRunner`'s
   * final write of a completed run clears it.
   */
  val plantedFilesGoUp: Boolean = false,
  ```

  Only the decision to upload needs storing: the decision to leave the demo behind is re-derived correctly on every
  run (the folder that held others' documents still does, and an edit made here since turns it into an upload, as the
  rule wants). Accepted: a decision stored for an empty folder holds while the folder fills from another device before
  the run is taken up (or after a Stop right after the decision, before any upload), so the rest of the demo goes up
  into it: what the same run would have done uninterrupted. Older builds read the sync index with `ignoreUnknownKeys = true` (`SyncIndexStore`), so they ignore the
  field and behave as today; the sync index is per device, never synced, and never in the system backup
  (`data/CLAUDE.md`), so nothing else reads it.
- **B (not recommended): stateless.** Count the folder as in use only where it holds a document that is not at a planted
  hash under its own name. It needs `RemoteFileState.contentHash` to be comparable with the local hash on every provider
  (Drive files may come without one), reads a folder holding only another device's untouched demo files as empty (the
  demo comes back whole there), and does not fix case 2.

Option A, step by step:

1. `SyncIndexDocument`: add the field above. `of` leaves it at its default.
2. `SyncPass` (`run/SyncRun.kt`): add `plantedFilesGoUp: Boolean`, and in `SyncEngine.apply`'s `record`, add it to the
   snapshot's `.copy(isRunInProgress = true, missingFolders = ...)` so that every index written during the run (and so
   the one a Stop or a deletion question saves through `SyncRunner.latestIndex`) carries it. `SyncRunner` changes
   only by step 3's one argument: its question path copies `missingFolders` onto the latest snapshot, which already holds the new field.
3. `SyncEngine.synchronize`: before the loop,
   `var plantedFilesGoUp = document.takeIf { it.accountId == accountId }?.plantedFilesGoUp == true`; pass it to the
   planted-files step and to each `SyncPass`; once the step decides to upload, set it true for the later passes too.
   Where a pass turns it from false to true, report it before `apply`: `run.onIndexChanged` with the pass's `index`
   (the immutable map the pass was planned from, so the KDoc's rule about `apply`'s own map is not crossed) built as
   `record` builds it, flag true. Otherwise the first index write carrying the flag comes from the first `record`,
   after that upload has landed, and a kill in between leaves files in the folder and the flag nowhere (today's bug
   again). The runner's first `scheduleIndexWrite` of a run writes at once, so the flag is on disk before an upload's
   round trip ends in practice. `Result.Completed`'s index is `of(...).copy(plantedFilesGoUp = plantedFilesGoUp)`:
   `SyncRunner` holds it as `latestIndex` while the folder document settles and the steps run, and a Stop or failure
   there saves it with `lastSyncedAt` still 0, so it must still carry the decision. `SyncRunner`'s `completed` copy
   (the one setting `lastSyncedAt = syncedAt`) adds `plantedFilesGoUp = false`.
4. `PlantedFiles.kt`: split the decision from the rewrite so the engine learns it. For example
   `withUntouchedPlantedFilesLeftBehind(..., hasSynced, plantedFilesGoUp, ...)` returning a small result
   (`PlantedFilesPlan(operations, goUp: Boolean)`) or a separate `plantedFilesGoUp(...)` predicate: on a joining device
   with at least one planted `Upload`, "go up" is `plantedFilesGoUp || remote.none { it.key.kind.isDocument } ||
   planted.any { hash != localHashes[key] }`; when it is true, the operations are returned unchanged and the engine
   stores true. `namedByUnplanted` stays as it is, asked only when leaving behind. Update the KDoc: the decision to
   upload is taken once and kept until a run completes; the decision to leave is taken again on each pass.
5. `run/CLAUDE.md`, bullet "An untouched demo file joins a folder in use by leaving": add that a joining run's decision
   to upload them (an empty folder, or one edited here) is kept in the index (`SyncIndexDocument.plantedFilesGoUp`)
   until a run completes, so a run taken up after the first uploads does not read the folder those uploads made as one
   in use, nor a demo file already uploaded as no longer edited.
6. Stored formats rule (`data/CLAUDE.md`): add `src/desktopTest/resources/upgrade-6.0.0/preferences/sync-index.json`,
   written by the 6.0.0 tag's own code (a worktree at `6.0.0`, a throwaway test saving a `SyncIndexDocument` of a
   cut-short first run through 6.0.0's `SyncIndexStore`: entries, `isRunInProgress = true`, `lastSyncedAt = 0`; never
   regenerated afterwards), and `SyncIndexUpgradeFrom600Test` reading it (entries kept, `plantedFilesGoUp` false) and
   saving it back with the field true and reading that. Such an index, taken up by the new build, still re-derives as
   today: accepted, once, for the devices mid-first-sync at the upgrade.

## Tests

In `SyncEnginePlantedDemoTest`, with the file's helpers (`synchronize`, `indexOf`, `song`, `GIG`):

- **A resumed first run into an empty folder uploads the rest of the demo library**: local `song(1)`, `song(2)`, and `GIG`
  at their planted bytes; the folder holds `song(1)` alone; document `indexOf(song(1) to planted).copy(lastSyncedAt = 0,
  plantedFilesGoUp = true)`; after the run both sides hold all three.
- **The first pass stores the decision**: an empty folder, a run whose provider fails (or the test stops it) after the
  first upload; the index snapshot handed to `onIndexChanged` holds `plantedFilesGoUp = true`. Where cutting a run short
  is awkward with `FakeSyncProvider`, assert on any snapshot of an ordinary run into an empty folder instead.
- **The edited-demo form**: local `song(1)` edited, `song(2)` and `GIG` untouched, folder holding a song of its own and
  `song(1)` at the edited bytes, index knowing both, `lastSyncedAt = 0`, `plantedFilesGoUp = true`: after the run the
  folder and the device hold `song(2)` and `GIG` too.
- **A Stop while the folder document settles keeps the decision**: if awkward to reach through the engine alone, assert
  that `Result.Completed.index` of a run into an empty folder holds `plantedFilesGoUp = true`.
- The existing `an untouched demo library is still left behind when the first run was cut short after its downloads`
  keeps passing unchanged (field false: re-derived, left behind).

Plus `SyncIndexUpgradeFrom600Test` above. Run `./gradlew :data:sync:implementation:desktopTest`.
