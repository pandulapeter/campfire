<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :data:repository:implementation

Nothing prints: failures without an exception go to the injected `Logger`, whose one `@Single`
(`DataRepositoryModule.logger()`) serves every module, sync included.

## `base/BaseLocalDataRepository` — read rules

New cached repositories extend it. `commonTest` covers these rules, none visible once a load has finished:

- Starts as `Loading(null)`; `loadDataIfNeeded()` reads under a `Mutex`, so parallel loads wait, not race.
- A re-read keeps the data on screen (`Loading(data)`); a failed read is `Failure(previous)`, never an empty list.
- `Failure` and `Loading` survive `updateData`: a change made before the first scan is not the library. The next
  `loadDataIfNeeded()` reads again although a change put data in the cache, and whenever it finds `Loading` (under the
  lock, an unfinished read). `Idle` is what the cover prune and the launch's deep link wait for.
- A write via `updateData` during a read makes that read go again once (its listing may predate the file); changes
  during the second read are applied onto its result instead, or a sync refreshing every second would keep a slow scan
  from finishing. Reapplying a transform is harmless (it replaces or drops the named files' entries from disk).
- `publishPartialData` (scan batches) publishes only while nothing is on screen, never during a re-read (the list would
  shrink and refill). Each batch gets the changes recorded since the read started.
- A failed or cancelled read falls back on the data from *before* it started, not what it published, plus changes that
  landed meanwhile; cancellation is rethrown.

## Writes

- Songs and setlists: a write changes one file and its cached entry through `updateData` (atomic, so a save during a
  rescan is not overwritten), replacing by file name, never appending (rows key by file name). Cached lists are
  unordered; ordering is the domain's job.
- Preferences only are written whole (`base/WholeDocumentRepository`). `writeData` publishes `Idle` at once (never a
  `Loading`, which readers take as "nothing read yet") before waiting on storage; writes are serialized and each writes
  what is published by then, so a burst ends in one write with the last change last on disk. A failed write becomes
  `Failure` only while its data is still on show.
- One preference changes through `transformAndWriteData` (`updateUserPreferences`), atomically on the state: the
  caller's copy (the ViewModel's is several `stateIn` hops behind) may miss the previous change. A no-op writes nothing.
- `refresh(fileNames)` updates under `LibraryFileLock`, which every write holds from file write to cache update, so it
  never undoes a concurrent save or delete. Unread repository → rescan.
- File write plus cache update is one `NonCancellable` step (a screen closing mid-write still leaves the cache right);
  locks are waited for cancellably.

### `SetlistRepositoryImpl`

- Every write holds one lock, plus `LibraryFileLock`, from reading the setlist **from its file** to the cache update:
  sync writes setlists behind the repository's back, and a change built on the stale cache would upload the old version
  over another device's edit. A gone file drops the setlist and changes nothing; an undecodable one is changed as
  cached, but one a newer version wrote is left alone, as if gone.
