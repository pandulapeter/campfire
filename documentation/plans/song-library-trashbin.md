<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: a Trash for deleted songs

**Status:** draft, checked against the code on 2026-12-23 (`main` at 0c0200671d). Nothing is implemented. The owner's
answers on [export](#export) and [sync](#sync) come first: they decide how much of the storage below is needed.

## Goal

Deleting a song from the library is reversible after the message's Undo has gone and after the app is restarted. The
song waits in a **Trash** that behaves like a permanent setlist on the Setlists screen, hidden while it is empty:

- the Trash lists every deleted song, with **Restore** and **Delete** on each, and a way to empty the whole Trash;
- songs in the Trash are not in the song library, its search, filters, random picks, pickers, or any other setlist;
- **Delete** on a song in the library moves it to the Trash instead of deleting its file;
- **Delete** on a song in the Trash deletes it permanently;
- **Restore** puts the song back where it was, as far as the library can still tell.

## What is there today

- `DeleteSongUseCaseImpl` deletes the `.cho` file at once, stops its shared link, and removes its entries from every
  setlist and its saved overrides through `followSongReferences`. `SongDeletionController` offers Undo in the message for
  as long as it is up. `RestoreSongUseCaseImpl` can write the song back only during that time: it uses the
  `DeletedSong` the deletion returned (the text, each setlist's entries, the overrides) and the pictures/attachments
  that `ImageRepository.keepForUndo` moved aside. Once the message is gone or the process ends, nothing can restore it.
- The library is files under `library/`: `songs/*.cho`, `setlists/*.setlist.json`, `styles/*.style`, and content-named
  pictures and attachments in `files/`. A setlist entry names a song by file name; `SetlistWithSongs` keeps an entry
  whose file is missing as `Entry.Missing`. `Setlist` carries `fileName`, title, description, date, countdown, archived
  and entries; `SetlistDocument` keeps fields it does not know.
- `ImageRepository` deletes pictures and attachments once no song in `LibraryCollections.SONGS` names them
  (`libraryFilesNamedBy`). Sync mirrors `LibraryCollections` (`songs`, `setlists`, `styles`, `files`), with
  `LibrarySyncRules.references` naming the files a song keeps. `ExportLibraryUseCaseImpl` writes the folders' songs,
  setlists, styles and files into the library archive; preferences are not exported.
- The song library, setlist resolution, search and counts all come from `GetScreenDataUseCaseImpl` through
  `LibraryState` and `SetlistsController` (`ListedSetlists`, `SetlistWithSongs`). Delete is reached from
  `DialogType.DeleteSong` and `DeleteSongConfirmation`.

## Three options

### Option A — Trash as a built-in setlist, files stay in `songs/`

The Trash is a real `Setlist` file in `setlists/`, marked with an `isTrash` flag (default false on `Setlist` and
`SetlistDocument`). It is created on the first deletion and is not one of the user's setlists: it cannot be renamed,
deleted, archived, shared, reordered, searched, sorted among the others, or picked by "add to setlist". Its stored
title and date are placeholders; the UI always calls it Trash. When emptied it leaves the list (the file may be kept
empty or removed and recreated; removing it keeps older builds from showing an empty "Trash" setlist).

Moving a song to the Trash adds its file name to that setlist and nothing else: the `.cho` stays in `songs/`, its
entries stay in the other setlists, its overrides stay in preferences, and the pictures/attachments stay named by the
song in `songs/`. Every view of the active library derives the trashed names from the flagged setlist and hides them:
`GetScreenDataUseCaseImpl`/`LoadScreenDataUseCaseImpl` (songs, tags, languages, counts, sections, random picks),
`LibraryState` (search index and lookups), `SetlistsController`/`SetlistWithSongs` (other setlists drop trashed entries
rather than show them as missing), and the setlist/PDF/backing consumers of those entries. Restoring removes the entry
from the Trash and the song is back in the library and in its old setlists without rewriting a file. Deleting
permanently removes the Trash entry and runs the existing deletion walk (file, other setlists, overrides, shared link),
after which the picture pruning removes what nothing else names. Emptying the Trash does that for every entry and
leaves the ones that failed.

**Pros:** reuses the existing setlist storage, conflict handling, export archive and whole-library backup for the
Trash marker, with no new folder or sync collection. Keeping the file in `songs/` keeps its pictures/attachments,
setlist placement and overrides alive for free, and makes Restore cheap and identity-preserving (no free-name search or
re-import). Older builds lose nothing: they see the song and a normal setlist named Trash, and own edits keep working.

**Cons:** the files are still in `songs/`, so the Trash is only hidden by the app's filter; a user opening the library
folder, an older build, or a raw export sees the songs as ordinary songs (and a normal setlist named Trash). Every
consumer of songs and setlist entries must respect the filter, and the special setlist needs guards wherever setlists
are edited, picked, counted, shared or imported. A backup's flagged "Trash" setlist has to be recognized on import
(restoring the hidden state) but not turned into a second built-in Trash when an ordinary setlist is imported. An older
build can delete the Trash setlist as if it were an ordinary one, which brings its songs back into the library.

### Option B — Trash as a new library collection, files move to `library/trash/`

Add `LibraryCollections.TRASH` and a `TrashRepository`/local source. A song entering the Trash is written to a single
record in `library/trash/` carrying the song text and what `DeletedSong` carries today (original name, setlist entries,
overrides), and its `.cho` is removed from `songs/`; setlist entries are cleaned as a deletion does now, with the
record's snapshot used to restore them later. The Trash list is a synthesized list on the Setlists screen, not a real
setlist. `LibrarySyncRules.references` adds the Trash collection to the documents naming `files/`, and the library
archive, import, sync index and platform backups learn the new folder.

**Pros:** `songs/` really contains only active songs, so the song library, search, random picks and every song picker
need no trashed-song filter. Restoring can reuse `RestoreSongUseCase` and its placement/name-collision logic with a
persistent record. Permanent deletion is a file deletion in the Trash folder, and a synced collection keeps devices in
step on where a song is.

**Cons:** the most machinery: a new sync collection and stored collection id, new local source and repository, sync
reference rules, index/upgrade handling, archive layout and import handling, platform backup allow-lists, and library
size accounting. Moving a song touches two files or folders, so a process ending between them needs a recovery rule and
sync sees a delete plus a create; conflicts with another device restoring/deleting at once need cases in
`TwoDeviceSyncTest`. Most importantly, older builds do not know the `trash/` collection or its references: once a song
disappears from `songs/` they see a deletion and prune pictures/attachments that only the trashed song names, so sync
between old and new builds can lose the very files Restore needs unless that is solved first (for example by keeping
the old song record in a place older builds still read as naming its files).

### Option C — A soft-delete marker away from the songs, no real setlist

Keep the song file in `songs/` and record its file name in a small trash list in preferences or a synced folder
document (`trashedSongFileNames` or records with order and time). The Trash UI is synthesized from that list, as in
Option B; active-library views filter the names as in Option A. Because the file, its setlist entries and its
overrides are untouched, Restore only clears the name; permanent delete runs the existing deletion path for the song
and clears its name. No flagged setlist and no new library collection.

**Pros:** the smallest storage change, with no special setlist to guard and no folder/sync collection. Data,
pictures/attachments, setlist positions and overrides stay exactly as Option A, and older builds keep working as
ordinary builds (with the same visibility limitation as Option A). Restore is just clearing a marker.

**Cons:** the marker sits outside the exported library files. A library archive either carries trashed songs as
ordinary active songs (unless filtered out, which makes the deletion permanent in the backup) or needs a new marker in
the export; preferences are not exported. If the marker is in preferences, it syncs only with the preferences categories
a device shares, may be dropped when an older build writes the document, and conflicts or a reset can bring hidden songs
back; a dedicated synced folder document avoids some of that but is another sync step to add. Every song/setlist
consumer still needs the same filter and audit as Option A, and a song file removed outside Campfire leaves a dangling
name to clean up.

### Compared

| | Option A (built-in setlist) | Option B (`trash/` collection) | Option C (soft-delete marker) |
|---|---|---|---|
| Files in `songs/` | stay | move to `trash/` | stay |
| Restore keeps placement, overrides, pictures | yes, untouched | from snapshot; pictures depend on reference rules | yes, untouched |
| New storage / sync work | flagged setlist; filtering | new collection, index, backup, archive, references | small marker; sync/export handling |
| Older builds | see songs active; may delete "Trash" | see deletion; can prune trashed songs' files | see songs active; may drop marker |
| Main risk | filter gaps and special-setlist guards | cross-version picture/file loss; moving files | marker outside export; preferences sync |

## Recommendation

**Option A**, unless the owner considers `.cho` files remaining in `songs/` unacceptable or needs older builds not to
show trashed songs at all. It fits the requested permanent setlist directly, needs no new storage folder or sync
collection, and keeps the existing restore guarantees (setlists, overrides, pictures, attachments, file name) without a
persistent snapshot of `DeletedSong`. Option B is the cleanest long-term model if a dedicated folder is wanted, but its
older-build picture/attachment pruning problem must be solved before it can sync safely. Option C is the least code,
but putting the Trash state outside the exported library makes backups and synced devices weaker for little saving over
Option A once the same filtering has been built.

## Shared behavior

- **The existing delete and Undo path gives way to the Trash.** The move-to-Trash action replaces deleting from the
  song's menu, the editor and selection actions; the confirmation and strings say the song moves to the Trash (a
  shared song still warns that its link stops now, as today). The message after it can still offer a quick Undo that
  restores from the Trash, but the song is now recoverable after the message is gone too. The permanent delete has no
  Undo. Removing a song from a setlist is a different action and stays a removal.
- **Sharing stops when the song enters the Trash**, so a hidden song's link does not keep working; this matches what
  deleting already promises and `RestoreSongUseCase`'s rule that an ended link never comes back. If the owner would
  rather keep the link alive until permanent deletion, that is a separate change to the confirmation and sharing tests.
- **Screens showing the song close and its cached text/draft is released when it leaves for the Trash**, as they do
  now; restoring does not reopen them. Performance mode hides the Restore/Delete actions as it hides other edits.
- **Emptying the Trash** is an action on the Trash header with a confirmation naming the count; it deletes each entry
  permanently, keeps any failed ones in the list (like `deleteEach`), and reports the failure.

## Decisions for the owner

### Export

- **Single songs, selections, setlists, PDFs and shared links never include trashed songs or the Trash setlist.**
  They are hidden from the library and from other setlists, so there is nothing to choose or share.
- **The whole-library archive should include the Trash** so a backup restores the library as it was, including what is
  still recoverable. In Option A the songs are in `songs/` already and the flagged Trash setlist travels beside the
  other setlists; importing the archive must recognize it as the library's Trash rather than as a normal setlist.
  Older builds opening the archive will see trashed songs as ordinary songs. If the owner prefers the archive to hold
  only active songs, export must filter both the songs and the Trash marker, and restoring a backup would make a
  trash deletion permanent; say so in the export's own description if chosen.

### Sync

- **Yes: when Sync is on, the Trash and its state should travel with the library.** Otherwise one device hides a
  deleted song while another still lists and edits it as active, and a permanent deletion on one device deletes the
  file another device still shows as hidden. In Option A the files stay in `songs/` and the flagged setlist syncs
  through the `setlists` collection with no new rules; moving to Trash changes only setlist metadata, restoring changes
  it back, and permanent deletion/emptying propagates as file and setlist changes. In Option B the `trash` collection
  and its file references must sync; in Option C the marker must live in a synced document, not only in preferences
  categories each device opts into.
- **Older builds in a shared folder** still show trashed songs as ordinary songs (Options A and C), and in Option A can
  remove the Trash setlist; in Option B they treat a move to the Trash as a deletion and risk pruning its
  pictures/attachments. That is a known compatibility cost of every option until devices update; it should be named in
  the sync notes and covered by a mixed-behavior test for whatever storage is chosen.

## Steps

1. **Storage and domain move/restore/delete.** Option A: add `isTrash` to `Setlist`, `SetlistDocument`, and its
   mappers, with upgrade/round-trip tests; give `SetlistRepository` a way to ensure and observe the Trash setlist and
   reject user edits to it (rename, archive, delete, duplicate, import-as-user). Add move-to-Trash, restore-from-Trash,
   permanent-delete and empty-Trash use cases and their controllers, reusing `followSongReferences`, shared-link stop,
   `ImageRepository` pruning and `deleteEach` failure handling. Update `SongDeletionController`/tests and strings
   (`songs_delete_song*`, new Trash/Restore/Empty strings in every language).
2. **One active-library projection.** Derive trashed identity keys (`LibraryFiles.identityKey`) once, expose them to
   `GetScreenDataUseCaseImpl`/`LoadScreenDataUseCaseImpl` and `LibraryState`, and hide those songs from songs, filters,
   counts, search, random picks, setlist resolution (`SetlistWithSongs` drops entries rather than marking them missing),
   setlist/backing/PDF/export consumers, and the song pickers. Tests cover a trashed song in a song list, in another
   setlist, in search, in tags, in a picker and in an export.
3. **Trash UI.** List the Trash on the Setlists screen only while non-empty, as a setlist-like section with Restore and
   Delete on each row and Empty Trash in its header; keep it out of search, archive filtering, sorting, reordering,
   sharing, the add-to-setlist picker, placeholder counts and empty-library states. Keep its header/actions uneditable
   and refresh the delete confirmation. Add UI tests for moving, restoring, permanently deleting one, emptying, hidden
   while empty, and performance mode.
4. **Archive, sync and import.** Update `ExportLibraryUseCaseImpl`, archive import and `ExportLibraryUseCase` tests for
   the decided export rule; add trash move/restore/permanent-delete cases to `TwoDeviceSyncTest`/`SyncSimulationTest`
   and to the import tests (flagged Trash from a backup recognized once, ordinary setlist import unaffected). Verify
   pictures and attachments survive a move and restore, and are pruned only after permanent deletion.
5. **Docs.** Add the Trash to `data/CLAUDE.md`'s library layout if storage changed, `presentation/state/CLAUDE.md`,
   `presentation/feature-songs`' and `presentation/feature-setlists`' screen `CLAUDE.md` rules, and
   `domain/implementation/CLAUDE.md`; link this plan from `documentation/ROADMAP.md` when it is accepted.

## Verification

Run `./gradlew desktopTest`, `./gradlew :tools:screenshots:test`, and `./gradlew spotlessCheck`, with the new and
updated tests in `domain`, `presentation:state`, `presentation:feature-songs`, `presentation:feature-setlists`,
`presentation:feature-export`, `data:repository:implementation`, `data:source:local:implementation`, and
`data:sync:implementation`. Manually check a library of several setlists: delete a song, restart, confirm it is gone
from the song list, search, random picks and other setlists but present in Trash; restore it and confirm its file name,
setlist places, overrides and pictures return; delete permanently, confirm it is gone from the folder, setlists and
preferences, and that an attachment shared with another song stays until that song is deleted too.
