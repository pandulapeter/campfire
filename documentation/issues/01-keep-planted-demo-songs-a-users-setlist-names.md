<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Upload an untouched demo song that a setlist of the user's own names, instead of deleting it on a first sync into a folder in use

**Challenged:** amended — `run/` stays generic (the reference names its target collection instead of the engine knowing
songs and setlists, and is its own type rather than `SyncReferences`, whose contract is content files); a local document
of a referencing collection that could not be read (or is too large) stops the rule instead of counting as naming
nothing, since the lock's re-check compares only the song's own bytes and would not save it; the race with a setlist
saved between planning and the deletion is named as accepted; the rule is unreleased (added after 5.8.2), so 5.8.2
devices see only an ordinary upload.

**Kind:** bug (data loss)  ·  **Severity:** medium  ·  **Platforms:** all
**Files:** `data/sync/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/data/sync/implementation/run/PlantedFiles.kt`,
`data/sync/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/data/sync/implementation/run/SyncEngine.kt`,
`data/sync/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/data/sync/implementation/run/DocumentReferences.kt` (new),
`data/sync/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/data/sync/implementation/FakeSyncCollaborators.kt`,
`data/sync/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/data/sync/implementation/LibrarySyncRules.kt`,
`data/sync/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/data/sync/implementation/Module.kt`,
`data/source/local/api/src/commonMain/kotlin/com/pandulapeter/campfire/data/source/local/api/SetlistComparison.kt`,
`data/source/local/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/data/source/local/implementation/source/SetlistComparisonImpl.kt`,
`data/source/local/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/data/source/local/implementation/source/SetlistComparisonImplTest.kt`,
`data/sync/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/data/sync/implementation/SyncEngineFixtures.kt`,
`data/sync/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/data/sync/implementation/run/SyncEnginePlantedDemoTest.kt`,
any other `SyncEngine(` construction in `data/sync/implementation/src/commonTest` (`SyncEngineRestoreTest.kt`, `OtherAppLibrary.kt`, `SyncEngineDamagedCopyTest.kt`),
`data/sync/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/data/sync/implementation/run/CLAUDE.md`,
`data/sync/implementation/CLAUDE.md`, `data/source/local/api/CLAUDE.md`

## Problem

On a device's first sync into a cloud folder that already holds documents, every demo file the app planted and nobody
has touched since is turned from an upload into a local deletion
(`data/sync/implementation/.../run/PlantedFiles.kt`, `withUntouchedPlantedFilesLeftBehind`):

```kotlin
val planted = filter { operation ->
    operation is SyncOperation.Upload && operation.expectedRevision == null && operation.key.kind.isDocument && operation.key !in knownKeys
}.mapNotNull { operation -> plantedContentHash(operation.key)?.let { operation.key to it } }.toMap()
// The planted documents name each other (Campfire's demo setlist its songs): one edited here goes up, so they all do,
// or it would name documents that exist nowhere.
if (planted.any { (key, hash) -> hash != localHashes[key] }) return this
return map { operation -> planted[operation.key]?.let { SyncOperation.DeleteLocal(operation.key, plantedHash = it) } ?: operation }
```

The only escape is a *planted* document edited here. A setlist the user made themselves (never planted, so not in
`planted`) that names a demo song is not looked at: the demo song is deleted locally, the user's setlist uploads naming
a song that now exists nowhere, and the song's per-song entries in the synced preferences go with the song. The engine
cannot see it, since it reads no setlist: `LibrarySyncRules.references` maps only songs (to the pictures and
attachments they name), and the KDoc says "Setlists name none". The gap is written down as known in
`data/sync/implementation/.../run/CLAUDE.md`:

> A setlist of the user's own naming an untouched demo song is not seen (the engine reads no setlist): that song is
> still left behind.

It is reachable by anyone who built a setlist around the demo songs before turning sync on, and by every upgrader from
5.8.2, whose preferences carry `demoLibraryContentHashes` (`DemoLibraryRepositoryImpl.rememberDemoLibraryFiles`,
recorded at planting time). The setlist names songs by file name, extension included
(`{"file": "traditional_american-house_of_the_rising_sun.cho", ...}` in `SetlistSongDocument.file`).

## Fix

Keep (upload) every planted document that a local, non-planted document names, and keep the rule's other behaviour as
it is (an untouched demo library joining a folder in use still leaves; an edited planted file still takes the others
up).

