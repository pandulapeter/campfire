<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: a first sync that lists the songs folder once, not once per download

**Status:** measure first. Nothing is designed or changed until step 1's figures show the gain is worth it. Written on
2026-12-20 against `main` at `bbd89aff34`, from the 86th review's plan and its challenge. The owner's ruling
(2026-12-19): sync works, nobody has reported a problem with it, and it is not restructured for a gain nobody has
measured. The cost below is an estimate from reading the code. Nothing has timed it yet.

## Measured

*(Left empty. The agent running `plans/mac-checks-before-6-2.md` (section 2, step 11) writes here, in a commit of its
own: the time of a first sync of a fresh device downloading 3,000 songs from Dropbox on the desktop, Android, and the
web, from `Sync: run started` to `Sync: run ended`, with the machine, the build, and the date.)*

## The cost, as read

Each download of a document asks, under `LibraryFileLock`, which spelling of its name this device holds
(`run/DocumentTransfers.kt`'s download, and `run/ConflictResolver.kt`'s `takeRemote` the same way):

```kotlin
val changed = libraryFileLock.withLock {
    val held = libraryFileLocalSource.spellingHeldOf(key)
    val current = libraryFileLocalSource.readLibraryFile(held.kind, held.name)
```

`spellingHeldOf` (`run/SyncNameFolding.kt`) calls `LibraryFileLocalSourceImpl.existingSpellingOf`:

```kotlin
override suspend fun existingSpellingOf(kind: SyncCollection, name: String) = if (fileStorage.exists(kind.directory, name)) {
    name
} else {
    val folded = LibraryFiles.identityKey(name)
    fileStorage.listNames(kind.directory).firstOrNull { LibraryFiles.identityKey(it) == folded }
}
```

On a first sync every name is new, so the `else` branch runs once per download. The i-th listing returns about i names,
so 3,000 songs come to about 4.5 million names listed and folded (NFC and a case fold each). All of it happens inside
`LibraryFileLock`, so the parallel downloads queue behind each other's listings, and a Save made meanwhile waits for
one. The review's estimate: a few seconds on the JVM, 15 to 60 seconds on the web, where OPFS lists a directory
asynchronously. `data/source/local/implementation/CLAUDE.md` names this listing as the one exception to "saving must
not list the directory". It is a known cost, not an oversight.

The listing is there for one case. A file saved meanwhile as `hallelujah.cho` must be the download's conflict, not a
twin of `Hallelujah.cho` on a file system that tells spellings apart (`TwoDeviceSyncTest`, `` `a song saved under
another spelling of a name while the run downloads it becomes a conflict` ``). Any change must keep that test green.

## Steps

### 1. Measure (the gate)

- **The whole run**: the Mac's three figures above.
- **The listing's share**: the same first sync with a scratch build (never committed) in which `existingSpellingOf`
  answers `name.takeIf { fileStorage.exists(kind.directory, name) }` without listing, on the same machine, same folder,
  nothing else running. The difference is what this plan can win. Where no account is at hand, time 3,000
  `existingSpellingOf` calls in growing directories offline instead: a scratch `desktopTest` over `JvmFileStorage` in a
  temporary folder, and a scratch `wasmJsBrowserTest` over OPFS in headless Chrome. Write both figures under Measured.
- **Worth it** only if the listing's share is more than 10 s, or more than a tenth of the run, on some platform. If it
  is less, remove this plan and its roadmap entry: the listing stays.

### 2. If it is worth it: the design ready for that case (re-read every file named before using it)

The signal that somebody else may have written is the lock itself, because every writer of a library document holds
`LibraryFileLock` from its check to its write (`data/sync/implementation/CLAUDE.md`, Locks). `LibraryChanges` is no such
signal: it is raised after the lock is let go (`SongRepositoryImpl.importSong`:
`nameMutex.withLock { libraryFileLock.withLock { … } }.also { libraryChanges.onLibraryChanged() }`), so the engine could
take the lock between an import's write and its signal.

