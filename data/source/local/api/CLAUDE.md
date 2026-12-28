<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :data:source:local:api

Plain suspend functions over `:data:model` types: no flows, no platform types.

## Rules

- **File naming is the storage layer's business.** Callers hand over a title, artist, and text; the source names,
  normalizes, and suffixes the file. `importFileName` is the naming rule alone (nothing read or written), so an import
  can predict collisions; it names a song by its header, the arriving name standing in only where there is no title.
  `shouldReplace` on `importSong` / `importSetlist` is the only way either writes over a taken name.
- **Missing vs. unreadable**: `readLibraryFile` and `loadSyncIndex` answer null only for a file that is not there; an
  unreadable one throws `LibraryStorageException`, since sync would carry a missing file out as a deletion and a missing
  index would undo every deletion since the last run. `loadUserPreferences()` never returns null (missing means
  defaults) and throws for an unreadable document, since defaults would be saved over it; a document that does not
  decode loses only its bad fields. Credentials that can never be read again count as none; ones refused for a moment (a
  refusing Keystore or Keychain, a file somebody else holds) throw `LibraryStorageException`, so nothing saves over
  them. An editor draft that does not decode counts as none; an unreadable one throws
  `LibraryStorageException`, so that the next edit does not write over it. An unreadable Backing draft is set aside
  (`backing-draft.cho.bad`) and counts as none; it throws only where it cannot be set aside.

## Sources

- Every setlist write returns the setlist with its new file size, so the cache never lists.
- `ArchiveLocalSource`: nested archives (by name, or by bytes under any name but a document's; an unknown non-binary
  name, or a text name over the text limit, is peeked at) are unpacked in place, three levels deep, within one inflation
  budget; tools' hidden files (`._name.cho`) and everything inside a hidden folder are dropped unreported; every other
  unread entry comes back as `ImportedFile.unread`, and one bad entry never fails the archive, but for the database
  of OnSong's library. Another app's document
  that is no archive (a JSON export) comes back as its songs, in an archive and loose through `songsIn`. A ChordPro
  song comes back with the pictures and attachments it names from the same archive (`ImportedFile.images`); a picture
  no song names stays unread and reported, one a song takes is reported with it. `unpack` reads an archive in the
  staging folder, staging pictures, attachments, and nested archives in the archive's own request within the disk, and
  holds the request to its entry and held-directory caps.
  `pack` dates entries only when asked (`isDated`, what the user saves); undated, the same files always pack to the
  same bytes, for copies compared by their bytes.
- `DocumentLocalSource`: on `Dispatchers.Default`; null means unsupported or unreadable; cancellation propagates.
- `LibraryFileLocalSource` (the library as bytes for sync) never looks inside files, so unparseable songs still travel.
  `writeLibraryFileToFreeName` lands a conflict copy as ` (2)` on a name also free in the cloud folder;
  `numberedVariantHolding` finds one already holding the incoming bytes, so sync reuses it; `existingSpellingOf` finds a
  file under any case or Unicode form of a name, so sync writes over it rather than beside it.
- `SetlistComparison` is sync's one look inside a file (setlists differing only in their day, or a file before a read
  dated it, and the song files one names, read only to keep a planted demo song). False, null, or empty for non-setlist
  bytes.
- Outside `library/`, never exported, synced, or backed up: `CoverArtLocalSource` (never throws),
  `SyncCredentialsLocalSource`, `SyncIndexLocalSource` (also the forget-credentials-owed note), `CreatedLibraryFiles`
  (what sync's `run/CreatedFiles` reads; the storage marks, `noteCreated` on the song and setlist sources adding an
  import's songs in one write and a restore that finds its text there), `SharedLinksLocalSource`
  (mirror and journal, opaque, null only when missing), `EditorDraftLocalSource`, `BackingDraftLocalSource`, and
  `ImportStagingLocalSource` (the launch's cleanup of earlier sessions' staged files; `receiveArchive`, a download's or
  an arriving file's archive (`:data:model`'s `ReceivedArchive`, written front to back or taken whole from a platform's
  own file handle) in a request of its own, which anything but `finish` deletes with its request; whether a staged file
  is still whole; and a settled import's requests deleted). `ImageLocalSource.moveStagedFile` is the one way a staged
  file reaches the library: moved, never written over a file of its name, never read whole but on the web.
