<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# shared/ (song links)

## The registry, mirror, and journal

- **Registry**: `shared-links.json` at the cloud folder's root, the account's one list of shares, edited by every
  device. An entry names its service and link parts in `provider` and `parts`, both absent for Dropbox's (`fileId` and
  `rlkey`, as older versions read them).
  - Edited only as operations (`SharedLinksRegistry.edit`): read, change, write against the revision read, and on a
    conflict all again, up to 3 times. No lock (not even the run's), no base in the index.
  - Every share an edit takes out (a stop, a replaced dead share) is noted in `stopped` (the newest 1,000), an unknown
    member to older versions. A Google Drive with two library folders holds two current lists; its provider merges them
    by share id through `SharedLinksMerge` (`FolderDocumentMerges`, bound in `DataSyncModule`): every entry of either
    stays but those either's `stopped` names, so a merge never brings a stopped share back; for an id in both the kept
    list's entry stands (the provider's order, a library made later first), `copyMissing` sticking.
  - Unknown members are kept through edits; a higher `version` is neither shown nor edited. One that does not decode, is
    past the bounds checked before parsing, or is too large to download counts as empty, and only a sharing action
    writes over it.
- **Mirror**: `preferences/shared-links.json` (`SharedLinksMirror`), the registry as last read or written, with that
  revision, so screens need no request. Replaced by a successful edit unless cleared since it began, and by a read
  unless the mirror changed meanwhile (a generation, since revisions are opaque; of two reads under one generation the
  later answer is dropped, one read behind at worst). The repository's `shares` are the mirror with the journal applied
  as it will be, so a renamed or stopped item shows as it will be before the list is told.
