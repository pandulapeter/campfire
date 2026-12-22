<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: following a shared link

**Status:** researched, no code written; step 1 is done, so start with step 2. The recipient of a shared setlist or song
may follow its link instead of importing it: the sender's later changes then arrive by themselves, the item is marked
and cannot be edited, and a copy of it can be saved to the library. The sender sees what they share and that it stays
current. `ui/` is the `com.pandulapeter.campfire.presentation.ui` package, in whichever `:presentation` module holds it.
Line numbers are left out on purpose: names were checked on 2026-12-22, at `bcbc281b58`.

## Decisions

- **Followed content is not library content.** Each followed link is kept as the zip it arrived as, one file in a
  directory of its own (`StorageDirectory.FOLLOWED`), named by a hash of the link's `importKey`. An update replaces that
  one file, so it is whole or not at all. Sync, the deletion guard, the library's export, the picture prune, and the
  import's duplicate check read `library/` and never see it.
  - Rejected: library files with a read only mark. It would need no second source, but two devices taking different
    versions would make ` (2)` conflict copies, songs the sender removes would count against the deletion guard, a song
    the recipient already owns could be overwritten, and older versions would edit the files.
- **One repository.** `FollowedRepository` reads the bundles; nothing followed enters `SongRepository` or
  `SetlistRepository`. The songs list is built from both, and what stands for the library stays the library's (step 4's
  table).
- **A followed item's name is `followed:<key>/<file name>`**, made and parsed in one place in `:data:model`
  (`FollowedName`). Storage refuses a `/` in a file name, so a leaked name cannot become a file, but a setlist's JSON
  and the per-song preference maps take any string: there, not offering the action is the only guard.
- **Read only means the content.** The key, tempo, capo, scrolling speed, beat levels, and folded sections stay the
  reader's to change, kept in the link's own record on the device: not in the per-song preference maps, which sync
  empties of names the library does not hold (`MergedFolderDocument`), and which a song opened from a setlist never
  reads. A key, tempo, or capo remembers the sender's value it was set over and gives way once the sender changes that
  value, so a new key for the band reaches everybody.
- **Follow is a button beside Import**, not a switch that changes what the review means. Import is as today; Follow
  takes the whole link, with no ticks and no name conflicts. It is still pressed on the review, so nothing unseen is
  taken.
- **No account, no server, no switch in Settings.** Following is chosen per link, and Unfollow ends its requests.
- **"Followed" and "No longer updated" are marks the app works out, shown as tags, never written as one.** A `{tag}` in
  the file would travel with every export and copy, and could be typed by hand or clash with a tag of that name. They
  are values of the tag filter's group, as "No tags" is (`Tag.NONE`), but first in it, with an icon of their own.
- **What the sender removes goes; what the sender can no longer send stays.** A song taken out of a followed setlist
  leaves the recipient's songs with it, silently: it was there only as part of that setlist, and keeping it would fill
  the list with leftovers nobody chose. A link that no longer works removes nothing: its setlist and songs keep their
  last version and change their mark to "No longer updated". Only Unfollow and Delete library, which both ask first,
  remove those.
- **A followed bundle makes no other request**: a picture named by its web address is not downloaded, and a cover only
  as covers are for any song on screen. The copy already carries the sender's own pictures.

## Update checks (measured 2026-12-22)

| Where | Request | Unchanged costs |
|---|---|---|
| Dropbox, native | the download with `If-None-Match` and the `ETag` last received (unquoted, sent back as it came) | a 304 with no body; `NSURLSession` hands the 304 on, whatever the cache policy |
| Dropbox, web | `Range: bytes=-16384`, compared with the end of the kept zip and, by `Content-Range`, with its size | 16 KB and a preflight; 206 in Chrome, Firefox, and WebKit |
| Google Drive | `files/<id>?fields=md5Checksum,size` with the links API key, CORS allowed | under 1 KB |

- **Why the end of the zip**: it is the archive's directory, which holds every file's checksum, and the copies are
  packed undated, so the same files give the same bytes. A directory over 16 KB (about 150 files) wants a longer range:
  ask for the kept zip's own directory size, which its last 22 bytes give.
