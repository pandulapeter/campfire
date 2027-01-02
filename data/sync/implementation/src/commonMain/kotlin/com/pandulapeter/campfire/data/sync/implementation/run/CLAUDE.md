<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# data/sync/run

- `SyncCollection.matches` filters the remote listing and the index as well as the local listing: a file listed on one
  side only reads as a deletion. Anything else in the cloud folder is left alone.
- Names match ignoring case and Unicode form: a remote name takes the local spelling, and an index entry neither listing
  has moves to the listed spelling that folds to it.
- **What cannot be read is left out of the plan on both sides and named among the failures, never read as a deletion**:
  a download above its collection's limit (`SyncCollection.maxSize`: 8 MiB for a song or setlist, 50 MiB for a library
  file, whose picture names are attachment names too), a local file above it (its index entry too), a remote name this
  device cannot hold (split off before name folding, named once), and a local file whose read fails (its index entry
  kept). If no file at all can be read, the run ends as a storage failure.
- **Conflicts**: the incoming version is written next to the local one *before* the local one is uploaded, as ` (2)` or
  the first number free on both sides and unknown to the index, and taken back if the service then says the remote file
  is still there, so the losing version is never held only in memory. A numbered copy an earlier attempt left here
  (unlisted, unindexed) already holding the incoming bytes is reused, never taken back, so retries after network
  failures leave one copy; a numbered file another device knows is never the copy, since that device may change or
  delete it. A new revision holding the bytes the index knows is no conflict: the local edit goes up over it, but not
  after a run cut off (`SyncRun.isAfterCutOff`), which may have brought down what looks like that edit. Two
  exceptions take the folder's version with no copy, written only over the bytes compared:
  - a document of a collection with a `ConflictPolicy` whose versions differ only in its volatile parts, or whose only
    local change is those parts filled in: Campfire's setlists, whose day a read gives an undated file
    (`LibrarySyncRules` over `SetlistComparison`, so the engine never sees the setlist format);
  - a demo file this device planted that still hashes to `UserPreferences.demoLibraryContentHashes` and has no index
    entry. With an index entry it was changed back on purpose and keeps its copy.
