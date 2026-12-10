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
D3–D7 of its plan (`git show c95eeaf34:documentation/plans/google-drive-sync.md`). In `SyncProviders` only where the
platform's keys are complete
(the module's `CLAUDE.md`).

- **Folders are found by mark, never by name**: `appProperties.campfire` = `library`, a collection id, or `shared`, so
  the user may rename or move them. Their ids are kept in the credentials' `extras` (`googleDrive.folder.*`) and
  confirmed by id, since a search may miss a new folder: the library's always, a collection's only where the library's
  listing lacks it (a no-op listing is 9 requests). Duplicates (two devices connecting at once) are all
  read; their files move into the oldest (a collection folder left in a duplicate library too, and one the user moved
  out of the library, which a device without its id finds by its mark, is moved back), and a duplicate a
  listing showed empty is trashed only once that listing saw a file made a day after it (Drive's times, never the
  device's clock) and nothing is live in it just before, so a device still writing into it is never lost. An accepted
  gap: in a library where nothing new is created after that, the emptied duplicate "Campfire Sync" folder stays.
- **A library the user trashed and restored** is the oldest folder, so it is written into and its songs keep their names
  (the current versions numbered beside them), but its folder documents give way: while there are several libraries, a
  document made since the newest library folder was made stands over an older one (`DriveListing`), so preferences
  made meanwhile are kept and the restored ones go to the trash (the owner's ruling, 2026-12-07).
- **A restored folder brings back every version** (Drive untrashes every file in it, those trashed before it too; measured
  2026-12-08): a live file whose `supersededBy` chain (`SupersededChains`, through trashed versions asked by id) reaches
  a live file goes back to the trash; only one reaching nothing live is the user's restore (the owner's ruling,
  2026-12-08). A deletion's trash marks the file `deleted` in the same call, so a live file so marked goes back to the
  trash too, and any version whose chain reaches it, live or back in the trash already; listed by the marks alone,
  whether its repair is made, failed, or not tried: else a deleted song would come back, and one deleted while another
  device edited it (the edit a new file replacing nothing) would take the name from the edit, being older (measured
  2026-12-10). A file the user restores by hand from Drive's trash is not told apart, and stays deleted.
- **Two live versions of a folder document with a merge** (`FolderDocumentMerges`, the engine's: `shared-links.json`
  alone) are merged, never one trashed (the owner's ruling, 2026-12-08): two library folders each written by devices
  that saw only their own both hold current shares. Only a full `list` merges (`DriveDocumentMerger`): the kept
  version gets a new version holding the others, marked `merged=<ids>` (carried on by its edits), which the listing
  orders before the versions it names; a version is trashed only once the kept one is read to hold all of it, so a mark
  only orders. Two versions written from one (both replacing it, or both new) are a race, not two lists: the later
  writer's look again (`DriveUploads.uploadDocument`) trashes its own and answers a conflict, and a listing trashes a
  loser replacing the kept one's base; a look meeting a version of another lineage answers written.
  Until then it is read merged, under the kept version's revision, wherever the last look kept versions apart or the
  version known was replaced since: one lineage read alone would answer what the other stopped.
  The merged list names copies in either library's `shared/`, so `hasSharedFile` takes a copy by its link's id in any
  live folder marked `shared`, and a stop deletes the copy by that id too, and in any such folder a mark search finds.
- **Versions are files**: Drive has no conditional write. An edit creates a new file (`replaces=<old id>`), then trashes
  the old one marked `supersededBy=<new id>`; a revision is `<fileId>:<headRevisionId>`. A head that moved in between
  (a writer outside Campfire) untrashes the old one, marked `keptBeside=<new id>` in the same call (a merge's
  replacement too), so both stand: while it names the file `supersededBy` does, the listing never trashes it again.
  Two Campfire devices editing at once both stand too, and `DriveListing` numbers the later as a conflict copy (songs, setlists), merges it (a folder document with a
  merge), or keeps the oldest (anything else).
  A deletion asks the file by id first: one trashed already (deleted, or replaced) is left in the trash, never taken out
  of it, since live again a deleted one would come back, and a replaced one until a listing trashes it again.
- **Names repeat in Drive**; `DriveListing` turns each folder into the unique names (folded by `LibraryFiles.identityKey`)
  the engine expects, and the repairs it asks for are best effort: a failed one is asked again by the next listing.
- **Listings make no promise** (S6): this process's own writes are laid over them for ten minutes (`DriveOverlay`),
  repairs included; a file a listing still shows after its trash is dropped by its trash flag (`children`); `stillHolds`
  asks each file by id, and a shared copy is never answered gone from a listing alone: every id the shared folder's
  listing now, the last listing, the registry's link, or anything this process saw names for the copy is asked by id.
  `incompleteSearch` fails the call.
  `stillHolds` answers a file only while its listed name is still the one asked about: a conflict copy numbered aside
  is no longer held under its old name.
- **A restore writes a new file** with the trashed one's bytes, never untrashes it: the old revision may still be in a
  device's index, which would never download it again.
- **No name is ever put in a query** (`q`): folders are asked by mark or parent, and files are found in listings.
- **Creates use generated ids** (`DriveIds`), so a create resent after a lost answer is a 409, read as created.
  An id of a file deleted for good is spent, refused with a 400 `invalid` (measured): a folder the user deleted for good
  is made again under a new id (`DriveFolders`), never the one this process reserved for it, and a file create refused
  so drops the ids kept and is sent once more under a fresh one (`DriveIds.creating`).
- **Shared copies are updated in place**, the one exception to versions being files: the link is the file's id. A copy
  gone answers a conflict, never a new file.
- **The change feed polls** (`DriveChangeFeed`, every 30 s for four minutes): Drive has no long poll. A superseded
  version's trash is no deletion, shared copies are never reported, and a trashed library folder is a document change,
  so a run follows, as is a live one of Campfire's no listing found (one taken back out of the trash after a listing made
  another, whose files' changes Drive reports only a few of, measured). A file deleted for good comes as its id alone (`DriveFolderView` remembers every id it saw): a
  deletion only while its last listed name still leads to it, else ignored, since Drive purges replaced versions from
  the trash and other devices' stopped copies routinely, and Campfire itself only ever trashes.
- **Disconnect never revokes**: Google ends every client's grant with one revocation, other devices' included. It
  forgets the credentials and clears Android's cached token, and sends nothing.
- **Sign-in** (D2 of the plan at `c95eeaf34`): iOS, the desktop, and the web take a consent page with
  PKCE, `access_type=offline` and `prompt=consent` (without both a second consent brings no refresh token), the secret
  in the exchange and every renewal on the desktop and the web, none on iOS. Android has no redirect: Identity Services
  grants a token (`completeNativeAuthorization`) for the account picked in its own choice, which Connect makes it offer
  where the device has several by forgetting the one it remembers (`PlayServicesAuthorization`); the account is stored
  without a refresh token and pinned by its email for every later token (`PlatformTokens`). Either way the answer must name `drive.file` and the account is read
  (`about.get`, retried like any call) before anything is stored, and a connection made or ended forgets this process's
  folders, names, ids, and overlay, which belong to the account before.
- **`googleDriveSyncProvider` is the one public way in**, for the app's wiring and other modules' tests alike; the class
  and its parts stay internal (the provider's surface once it is a library, `sync-library-extraction.md`).
- Tests run the real provider over `FakeDrive` (`:data:source:remote:testing`), which answers the REST calls in Drive's
  own shapes and can lag, hide, lose answers, and race a request (`beforeRequest`).