- **Why not the web's own cache**: Dropbox's CORS rules refuse `If-None-Match` and hide `ETag`. The browser revalidates
  by itself, but WebKit caches 8 MB and not 10 MB (Chrome and Firefox took 50 MB), and a copy may hold 74 MB: Safari
  would download it whole at every check.
- Drive answers no `sha256Checksum` for some files, so the validator kept is the MD5 (or `headRevisionId` where a file
  has none). The website's own links are not followed.
- A dead link is a 404 on both (Dropbox also 403). Drive's 403 for its quota is `Unreachable`, as
  `ImportDownloadRemoteSourceImpl` already tells apart.
- **A real copy replaced in place** (Dropbox, the test account): the link and the file's id stay, the new `ETag` and bytes
  were served within a second, and the end of the zip told apart two versions of the same size. The `ETag` is the
  upload's time, so uploading the same bytes again changes it: compare the download with the kept zip before calling it
  an update. A deleted copy answered 404 within a second.
- **The same on Google Drive** (the test account): the link's file id stays, and the first request after each upload, with
  the API key alone, answered the new MD5 and the new bytes, for a version of the same size too. The same bytes uploaded
  again keep their MD5, so they read as unchanged. A deleted copy answered 404 within a second.
- **One rule**: a link is checked when the app comes to the front, when its item is opened, and every five minutes while
  that item is on screen (a rehearsal), never more than once a minute (Dropbox's own `max-age`). Nothing runs in the
  background. A few links are asked at once; a 429 or a 5xx waits for the next occasion.
- **Scaling**: no Campfire server, and the traffic of each Dropbox link is its sender's, spent only on real changes. The
  one shared limit is the quota of the Google project whose key every Drive link uses: check it in the Cloud console
  before release.

## The recipient's side

- **Setlists screen**: a followed setlist is listed among the others, with the mark's icon in its header. Its menu holds
  Save a copy, Share, and Unfollow. Share offers the sender's own link, PDF, and files, never a new link.
- **Songs screen**: every followed song is listed among the others, whether it came by itself or in a setlist, with the
  mark first among its tags. The filter offers "Followed" and "No longer updated" first, each only while a song has it;
  they combine with other tags as tags do. A song has one of the two, never both.
  - A song in two followed links in the same version is listed once, and stays until neither holds it; it is "Followed"
    while either link works. One the library itself holds in the same version is listed as the library's own, unmarked.
    Different versions are all listed.
  - Followed songs take part in the search and the random picks, not in selection mode, the song picker, or the tag
    sheet, which all write.
- **Song details** offers no edit action for that song; everything about playing it works (step 5).
- **Save a copy** goes through the ordinary import of the same zip, so names, conflicts, and pictures follow its rules.
- **Nothing changes under the reader**: a link is held while any song details in the back stack names its songs or
  setlist. A new version is downloaded meanwhile but put in place only once that screen has left (at the transition's
  end, where `pruneSongTexts` waits, since a popped screen is still drawn while it slides). An app ended meanwhile puts
  it in place at its next start, unless the restored back stack still holds the link. A setlist on the setlists screen
  changes in place.
- **The states said**, in one line under the title: when it was last updated; "No longer updated" (which goes on being
  checked once a day, since it may be a service's traffic limit, and is said only once a second check at least a day
  later fails too; a link that answers again is "Followed" again); "Update Campfire" for a copy only a newer version
  reads. The last good version is shown in each.
- **A link opened again**: one followed already opens its item and is checked. One whose content the library holds is
  opened without a review today (`plan.isInLibrary`, `ImportController`), so its snackbar offers Follow. The account's
  own shares offer none.
- The sender's archiving does not hide a followed setlist: `isArchived` is read as false.

## The sender's side

What works already: every library edit starts a sync run a second later (a setlist's tempo and capo steps half a second
after the last), whose last step rebuilds each shared copy whose songs, setlist, or pictures changed, and uploads it in
place under the same link. What does not, found in `data/sync/implementation`:

- **Two silent failures to fix** in `SharedCopySync`: an upload answered `Conflict` counts as settled and waits for
  whatever run comes next, and a list of shares written by a newer Campfire stops every update while the step reports
  success. Both should answer false, so that the run names `LibrarySyncSteps.SHARED_COPIES` as failed. Fixed with the
  status line (step 2), in a commit of their own: until something shows that failure, nobody would see the difference.
- A song whose own upload failed is not in the copy until it succeeds, and nothing is updated while sync is
  disconnected, failing, or waiting for an answer about deletions. This is right, but has to be said (the status line).

What to add:

- **A mark on what is shared**: a link icon on a shared setlist's header and a shared song's row. Nothing for a song
  merely named by a shared setlist.
- **A status line on the link screen**, from states that exist (step 2's table).
- **Disconnect says that shared links stop updating**, where today it says only that they keep working.
- **A shared song's own key**: the transposition, tempo, and capo set for a song in the library live in the preferences,
  so its link never carries them (a setlist's do travel). The link screen says so while there are any, with Move to song
  file beside it, rather than writing the file unasked.
- **Once Follow exists** (step 4, not before): the link screen says "Changes you make reach everyone who follows the
  link, while copies already imported stay as they are", and Stop sharing that people following it keep the last
  version.
- No count of followers: neither service tells, and nothing of ours may.

## Steps

Each lands on its own, with its tests, and leaves the app releasable: the sender's side is useful by itself. Steps 4 and
5 are released together, since a followed song that cannot be transposed or capoed is not finished.

### 1. Confirm with the test accounts

Done on 2026-12-22 for both services (above): the checks work as designed.

### 2. The sender's side

- **Data**: in `ShareLinkController`, two flows of `LibraryFiles.identityKey(fileName)` sets, songs and setlists,
  without `COPY_MISSING`, as `LibraryState.songFileNamesInSetlists` is made. `ScreenHolders` hands them to the songs and
  setlists screens, which do not get the shares today. Not `isShared`, which scans the list for each row. A row takes a
  Boolean, as `isInSetlist` is.
- **Setlist header**: a second icon slot in `SectionHeader`, archive first and then the mark, through `SetlistHeader`,
  `SetlistHeading`, `SetlistList`, and the copy in `PushedSetlistHeader`, without which the icon vanishes as a header is
  pushed.
- **Song row**: an icon alone at the end of the details line (`SongCardDetails`), muted, the first thing dropped where
  room is short; `isShared` on `SongListItem`, false by default so that setlist rows stay unmarked. `ic_link`.
- **Status**: a pure `linkStatusOf(share, SyncState.Connected)` beside `linkExportStateOf`, drawn in `SharedLinkContent`
  in place of its too large text. The first that holds:

  | Condition | Status |
  |---|---|
  | `ShareState.ORPHANED` | no longer in the library |
  | `ShareState.TOO_LARGE` | too large to update |
  | a run's progress, or no outcome yet | updating |
  | `Failure(NETWORK)` | waiting for a connection |
  | any other failure, `DeletionsNeedConfirmation`, `Interrupted` | sync needs attention |
  | a success naming `SHARED_COPIES` as failed, or the item or one of its songs | sync needs attention |
  | any other success | up to date |

  Not `isWaitingForUser`, which counts notices that stop no copy. An edit of the last second reads as up to date, which
  is accepted. "Needs attention" leads to the Library tab of Settings, where a failed `SHARED_COPIES` is not shown
  today: add its line in `SyncSettings`.
- **The key's note**: `ExportHolders` gets `PlayingOverrides`. A value of `SongSavePart` writing everything at once (two
  calls would make two Undos, the first refused), hidden where nothing can be written or in read only mode; the export's
  source is read again after it.
- **Strings** (every language): `settings_sync_disconnect_shared_links` becomes "Shared links keep working, but stop
  updating. Connect the same account again to update and manage them." New: the mark's description, the statuses, the
  key's note, and the failed step's line. `share_too_large_to_update` and `song_details_overrides_move` are reused.
- **Tests**: `SharedCopySyncTest` (the two failures), `ShareLinkControllerTest`, `LinkExportStateTest` (the whole
  table), `PlayingOverridesTest` (one Undo); UI: `LinkExportFlowTest`, `SharedLinksTest`, `SongCardFitTest`,
  `SetlistFlowTest`.

### 3. Data

- **The check**: `ImportDownload` stays as it is; a new `checkSharedLink(link, validator)` beside it answers unchanged,
  changed, gone, unreachable, or too large. `BoundedDownload`'s `refusal` calls a 304 `Missing`, so it is asked about
  first. The ceiling is `MAX_SHARED_COPY_SIZE + MAX_SHARED_ATTACHMENTS_SIZE`. The UI tests fake
  `ImportDownloadRepository`, so the repository offers it too. `ImportDownload.File` drops the headers, so Follow either
  learns the `ETag` by a nullable field there or downloads once more at the first check.
- **Storage**: a `StorageDirectory` value needs `pathSegments`, `isInDeviceBackup` (false), and two lists on iOS that
  the compiler does not ask for: `IosFileStorage`'s Application Support directories (else it lands in Documents, in the
  Files app) and `FoundationFileStorage`'s `FOLDER_MARKED`. Android's backup rules are allow-lists; the web's worker
  takes any directory. `FileStorageContractTest`, `DeviceBackupTest`, `IosFileStorageContractTest`.
- **Replacing**: receive into `imports/`, read it through once, then `FileStorage.moveInto`, under one lock with the
  reads, since an open `ZipSource` must not change. Not `ImportStaging.moveOut`, which deletes the new copy where the
  name is taken.
- **Reading in place** works everywhere: `openSource`, `FileZipSource`, `ZipReader.read` with `EntryPolicy.Skip` for the
  rest. The zip is flat (the setlist, its songs under the setlist's own spelling, `images/`), so names match exactly.
- **Models**: `StoredFileInfo.toSong` and the setlist mapper are internal to the local source, so a
  `FollowedLocalSource` there parses, under the real file name first and the followed name put in after (an untitled
  song is titled by its name), `instrumentReadings` included, `canUpdateFileName` false. `parseSetlist` turns a newer
  format into null: call `SetlistDocumentFormat.decode` and catch `NewerSetlistException` for "Update Campfire".
- **The list**: a field of `UserPreferences` on this device only, as `sharedLinkImports` is: payload, title, validator,
  last update, first failure, and the reader's own values. When a link was last checked stays in memory: each write
  rewrites the document. The system backup copies the list and not the zips, which are downloaded again. Bundles no link
  names are deleted at launch, only once the preferences were read.

### 4. Followed setlists and their songs

- **Follow**: set a `followableLink: SharedLink.CloudCopy?` on `ImportReport.Review` in `reviewOf` (`forgetSource` drops
  the link right before) and clear it where a batch joins (`withPlanGrown`). It copies the staged zip before the batch
  is `finished`, which deletes it. The review has one FAB (`ImportReportButton`), so Follow is a tonal one beside or
  over it; the one song preview's `importPreviewActionsOf` has one secondary slot, which a taken name already fills, so
  it needs a third (tight at 480 dp of height).
- **Save a copy**: the kept zip through `receiveArchive()`, then `ImportSource.SharedLink(link, file)`, which already
  skips the download.
- **`ScreenData`**, built in `GetScreenDataUseCaseImpl.toSongPart`:

  | Library and followed | Library only |
  |---|---|
  | `songs`, `songSections`, `tags`, `languages` | `unfilteredSongs`, `sortedSongs`, `libraryTags`, `libraryLanguages`, `setlists` |

  with `followedSongs` and `followedSetlists` new beside them. The merged list has to stay the same instance while
  nothing changes (`sortMemo`). What breaks otherwise:
  - `isListBehind` compares the lists' counts with the library's, for songs and setlists: mixed counts leave the
    placeholders up for good.
  - `LibraryState.indexedSongs`, `DialogHost.startClosingWithSong`, and `BrowserRoutes`' `resolve` and `validate` have
    to know followed items, or their songs do not open and their sheets close.
  - `isLibraryRead` has to wait for the bundles, or a restored followed song closes itself.
  - The tag sheets read `libraryState.tags`: switch them to `libraryTags`.
  - `CoverArtRepositoryImpl` prunes the covers no library song names: count the followed ones in.
- **Reading a song**: `GetSongContentUseCase`, `GetSungLyricsUseCase`, and `SongTextStore` go to the bundle by its name.
  `GetImageUseCase`, `GetImageSizeUseCase`, and `ExportAttachmentUseCaseImpl` fall back to the bundles, checking the
  bytes against the name (`isLibraryFileNamedFor`), or a crafted bundle could stand in for a picture a library song
  misses. `onLibraryImagesChanged()` after an update.
- **The same version**: no hash of a song is held, so compare only the songs alike in title and artist, by
  `ImportPlanner`'s `formattedComparable`, and remember the answer. Only the songs list leaves one out: a followed
  setlist still opens its own.
- **Marks**: two constants beside `Tag.NONE` that no typed tag can equal, in `SongCatalog` (`toTags`, `tagKeysOrNone`,
  `tagOrder`), `LabelOrder`, `TagFilterChip`, `TagFilters`, and `NoneFilters`. `toTags` answers nothing where no real
  tag exists, which would hide the group. Never in `song.tags`: a row gets its mark apart, and an untagged followed song
  is under "No tags" too. `ic_sync` for Followed, `ic_cloud_off` for No longer updated.
- **Read only by item**: `isReadOnly` is the app's (`isPerformanceModeEnabled`) and also takes the key chip's sheet, the
  tempo, and the transposing keys. Split it into the content being locked and the playing being locked, the item
  deciding the first. In song details: the app bar and its links, `SongDetailsActions`, the info sheet, the backing
  offer, missing pictures, the web's `EditShortcutEffect`, `OrphanedPicturesPlace`. In the lists: `SongListRow`,
  `SongActions` (whose `isEditAndExportOnly` still offers Edit), `SetlistHeader` and `PushedSetlistHeader`,
  `SetlistItems`, `SetlistSongRow`, `SetlistActions`. The Choose songs item is counted by `SetlistRows.headerIndexOf`
  and `SetlistRemoval.itemKeys`: dropping it changes both. Not the import preview's flag, most of whose gates (no
  restoring, no address, no metronome) are wrong here.
- **Occasions**: a `FollowedLinksEffects` beside `SyncLifecycleEffects`, with the launch, `ON_RESUME` on the desktop
  (whose `ON_START` is a restored window), and the five minutes while started. The minute's floor is the repository's.
- **Documents**: the root `CLAUDE.md` (Privacy's "keeping nothing beyond the import", and the product rules),
  `data/CLAUDE.md`'s layout, and the packages'.

### 5. The reader's own values

Everything goes through `PlayingOverrides`: branch its two writers (`writeTransposition`, `writeOverride`) on a followed
place, and feed its reads followed setlists whose entries already carry the reader's values. The repository settles what
gives way to the sender. `PendingOverrides` needs nothing. Then the scrolling speed (`SongAutoScrolling`), the beat
levels, and the folded sections (`PageFolds`). Move to song file stays off.

### 6. Followed songs

The Follow button for a link to one song, everything else being there from step 4.

### 7. The list on all of the user's devices

A document of its own in the cloud folder, holding only links; every device downloads the bundles itself. Until then
each device follows for itself.

## Tests

- The check against recorded answers of both services; a replaced, cut off, oversized, or newer zip leaves the last good
  one.
- The check rule on a test clock: never twice a minute, nothing in the background, a dead link once a day.
- `SyncSimulationTest`'s shared links gain a follower who, once everything has settled, holds what the sender has.
- A song taken out by the sender: gone from the songs list, kept while open and while another followed link holds it. A
  dead link: marked after the second day, unmarked once it answers.
- UI tests: follow, an update arriving with the setlist on screen, with a song on screen, and with a restored one, save
  a copy, unfollow, the filter, and that no edit action is offered. `ImportFlowTest`'s `WebsiteDownloads` already fakes
  a shared link's download by a zip; make its answer changeable. `ImportPreviewTest`, `SetlistOverrideTest`,
  `SetlistMissingSongFlowTest`, and `SongsWithoutTagsTest` are the closest to copy.

## Left out

Editing together (a second sync path), notifications, home screen widgets, adding a followed song to an own setlist
without saving a copy, following the website's own links, and turning past imports into followed ones by themselves.