1. **Teach the engine which songs a setlist names, without it reading the format.** Add to `SetlistComparison`
   (`:data:source:local:api`, sync's one look inside a setlist) `fun songFilesNamedBy(bytes: ByteArray): Set<String>`:
   the `file` values of `SetlistDocument.songs`, empty for bytes that are not a setlist document. Implement it in
   `SetlistComparisonImpl` with the same `decodedOrNull()`. Add it to the two test fakes in
   `FakeSyncCollaborators.kt`: `NoSetlistComparison` names nothing; `DayBlindSetlistComparison` (or a new fake) reads
   the tests' `songs:a,b` token as `a.cho`, `b.cho`, so the engine's handling is tested rather than the JSON.
   (Option: a new interface beside it; one method on the existing interface is smaller and keeps sync's one look inside
   a setlist in one place. Recommended: the method, renaming nothing.)
2. **Expose it to the engine as a document reference, keeping `run/` free of Campfire's collections** (`run/` imports
   no `LibraryCollections`; `PlantedFiles.kt` knows only `isDocument`). Add in `run/` a small type of its own, not
   `SyncReferences` (whose KDoc and every consumer, `SyncPlanner.referencing`, `ImageTransfers`, `LostFileRestorer`,
   mean content files kept from deletion; songs must not enter that path):

   ```kotlin
   /** Which documents of [target] a document of the referencing collection names (Campfire: a setlist, its songs). */
   internal class DocumentReferences(val target: SyncCollection, val namedBy: (ByteArray) -> Set<String>)
   ```

   In `LibrarySyncRules` add `fun documentReferences(setlistComparison: SetlistComparison): Map<SyncCollection,
   DocumentReferences>` = `mapOf(LibraryCollections.SETLISTS to DocumentReferences(LibraryCollections.SONGS,
   setlistComparison::songFilesNamedBy))`. Pass it as a new `SyncEngine` constructor value, from `Module.kt`'s
   `syncEngine(...)` (which already receives `setlistComparison`), from `SyncEngineFixtures.synchronize` (built from its
   `setlistComparison` parameter, so no new fixture parameter is needed), and from every other `SyncEngine(`
   construction in `commonTest` (`SyncEngineRestoreTest.kt`, `SyncEngineDamagedCopyTest.kt`, `OtherAppLibrary.kt`:
   `emptyMap()`). No default value on the constructor.
3. **Read it only when the rule would fire.** Give `withUntouchedPlantedFilesLeftBehind` a new `suspend` parameter,
   `namedByUnplanted: suspend (planted: Set<SyncKey>) -> Set<SyncKey>?`, built in `SyncEngine` beside the call
   (`SyncEngine.kt`, the `.withUntouchedPlantedFilesLeftBehind(local, remote, knownKeys = …, plantedContentHash = …)`
   line), so the function stays free of I/O and testable. The lambda:
   - returns `emptySet()` at once when no key of `planted` is in a target collection;
   - returns `null` (the rule does not fire: `return this`, everything uploads) when the pass's `localListing` has an
     `unreadable` or `tooLarge` key in a referencing collection, or when a read below throws or answers null. What
     cannot be read is never read as "names nothing": the lock's re-check (`plantedHash`) compares only the song's own
     bytes, so it would not save a song an unread setlist names. An upload too many is the safe side;
   - otherwise reads, through `libraryFileLocalSource.readLibraryFile`, every local document of a referencing collection
     that is not itself in `planted`, and maps each name its `namedBy` answers to the `SyncKey` of the target collection
     whose name matches it by `LibraryFiles.isSameLibraryName` (identity key, never `==`; setlists name songs by file
     name with the extension, `SetlistSongDocument.file`, matched the same way by `SetlistRepositoryImpl`).

   Back in `withUntouchedPlantedFilesLeftBehind`, after the "one edited here" check: a key of `planted` in the returned
   set stays an `Upload`; the rest of `planted` becomes deletions as today. The planted demo setlist itself is in
   `planted`, so it is not read and still leaves with the untouched demo songs no setlist of the user's names. This runs
   only where untouched planted documents meet a folder that holds documents, so an ordinary run reads nothing more.

   Accepted, not fixed: a setlist naming a demo song that is saved between the plan and that song's deletion under the
   lock is not seen (the re-check reads only the song). The window is one pass of a first sync; the setlist uploads
   naming a song gone, exactly as every such setlist does today.

   Cross-version: the rule was added after 5.8.2 (`git show 5.8.2:…/run/PlantedFiles.kt` has no such file), and a 5.8.2
   device uploads its whole demo library into any folder. A demo song kept here is an ordinary upload to every version;
   nothing about the deletion guard, "an edit beats a deletion", or the index changes (no deletion is added, only
   removed).
4. **Docs.** Replace the "A setlist of the user's own naming an untouched demo song is not seen" sentence in
   `run/CLAUDE.md` with the new rule (a planted document a non-planted local document names goes up; an unreadable one
   in a referencing collection keeps them all); update the KDoc of `PlantedFiles.kt`, `LibrarySyncRules` ("Setlists name
   none" becomes "name no content file; their songs are read only for planted files, `documentReferences`"),
   `SyncEngine`'s class KDoc paragraph on what the engine asks of a document's inside, and the `SetlistComparison`
   lines of `data/source/local/api/CLAUDE.md` and `data/sync/implementation/CLAUDE.md` (constructor values).

## Tests

- `SyncEnginePlantedDemoTest` (`data/sync/implementation` `commonTest`), with a fake `SetlistComparison` that reads the
  tests' `songs:` token:
  - *an untouched demo song a setlist of the user's own names is uploaded into a folder that holds documents*: local
    `song(1)` and `song(2)` (planted, untouched), the planted `GIG` setlist untouched, and a non-planted setlist naming
    `song_1` in a case the file does not use (pins `isSameLibraryName`); the folder holds `song(3)`. Expect `song(1)`
    and the user's setlist on both sides, `song(2)` and `GIG` gone from both. Run once without the fix and see it fail.
  - *an unreadable setlist here keeps the untouched demo library*: the same, with the user's setlist's read throwing
    (`FakeLibraryFileLocalSource`'s `onRead`); expect no local deletion of `song(1)` or `song(2)`.
- The existing *untouched demo library joining a folder that holds documents* test keeps passing unchanged.
- A direct test of `withUntouchedPlantedFilesLeftBehind` is optional; the engine tests above cover it.
- `SetlistComparisonImplTest`: `songFilesNamedBy` returns the `file` values of a real setlist document, and an empty set
  for bytes that are not one.