1. **`LibraryFileLock`** (`data/source/local/api`) counts the holds that ended without sync seeing them:
   `var holdsUnseenBySync: Long` (private set), incremented in the `finally` of
   `withLock(isSeenBySync: Boolean = false, block)`, inside the mutex. The parameter is explicit, not a
   coroutine-context mark, so that a save made from inside an engine callback still counts as somebody else's.
2. **`isSeenBySync = true`** at every hold of the engine (`DocumentTransfers` download and deleteLocally, the four of
   `ConflictResolver`, `ImageTransfers` deleteLocally and bringDown, `ForeignIndexEntries`). It is also set on the
   repositories' re-reads, which write no file (`SongRepositoryImpl.reloadIntoCache`, `SetlistRepositoryImpl.refresh`,
   `StyleRepositoryImpl.refresh`): `SyncLibraryRefresher.scheduleLiveRefresh` runs them about once a second during a
   run, so counting them would cost a listing after each. A missed site costs only a listing. A writer wrongly marked
   would cost a twin, so nothing that calls a save, an import, a rename, or a deletion is marked.
3. **`run/HeldSpellings.kt`**, one per pass, held by `SyncPass`, built from the pass's `LocalListing` (document
   collections only: `states`, `tooLarge`, `unreadable`) and the count read under the lock just before
   `readLocalListing(...)`. It maps each folded key to its listed key.
   - `heldOf(key)`, called where `spellingHeldOf` is today. If the count has moved, it first rebuilds the map from the
     document folders' names (`libraryFileNames(kind)`, never `loadLibraryFiles()`, which stats every file, the
     pictures too). Then it answers `map[key.folded()] ?: key`. The result is one listing per outside write during a
     pass, never one per file.
   - `changed(key)`: the engine's own writes and deletions, through the `onLocalFileChanged` that `SyncEngine` hands to
     `SyncRun` (already called inside the lock), keep the map current.
   - `isUntouchedSinceListing(kinds)` serves item 5.
4. Delete `spellingHeldOf`. Replace `LibraryFileLocalSource.existingSpellingOf` with
   `suspend fun libraryFileNames(kind: SyncCollection): List<String>` in the interface, `LibraryFileLocalSourceImpl`,
   `FakeLibraryFileLocalSource`, and `FakeSongFolder`, so that no second lookup is left beside the map. Update
   `run/CLAUDE.md` ("A download is decided twice"), `data/sync/implementation/CLAUDE.md` (Locks), and the exception in
   `data/source/local/implementation/CLAUDE.md`.
5. Optional, only if the figures call for it: `ImageTransfers.namedNow` reads every referencing song before deleting
   pictures. When `isUntouchedSinceListing` holds, it can take the listing's `imageReferences` instead. Check first that
   those references are null wherever `namedNow()` would answer null. If they are not, leave this item out.

**Residue the design accepts:** a desktop user who makes `hallelujah.cho` by hand in the app's private data folder
during a pass is not seen. The engine then writes `Hallelujah.cho` beside it, and the next run reports the pair as a
case collision. Nothing is lost.

## Tests (step 2 only)

- `LibraryFileLockTest`: a hold with `isSeenBySync = true` leaves the count at 0. Read inside an outside hold, the
  count is still 0, and it is 1 once that hold ends.
- `SyncEngineNameFoldingTest` `` `a first sync lists the library once per pass, not once per download` `` (fails
  today): the fake counts its listings. A run downloading 64 new songs lists as often as one downloading 4. The
  provider's `onDownload` makes a re-read under `isSeenBySync = true`, so the test fails if a re-read is counted.
- `TwoDeviceSyncTest`'s spelling case stays green, with its meanwhile save made under the device's lock as the
  repositories make one.
- `SyncEngineNameFoldingTest` `` `a save under another spelling made after an earlier download of the pass is still
  seen` ``: two downloads, a save under the lock between them, and the second becomes a conflict, not a twin.
- The picture deletion cases of `SyncEngineReferencesTest` and `SyncPlannerImageTest` stay green.

`plans/sync-device-full.md` touches `LibraryFileLocalSource` and its fakes too. If both go ahead, land this one first.