- **Every setlist has a date**: an import dates a dateless setlist with today (the demo's included) unless it replaces a
  library setlist, whose day it keeps. No read writes: an undated file is listed with today in memory
  (`ParsedSetlist.isDated` false). `writeDays` saves those days after `loadSetlistsIfNeeded` / `rescan` publish, from a
  fresh read under both locks, announcing nothing, so the next sync carries them; never inside the read itself (`latest`
  takes the read lock while holding the other two).
- `loadSetlistFileNamesNaming` reads every file afresh, outside the locks.

### `SongRepositoryImpl`

- `createSong`, `importSong`, and `copySongToItsName` share a lock: finding a free name and writing are two storage
  trips. A rename's copy leaves the list alone; `finishSongRename` swaps the old name for the new in one change (or
  lists both, where the old file stays or cannot be deleted). Every write holds `LibraryFileLock` (so sync cannot write
  between `saveSong`'s guard and the write).
- `saveSong(expectedText)` writes only while the file still holds exactly that text; otherwise it writes nothing, drops
  the cached text, and returns false so the caller rebuilds the edit.
- `saveEditedSong`, the editor's Save, always writes the typed text under the song's name. A file holding neither what the
  typing started from (`startingTextHash`) nor the typed text is first kept as a numbered copy, named as sync's conflict
  copies are, so a process killed in between loses neither; a copy that cannot be written fails the Save with the file as
  it was. An unknown start (a draft of an older version) overwrites.
- `editSongs` reads and writes each file under `LibraryFileLock`, carries on past failures (naming them), then re-reads
  the changed files and announces once: a few hundred `saveSong`s would be as many re-sorts.

## Others

- `SongContentRepositoryImpl`: LRU of 32 texts, at most a million characters (a larger text is not kept). Exports and
  the import's duplicate check pass `useCache = false`. A generation counter stops a read begun before an invalidation
  from caching its text. `invalidations` is a `StateFlow`, not events, so a busy collector cannot lose one; the
  ViewModel re-reads all open texts on each value.
- `EditorDraftRepositoryImpl`: writes serialized, so one made while typing and the post-save deletion keep order.
- `loadSongCredits` turns a failure into `SongCreditsState.Failed` (logged by class name only, like every catalogue
  failure) and null into `Unavailable`.

## The library's pictures

- `ImageRepositoryImpl` prunes like the covers (after a finished read, skipped when the named set is unchanged and no
  picture was written or let go since), but only under `withImagesKept`'s lock, from `loadSongsIfNeeded` (never the
  state that asked), and never while a song file of the folder is missing from the list (unreadable or too large: it may
  name the picture) or the songs' folder itself is missing (moved away in a file manager, it lists as empty). The editor's held names (or, until it reports, its saved draft's) are kept too. What the editor's
  text has named since it opened is moved to the draft shelf rather than deleted (never copied: a full device has no room
  for one; one that cannot be moved stays in the library until the next finished read), and kept there until the process
  ends, for an Undo after Save or a line cut from one song and pasted into another; so is what a deleted song named,
  for as long as its deletion can be restored. The library never holds a file only for a restore, so sync carries the
  deletion as any other.
- An import, a Save, and the placeholder's Add store pictures and write their songs inside one `withImagesKept`, so a
  prune never runs between the two. A sync run holds the pruning for its whole length (`withPruningHeld`, through
  `LibrarySyncObserver.duringRun`), its last refresh included, since its downloads write pictures before the songs
  naming them, read only as the refreshes catch up; a prune asked for meanwhile runs once after it.
- The draft shelf is tidied on launch, once the app has said what a restored Attachments sheet picked (keeping what the
  saved draft and the editor name, and what this process wrote; nothing at all where the draft is there and cannot be
  read, which `EditorDraftLocalSource` throws for) and emptied by `clearDraftImages`, both sparing what an open
  Attachments sheet picked (`holdPickedAttachments`), what this process pruned onto the shelf, and what the recent
  deletions name (`RecentlyDeletedRepository.heldFileNames`; a record that cannot be read may name anything, so nothing
  is deleted from either shelf while there is one). Besides them, only a deletion gone for good deletes from it.
- Locks are taken in one order: a restore's, `withImagesKept`'s, `LibraryFileLock`, the records'
  (`RecentlyDeletedRepositoryImpl`): a deletion writes its record before its file goes, under the file lock.
- Sync decides its deletions of pictures inside `withImagesKept` and keeps `heldNames` (the editor's) too; what the
  recent deletions name it leaves in place, for the prune after the run to shelve.
- **Attachments are kept exactly as pictures are**: the same shelves, pruning, and holds, every "named" set being
  `libraryFilesNamedBy` / `Song.libraryFileNames`. An attachment is judged by its size and the extension it arrived with
  only (`LibraryImages.examineAttachment`). Save copies a draft file into the library by the content name it took at
  intake, checked by hashing it where it lies (`hashImage`, never a whole read), the next name where the library holds
  other bytes under it; a copy, not a move, since the editor's Undo may bring back a line whose library file a later
  Save pruned. Everything that hashes or examines a file runs on `environment.computation`, since the editor calls from
  the main thread. An import's staged file is never read whole but by an import preview showing it.

## The import's downloads

- `ImportDownloadRepositoryImpl.download` streams into `DownloadIntake`, which decides by the first four bytes: a zip's
  go to `ImportStagingLocalSource.receiveArchive` within `MAX_STAGED_ARCHIVE_SIZE`, anything else into memory within
  `MAX_ARCHIVE_SIZE`, since the import unpacks a staged file as an archive. Any answer but the file, a throw, or a
  cancellation abandons the staged copy (its request with it, under `NonCancellable`).

## The cover copies

- `CoverArtRepositoryImpl` watches `SongRepository.songs` and, after each finished read (`Idle` only, never scan
  batches, which would prune covers of songs not read yet) with a changed address set, deletes every copy no song names
  (search thumbnails included) and forgets the no-cover answers of those addresses. A copy written since for an address
  no song names makes the next finished read prune even with the same address set.
- Downloads run in the repository's own scope (a row scrolled away must not cancel another row's wait); one per address;
  at most `MAX_CONCURRENT_DOWNLOADS` at once, and one with no callers left by its turn is skipped (a fling would queue a
  request per row, the HTTP timeout counting the queue). A non-cover answer is kept as an empty copy and not asked again
  until no song names it or the cache is cleared (Settings → Library, after a confirmation, offered only while copies
  take space); an unreachable address not for a minute or until the next cover search. A download in flight at a clear
  can still write after it.
- Searches append each catalogue's results as it answers (`searchCatalogues`), so the grid only grows at its end.
