<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: a sync that fills the device says so and stops fetching what cannot fit

**Status:** not started. Written on 2026-12-20 against `main` at `bbd89aff34`, from the 86th review's plan as its
challenge redesigned it. Held back on purpose: sync is not restructured before the release after 6.1.0 (the owner,
2026-12-19), and the design relies on each platform's answer for free space, which nobody has checked on every
platform. Section "Before it lands" says what has to be proven first. `run/` is
`data/sync/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/data/sync/implementation/run/`.

## Problem

A phone with 30 MB free syncs a folder holding a 45 MB attachment, or runs out of room halfway through a first sync.
The write throws a `LibraryStorageException` caused by an `OutOfSpaceException`. Every platform wraps it that way:
`JvmFileSink`, `FoundationFileStorage` and `PosixFileSink` on iOS, and `OpfsFileSink`'s `QuotaExceededError` on the
web. `SyncEngine` treats it as one file's failure:

```kotlin
} catch (exception: Exception) {
    if (exception.endsTheRun) throw exception
    failedOutcome(operation.key, exception.message)
}
...
private val Exception.endsTheRun
    get() = this is CancellationException || this is SyncRunEndingException
```

The run goes on. Every later download is fetched whole (`ImageTransfers.bringDown` holds the whole file before the
write) and thrown away the same way. The run ends as `Success` with those names under "failed", and every later run
(each return to the front, each edit) downloads the same 45 MB again. Settings has the right sentence,
`settings_sync_failed_local_full` ("This device is full, so nothing more can be downloaded. Free up some space on it
and sync again."), but shows it only for a run that throws (`SyncRunner`:
`isOutOfSpace() -> SyncFailureReason.LOCAL_STORAGE_FULL`). No sync test covers a write refused for space.

Ending the run at the first refusal is no fix. Downloads are order 2, document uploads order 3, deletions orders 4
and 5 (`SyncOperation.order`). One file that cannot fit would then stop this device's edits from going up for as long
as that file is in the folder. Today the edits do go up.

## Design

Fail per file, as today, but ask before fetching, and say so. Nothing is remembered between runs.

A remembered "size that did not fit" was the first design, and the challenge rejected it. After the user frees space,
a 3 KB song refused on a full phone would make every automatic run skip every download of 3 KB or more, until Sync now
or a restart.

1. **`SyncSummary`** (`:data:model`, `sync/SyncState.kt`) gains `val isLocalStorageFull: Boolean = false`, which
   `SyncSummaries.plus` ORs. It is held in memory only, with no serializer, so this is no format change.
2. **`LibraryFileLocalSource`** gains `suspend fun availableSpace(kind: SyncCollection): Long?`, which returns
   `fileStorage.availableSpace(kind.directory)`, or null where the storage cannot say.
3. **Before the request**: `SyncPass.downloadWithinLimit` (`run/SyncFileLimits.kt`) is the one path every document
   and picture download takes:

   ```kotlin
   internal suspend fun SyncPass.downloadWithinLimit(key: SyncKey): RemoteDocument {
       val size = remoteFiles[key]?.size ?: 0
       val limit = key.kind.maxSize
       if (size > limit) error("The remote file is $size bytes, which is more than the $limit a run downloads.")
       return run.provider.download(key.kind, key.name, maxSize = limit)
   }
   ```

   After the size limit check, it throws `OutOfSpaceException()` without fetching where
   `availableSpace(key.kind)?.let { size > it } == true`, `size` being the listing's. Its two callers
   (`DocumentTransfers.download`, `ImageTransfers.bringDown`) hand it the local source. There is no margin: a file that
   just fits is tried. The space is asked again for each download, since it changes as the run writes.
4. **`SyncEngine.runOperation`**'s catch: where `exception.isOutOfSpace()`, the outcome is `failedOutcome(...)` with
   `summary = SyncSummary(failed = listOf(key.name), isLocalStorageFull = true)`. This covers step 3's refusal and a
   write the platform refuses, including a conflict's numbered copy in `ConflictResolver`.
5. **`SyncSettings`** (`presentation/feature-settings/.../screens/settings/SyncSettings.kt`): in the
   `SyncOutcome.Success` branch of `statusText`, `settings_sync_failed_local_full` goes first in the
   `listOfNotNull(...)` where `outcome.summary.isLocalStorageFull`, before the line naming the failed files. No new
   string.