- **Journal**: `preferences/shared-links-journal.json` (`SharedLinksJournal`), renames and deletions of shared items
  made here, applied by the next run before it looks items up. An unreadable one throws rather than being written over.
  - The domain's use cases note an entry for every rename and deletion while an account's credentials are stored
    (connected, or `ConnectionFailed` with credentials; a failed first connection stores none, and nothing would forget
    what it noted), since another device may have shared the item since the mirror was read. A deletion the mirror (as
    the journal would leave it) does not name is a `StopItem` by name, a deleted library adds a `StopAll`; both are
    resolved against the list when applied, which the applier then reads first (for any stop; where it is of a later
    version, a `Stop` still deletes its copy, asked without a link, and stays in the journal). Without credentials,
    only what the mirror names is noted.
  - A `Rename` names its share (`shareId`) where the mirror knew it, and moves only that one. Accepted edges: a
    `StopAll` applied late also stops a share another device made after the deletion; a `Rename` without a `shareId`
    matches by name, so one applied late also moves another device's new share of a new item under the old name. This
    device's own new shares are safe: `share()` applies a non-empty journal first, and fails while entries stay.
  - Older builds read a journal with `stopItem` or `stopAll` as empty: downgrades are not supported.
  - Noted first, then applied at once where connected (`SharedLinksJournalApplier`, the caller not waiting), the whole
    journal in order, best effort; what it cannot write the run applies. Applier and run step never apply at once (see
    the module's locks), so `remove`'s first-equal match is always the entry applied.
- Mirror and journal are forgotten with the index (disconnect, `forgetStoredConnection`, another account): a stop still
  in the journal then leaves its link working, which the Disconnect confirmation says (`hasPendingStops`).

## Sharing (`SharedLinksRepositoryImpl`)

- A copy is built by `SharedCopyBuilder`, as a run builds it, by the library's listing (`ListedNames`; a run's is its
  index, `IndexedNames`), so the first run uploads nothing; named by a fresh `ShareIds` id, uploaded, linked, then
  added. A share of the same item found while adding (another device's, by `LibraryFiles.isSameLibraryName`) is
  answered instead, so an item never has two links, but only while its copy is there (`holdsSharedCopy`: a list read
  from a version another device's stop has not reached may still name it); one without fails the share and is not
  replaced on that one answer, which may be wrong: the next run marks it `copyMissing`. Where an attempt before wrote this share's entry, it is noted in
  `stopped`: the version of the list that lost may come back (a Google Drive folder restored) and be merged. A share whose copy is gone (`copyMissing`) is never answered: the
  new entry replaces it in the same write.
- Whatever fails after the upload deletes the copy again, best effort, only where the list surely does not name it: the
  edit, its re-read where it threw or was contended, and that decision run as one `NonCancellable` block; a copy nothing
  could tell about is kept (a leftover at worst).
- **Stop sharing** deletes the copy before the entry, so no entry goes while its link works. Every deletion of a copy
  passes the link parts its entry names (`SyncFolder.deleteSharedFile`), by which Google Drive finds a copy no listing
  or folder search shows yet; only a leftover no entry names is asked without. **Stop sharing everything**
  (`stopSharingEverythingNow`) deletes every copy the listing or the list names (failed shares' leftovers included),
  then removes the entries of those it deleted, after a failure too. Where that edit fails once the copies are gone,
  both note a `Stop` per share in the journal instead of failing, so the dead links show as stopped and the next run (or
  share) removes their entries; only an unwritable journal answers the edit's failure. Both wait for a run's shared-copy
  step, which would otherwise upload a copy it read before the stop.
- **Another device's run is no lock away**: one that read the list before a stop may upload the copy after it was
  deleted, and Dropbox writes such an `update` as a new file (measured), an orphan no link serves (on Google Drive it is
  a `Conflict` and writes nothing, so the second deletion below finds nothing, harmlessly). So every stop (Stop
  sharing, Stop sharing everything, the journal's) deletes its copies again once the edit removing their entries is
  done, and a run's step deletes a copy it uploaded whose entry any read of its final edit finds gone or marked
  `copyMissing` (`deleteStoppedCopies`): uploads before the removal meet the first, later ones the second, and an
  entry never comes back. An upload whose run fails before that edit reads the list stays, as does one whose second deletion fails (both
  are best effort), a leftover no link serves, which Stop sharing everything removes. `SimulatedSharing` allows a
  stopped share's copy only there: uploaded after the stop began by a run still under way, or one that ended short of
  its final edit or met a fault since. A stop answered while the list still names the share (its edit failed, the stop
  waits in the journal) promises nothing until applied: other devices keep its copy current meanwhile, a dead link.

## Keeping copies current (`SharedCopySync`, the run's last step)

- Runs after the preferences, before the completed index is saved and the watch point set. Skipped when the listing has
  no shared copy and no registry and the journal is empty; the registry comes from the mirror when the listing names its
  revision and the journal is empty. The journal is applied first (a stop deletes the copy, then the entry; a
  hand-edited id no copy can have has none to delete), and every change of the step goes in as one `SharedCopyChanges`
  edit at the end, also after a failure; journal entries are forgotten only once written.
- A copy is skipped unread when its `built` has the inputs fingerprint (`sharedCopyFingerprint`, from the index's
  `localHash`es; a setlist is the one file read), a build no older than `CAMPFIRE_BUILD_NUMBER`, and the listed hash (or
  none while `tooLarge`). Otherwise `SharedCopyBuilder` packs it from the library's files (undated, the item and its
  songs as UTF-8 text without a byte order mark), uploaded only when its hash differs; a `Conflict` is dropped.
  A copy listed without a hash (Google Drive may list one so, and a copy updated in place keeps it) counts as holding
  `built.hash` while it is at `built.revision`, the revision the build uploaded or found (the owner's ruling,
  2026-12-08); at another revision it is built, and uploaded, once.
- **Pictures**: a copy carries the library's pictures its songs name under `images/`, sorted. The fingerprint ends in
  their names (none for a copy showing none, so older fingerprints stand), since a picture arriving under a name a song
  already gives changes no hash. So the step reads the shared songs (a setlist's too) for the names, but only while the
  index holds any picture. A copy holds at most `ImportLimits.MAX_SHARED_COPY_SIZE` (24 MiB, what
  versions before pictures download, and packed in memory here): pictures are read one at a time up to it, and one past
  it is `tooLarge` without packing, fingerprinted by what it was to hold so the next run reads nothing again.
- **Attachments** (files its songs attach and none shows) go under `images/` too, the fingerprint naming them as it
  names pictures, so attaching a file republishes the copy. They have a budget of their own beside the 24 MiB
  (`MAX_SHARED_ATTACHMENTS_SIZE`, 50 MiB, what an import reads), filled in the order the songs name them by
  `sharedCopyAttachments` (`:data:model`): one that does not fit is left out, never refusing the share, its lines
  taken out of the copy's songs, and the next tried. The entry records how many (`leftOutAttachments`, an unknown
  member to older versions), which the export screen and Settings → Library say; the fingerprint names the
  left-out ones as well, so an unchanged copy is not rebuilt for them.
- **Accepted**: a 5.4.0 device and a current one rebuild a copy whose songs name files in turn, since they fingerprint it
  differently (5.4.0's copy carries no files): one upload per run of each until both are current. Left as it is.
- Never stopped by inference: an item missing from the library makes the entry `orphaned`; back under its name, `ok`. A
  copy missing from a listing as new as the registry read, and then asked about alone (`SyncFolder.hasSharedFile`, since
  a listing may leave out what the folder holds), makes it `orphaned` and `copyMissing` for good (a deleted
  file's link never comes back, measured: a copy uploaded again at its path is served by no link; a member, not a
  state, so older versions do not show it as working), whatever the library holds; such an entry is never built again.
- A run's step (`SharedCopyStep`, the one `SyncRunStep` Campfire has). Run-ending failures end the run; anything else,
  `SyncScopeMissingException` included, puts `LibrarySyncSteps.SHARED_COPIES` in `SyncSummary.failedSteps`, which is
  never counted as a file that failed. Forgetting the step clears the mirror and the journal.
