<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# googleDrive

Google Drive behind `SyncProvider`, under `drive.file` alone (the app sees only what it made), designed in
`documentation/plans/google-drive-sync.md` (D3–D7). Not yet in `SyncProviders`: it joins with D2's sign-in.

- **Folders are found by mark, never by name**: `appProperties.campfire` = `library`, a collection id, or `shared`, so
  the user may rename or move them. Their ids are kept in the credentials' `extras` (`googleDrive.folder.*`) and
  confirmed by id first, since a search may miss a new folder. Duplicates (two devices connecting at once) are all
  read; their files move into the oldest (a collection folder left in a duplicate library too), and a duplicate a
  listing showed empty is trashed only once that listing saw a file made a day after it (Drive's times, never the
  device's clock) and nothing is live in it just before, so a device still writing into it is never lost.
- **A library the user trashed and restored** is the oldest folder, so it is written into and its songs keep their names
  (the current versions numbered beside them), but its folder documents give way: while there are several libraries, a
  document made since the newest library folder was made stands over an older one (`DriveListing`), so preferences and
  shares made meanwhile are kept and the restored ones go to the trash (the owner's ruling, 2026-12-07).
- **Versions are files**: Drive has no conditional write. An edit creates a new file (`replaces=<old id>`), then trashes
  the old one marked `supersededBy=<new id>`; a revision is `<fileId>:<headRevisionId>`. A head that moved in between
  (a writer outside Campfire) untrashes the old one, so both stand. Two Campfire devices editing at once both stand
  too, and `DriveListing` numbers the later as a conflict copy (documents) or keeps the oldest (anything else).
- **Names repeat in Drive**; `DriveListing` turns each folder into the unique names (folded by `LibraryFiles.identityKey`)
  the engine expects, and the repairs it asks for are best effort: a failed one is asked again by the next listing.
- **Listings make no promise** (S6): this process's own writes are laid over them for ten minutes (`DriveOverlay`),
  repairs included; a file a listing still shows after its trash is dropped by its trash flag (`children`); `stillHolds`
  asks each file by id, and a shared copy is never answered gone from a listing alone: every id the shared folder's
  listing now, the last listing, or anything this process saw names for the copy is asked by id. `incompleteSearch`
  fails the call.
  `stillHolds` answers a file only while its listed name is still the one asked about: a conflict copy numbered aside
  is no longer held under its old name.
- **A restore writes a new file** with the trashed one's bytes, never untrashes it: the old revision may still be in a
  device's index, which would never download it again.
- **No name is ever put in a query** (`q`): folders are asked by mark or parent, and files are found in listings.
- **Creates use generated ids** (`DriveIds`), so a create resent after a lost answer is a 409, read as created.
- **Shared copies are updated in place**, the one exception to versions being files: the link is the file's id. A copy
  gone answers a conflict, never a new file.
- **The change feed polls** (`DriveChangeFeed`, every 30 s for four minutes): Drive has no long poll. A superseded
  version's trash is no deletion, shared copies are never reported, and a trashed library folder is a document change,
  so a run follows. A file deleted for good comes as its id alone (`DriveFolderView` remembers every id it saw): a
  deletion only while its last listed name still leads to it, else ignored, since Drive purges replaced versions from
  the trash and other devices' stopped copies routinely, and Campfire itself only ever trashes.
- **Disconnect never revokes**: Google ends every client's grant with one revocation, other devices' included.
- **`googleDriveSyncProvider` is the one public way in**, for the app's wiring and other modules' tests alike; the class
  and its parts stay internal (the provider's surface once it is a library, `sync-library-extraction.md`).
- Tests run the real provider over `FakeDrive` (`:data:source:remote:testing`), which answers the REST calls in Drive's
  own shapes and can lag, hide, lose answers, and race a request (`beforeRequest`).