6. `run/CLAUDE.md`, Failures: "a download larger than the space the device has left is failed without being fetched,
   and a write refused for space fails its file. Uploads and deletions go on, and the summary says the device is full
   (`SyncSummary.isLocalStorageFull`). Nothing is remembered: each run asks the storage again."

What this does in each case:

- The 45 MB attachment on a phone with 30 MB free is never fetched. It is named as failed, with the sentence, on every
  run until there is room. Then the next run of any kind brings it down, with nothing to press.
- Space freed by the user, or by the run's own deletions (order 4, after the downloads), is seen by the next run.
- A storage that cannot say (null), or says more than it can hold, fetches and fails at the write, as today. The
  summary is still flagged.
- An index write refused for space still ends the run as `LOCAL_STORAGE_FULL`, as today.

## The risk that held it back

The design trusts `FileStorage.availableSpace` on the normal path. That function was written as "only an early answer"
for the import's budget (`StagingLedger`). If a platform answers too low, every download larger than that answer is
skipped on a device with plenty of room. That would be a sync that silently stops bringing files down, which is worse
than today's wasted downloads. What the code answers today:

- **Web**: `OpfsFileStorage.availableSpace` is `navigator.storage.estimate()`'s quota minus usage. It answers null for
  Chrome's fixed "usage + 10 GiB". The KDoc calls Safari's figure "imprecise on purpose", and Firefox's group limit is
  an estimate too. Of all the platforms, this one is most likely to answer too low.
- **iOS**: `FoundationFileStorage` reads `NSURLVolumeAvailableCapacityForImportantUsageKey` and falls back to **`0L`**
  where the key is missing: `(values?.get(...) as? NSNumber)?.longLongValue ?: 0L`. With this design, a missing key
  would skip every download. Make that fallback `null` before anything else.
- **Android and desktop**: `JvmFileStorage` returns `File.usableSpace` of the nearest existing folder. On Android, the
  system can free cache space on demand (`StorageManager.getAllocatableBytes` can be larger), so `usableSpace` errs
  low on a nearly full phone. That would be a refusal where the write would have succeeded.

## Before it lands

Each item is a test or a run on a real platform, recorded in the commit's message or in this plan:

1. iOS: the `0L` fallback becomes `null`, with a test, landed first and on its own.
2. On every platform (Android emulator and a real phone, the iOS simulator and a device, Windows, macOS, Linux,
   Chrome, Firefox, Safari), with plenty of room, `availableSpace(StorageDirectory.SONGS)` is non-null where expected
   and at least the free space the system reports. The existing `FileStorageContractTest` can assert "null or
   positive" on every target. The rest is one run per platform with the figure logged.
3. A first sync of 3,000 songs and a few 20 MB attachments on each of those platforms skips nothing (the
   `plans/mac-checks-before-6-2.md` folder and recipe serve here).
4. If one platform cannot be trusted, land a narrower variant instead of special-casing it. The pass asks for free
   space only after its first write refused for space (a flag on `SyncPass`, which lives for one run). A normal run
   then never depends on the answer, the case that matters (a full device) is still caught at the second file, and
   nothing outlives the run.

## Tests

`SyncEngineTest`, with `FakeLibraryFileLocalSource` gaining `var availableSpace: Long? = null` (for every kind) and
`var maxWrittenSize: Int? = null` (its `writeLibraryFile` throws
`LibraryStorageException("Could not write.", OutOfSpaceException())` above it):

- `` `a file larger than the space left is not fetched, fails alone, and the edits still go up` `` (fails today): 1 MiB
  available, a 2 MiB library file and two small songs in the folder, one edited song here. The two songs are written,
  the edit is uploaded, the large file is in `summary.failed` with `isLocalStorageFull`, and the provider downloaded it
  0 times (use `FakeSyncProvider`'s counters, or add a per-key count). A second run with 8 MiB available writes it,
  and the summary is not flagged.
- `` `a write refused for space where the storage cannot say fails its file and flags the summary` `` (fails today):
  `availableSpace` null, `maxWrittenSize` 1 MiB, the same folder. The large file is fetched once and fails, the summary
  is flagged, and the small songs and the upload are done.
- For item 4's variant, if taken: a run where the first large write is refused asks for free space before the next
  fetch and skips a second large file. A run with no refusal never asks (the fake counts the calls).

`plans/first-sync-listing.md` touches `LibraryFileLocalSource` and its fakes too. If both go ahead, that one lands
first.