- **An untouched demo file joins a folder in use by leaving**: on a device no run of which has got to its end with this
  folder (`lastSyncedAt` still 0, so a first run cut short after its downloads is still joining), one at its planted
  hash that the folder lacks while it holds any document is deleted here instead of uploaded (`PlantedFiles.kt`),
  checked again under the lock against the planted bytes and not counted by the deletion guard. Into an empty folder it
  uploads, and so do all of them where one planted file was edited here (the demo setlist names the demo songs). One a
  local document that was not planted names goes up too (`DocumentReferences`: Campfire's setlists, their songs), read
  only then; an unreadable or oversized document of a referencing collection keeps them all. A setlist saved between the
  plan and the deletion is not seen (accepted: one pass of a first sync). Once the device has synced with the folder, a
  demo file it does not know is one the user added back (Settings' Add the demo library) and uploads. A joining run's
  decision to upload them (an empty folder, or one edited here) is kept in the index
  (`SyncIndexDocument.plantedFilesGoUp`) until a run completes, so that a run taken up after the first uploads reads
  neither the folder they made as one in use nor the edited file, already up, as no longer edited.
- **What the user puts where this device held no file is marked** (`CreatedFiles`, before the file is written, under
  `LibraryFileLock`; sync's own writes never are), since no index or listing tells a song put back after a deletion from
  one another device deleted. A mark counts in two places alone (`preparePass`), those
  made while the run goes included (`DocumentTransfers.entryOf`), and a marked file is any other elsewhere:
  - the folder does not list the file: it goes up instead of being deleted here;
  - the folder lists it after a run cut off (`SyncRun.isAfterCutOff`), whose index may be older than what it sent: it
    goes up over the revision the index has, the same bytes included, and both are kept where the folder has another,
    but for one this device sent unanswered (`sent`, below), which the file goes over.

  It is dropped with the index that says the file's upload was answered, or once a completed run has the file at the
  revision listed, which Drive is asked about first (`marksInStep`): recorded from a listing still showing a deleted
  or since edited file, it would be deleted or written over here by the next run. A mark without its file is dropped as a pass lists the library, and
  one on a name a download creates as it does (`SyncRun.onCreating`): an import marks its songs ahead, and may stop
  before them or find a run there first. Accepted: a deletion job still going in Dropbox after the same bytes went up
  again takes them once more; Drive's lag can bring back a song deleted up to 30 s before until the next run, whose
  copy an import then skips unmarked and loses, and gives a setlist put back meanwhile the deleted one's day; and
  nothing is marked before the first run, so a device joining within that lag of another's deletion loses its copy to it.
- **What a run sends is in the index before it goes** (`SyncIndexEntry.sent`, each pass's uploads and conflicts), until
  an outcome is recorded or the service refuses it; a run that ends short of a kill keeps only what went out, and a full
  account ends one only after the uploads under way have their answers (`SyncRun.accountFull`). A file that differs from
  any of those hashes counts as changed, since a text changed back in place leaves no mark. The folder's bytes found
  there are gone over by a text that went on from them, and kept as a copy beside one that is back at what the index
  knows, since another device's user may have typed the same. All the hashes, not the latest: a run that was to send the
  text changed back, cut off too, would leave that one alone, and it would read as unchanged. Accepted: a save made
  while the run goes, on a file it is bringing another device's change or deletion to, is not named if the app is killed
  there. So is a text a run wrote and was killed before recording, taken for one that went on from what was sent:
  another device that then undoes its edit back to exactly those bytes has the undo written over. And on a full account,
  an edit cut off on its way up and then undone is sent, and refused, by every run until there is room.
- **A download is decided twice**: before the request and just before the write, so a save made meanwhile becomes a
  conflict. The second time, and `takeRemote`'s check, look under any spelling of the name (`spellingHeldOf`) and write
  under the one found: a file made meanwhile as `hallelujah.cho` is that conflict, not a twin of `Hallelujah.cho` on a
  file system that tells them apart. The index records the revision the download fetched. Every local change happens
  under `LibraryFileLock`, which the repositories hold from their check to their write, so a save is never overwritten
  or deleted silently.
- **Deletion guard** (`DeletionGuard`): a plan stops with `Result.DeletionsNeedConfirmation` if its deletions on one
  side exceed half the index (at least `MIN_DELETIONS_TO_ASK`) or are all of it, or exceed half of one document
  collection's part of it (at least `MIN_DELETIONS_TO_ASK`), since a large collection beside the one emptied would
  hide it, or if it would delete remotely while the local listing holds no document, or what a collection's missing
  folder held (it lists as empty everywhere; the app never removes one, so a folder emptied file by file does not ask).
  - The missing folders asked about stay in the index (`SyncIndexDocument.missingFolders`) until a run completes: a save
    made while the question is open makes the folder again.
  - `KEEP_AND_UPLOAD` drops the index entries of files here and not there (so they read as new) and their entries from
    the folder document's base (`merge/`), so their overrides travel back; `KEEP_AND_DOWNLOAD` is the mirror image.
  - It judges the run, not the pass (`RunDeletions`): a second pass happens exactly when another device writes during
    the run, perhaps deleting too, so each pass counts what the earlier ones planned to delete out of every document any
    pass's index knew. Such a question may come after the first pass deleted its part.
  - An answer waives its own direction only, for one run: the policy is a parameter, never state. Settings' library
    deletion is the one run started with an answer already given.
  - An answer to delete covers what its question showed, plus the larger of 10 and a tenth (`isCoveredBy`): the run
    carrying it out plans again, and asks again with the new count where more has gone since (a deletion still going
    elsewhere, or a folder emptied further while the question was open, unwatched). `SyncRunner` remembers the question
    the last run ended with, in memory; a keep answer, or Settings' library deletion (no question), is not counted.
  - Deletions are counted out of the index as it was before a `KEEP_*` answer shrank it (`PreparedPass.knownKeys`), so an
    answer raises no question of its own.
  - An answer about this device is carried out, but for the cloud's deletions, before a question about the cloud is
    returned, or the two would alternate for ever. Every index saved meanwhile names a missing folder; any other question
    is remembered by nothing but what raised it, so downloads, conflicts, and documents new to the index wait too, or a
    later run would delete the rest unasked (`besideQuestionAboutFolder`). Never the mirror image, for the same reason.
  - Remote deletions go to `SyncProvider.delete` in one call, so the folder is half deleted (what another device's guard
    sees) as briefly as possible.
  - **The deleting device asks; a device syncing meanwhile may follow the first pieces unasked** (owner's ruling):
    such a device sees pieces of a batch, each judged alone. Not worth a guard over several runs: a person already
    confirmed the deletion, and nothing saved is lost (an edit still beats a deletion).
- **What the service does, as the tests' `FakeDropbox` and `FakeSyncProvider` answer it** (Dropbox's behaviour): an upload
  expecting the revision of a file deleted since writes it again (its folder too), and only one written or re-added
  since is a `Conflict`, so an edit uploaded over another device's deletion simply wins; a deletion
  may take an edit that landed just before it, which the provider then puts back. **Known limit**: where the run is cut
  off, or refused, between the deletion and that look, the edit stays lost, since no later run could tell it from an edit
  another device deleted or renamed on purpose. A listing taken right after
  another client's upload, rename, or deletion shows it; a batch deletion is not atomic (~4 files/s), and a listing
  taken meanwhile is a consistent snapshot of any fraction of it.
- **A listing that is wrong** (partial, or older than the folder), which Dropbox's has not been seen to be: before the
  deletion guard counts, every deletion here is asked of the folder by the revision the index knows
  (`SyncFolder.stillHolds`, `AbsenceCheck.kt`), and what it still holds leaves the plan, its index entry kept, so a
  wrong listing asks nothing and deletes nothing; a refusal to answer keeps them all. They are asked again by the run an
  answer to the guard's question starts, never answered from the run that asked: the answer may come hours later, and a file
  re-created meanwhile that a lagging listing leaves out would be deleted here. Dropbox answers none without a
  request, so there a file a listing left out would be deleted here, within the guard: a song comes back from the folder
  at the next run, but a picture only this device held is lost. So a provider whose listings may leave files out must
  confirm absences, and `SyncSimulation` leaves files out only of such a provider's listings. **Known limit, for a
  provider whose listings are whole**: where the app is killed in that run and the index the throttled writer last saved
  predates the deletion, the next run reads it as this device's own and deletes the folder's copy, the version with
  it. `SyncSimulation` kills a run whose listing it falsified only with a provider
  that confirms absences.
  - A listing older than what this device last read or wrote is outside the contract (`SyncFolder.list`): one still
    naming a file deleted since makes a local file of the same bytes look in step, so it is never uploaded, and the
    next run deletes it here. The simulation's stale listings go back no
    further than the device's last run.
  - Drive's listings break that for other devices' deletions (one in sixteen still shows a file trashed up to 30 s
    before), and a rename back onto a name another device just renamed away from then lists at both names with the same
    bytes. So a file the index has never seen, the same on both sides, whose bytes the plan deletes remotely under
    another name (`SyncOperation.Resolve.isTwinOfDeletion`) is asked of `stillHolds` before it is recorded in step, and
    uploaded over the revision listed if the folder no longer holds it at that revision (`DocumentTransfers.inStep`): in
    step with a version already deleted or edited, it would give way to that with no copy. So is any file found the
    same on both sides but not as indexed, where the device has synced with the folder before or its user put the file
    here (a restore, a text changed back): one request for each, and none from a
    provider that does not confirm absences (`SyncFolder.confirmsAbsences`), whose listings are whole.
- **Failures**: only `SyncRunEndingException`s end a run. `CancellationException` is caught *first* and rethrown. A
  failed or still contested file is named beside `lastSyncedAt`, which any run that got to the end moves. A write refused
  for space (`isOutOfSpace` alone) fails its file, and the rest of that run fetches no download listed as large or
  larger, while smaller ones, uploads, and deletions go on (`SyncSummary.isLocalStorageFull`). The storage is never asked
  how much room it has (a platform answering too low would silently stop downloads), and nothing is remembered for the
  next run, or space freed meanwhile would go unnoticed. A run ending
  in a non-`Exception` throwable rescans the whole library if any operation had finished, since it may have come
  mid-write.
- **Pictures** (a `CONTENT_FILE` collection, named by content, attachments included: every "a song names" below is
  what a referencing collection's `SyncReferences` answers, Campfire's songs through `libraryFilesNamedBy` in
  `LibrarySyncRules`; `run/` reads no document format): never a conflict and never renamed.
  - Not read by the listing: the size stands for the hash, so a same-size damage goes unnoticed. Every transfer checks
    the bytes against the name: a damaged copy is never uploaded or written, and is replaced from the other side where
    that side's copy is intact. A damaged folder copy is not fetched again while listed unchanged. One no device holds
    intact stays (another device's song may name it).
  - **A reference beats a deletion** (`SyncPlanner.withImagesKept`): a picture a song here names is uploaded or
    downloaded again instead of deleted. A pass that brings a song down, deletes one on either side, or follows an
    unreadable song deletes no picture on either side; the next run does (an older version's edit may beat a song's
    deletion in the folder, and it never puts a picture back), which the run that held them back asks for
    (`SyncPlan.holdsDeletionsBack`, see `scheduling/`). The deletion guard counts documents only.
  - **A file nothing holds comes back from the folder's history** (`LostFileRestorer`, `SyncFolder.restoreDeleted`):
    such an edit may name a picture already gone everywhere. Bounded per run and per process; Dropbox keeps ~30 days.
  - A pass's local picture deletions run as one batch inside `ImageRepository.withImagesKept` and `LibraryFileLock`,
    after reading what every song names *now*, plus what the editor's unsaved text names (`LibraryImageWriter.heldNames`):
    either sends the picture back up instead.
  - Every file is held whole while it moves; one over 8 MiB on either side (`SyncPass.largeFiles`) moves alone, beside
    the other transfers, since six attachments at once are more than a phone's heap.
- **Transfers go six at a time, downloads twelve**: twelve halves a large download with no rate limiting from Dropbox,
  while uploads at six already draw it.
