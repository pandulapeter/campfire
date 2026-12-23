/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.shared

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLocalSource
import com.pandulapeter.campfire.data.source.remote.api.hashing.localContentHash
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncFolder
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncRunEndingException
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncScopeMissingException
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteSharedFile
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteWriteResult
import com.pandulapeter.campfire.data.sync.implementation.SyncIndexEntry
import com.pandulapeter.campfire.data.sync.implementation.SyncKey
import kotlinx.coroutines.CancellationException

/**
 * A run's shared-copy step: brings every shared copy in the cloud folder up to
 * date with the library a completed run left, applies this device's journal of renames and stops, and writes what
 * changed into the registry as one edit at the end, also when it ends early, keeping what was done up to then.
 *
 * It costs nothing for an account that never shared (no registry) while the journal is empty, and only the listing
 * when nothing changed: the registry comes from the mirror where the listing names the revision it was read at, and a
 * copy whose `built` matches its inputs fingerprint ([sharedCopyFingerprint]) is neither read, built, nor uploaded.
 * [buildNumber] stands for the code that packs: a copy an older build made is built again once, one a newer build made
 * is left alone.
 *
 * A share is never stopped by inference: an item missing from the library only makes the entry `orphaned`, which keeps
 * serving the last version, and an item that comes back makes it `ok` again. A copy missing from the folder makes it
 * `orphaned` and `copyMissing` for good, since a deleted file's link never comes back; sharing the item again replaces
 * it.
 */
internal class SharedCopySync(
    private val libraryFileLocalSource: LibraryFileLocalSource,
    private val contents: SharedCopyContents,
    private val builder: SharedCopyBuilder,
    private val registry: SharedLinksRegistry,
    private val mirror: SharedLinksMirror,
    private val journal: SharedLinksJournal,
    private val logger: Logger,
    private val buildNumber: Int,
) {

    /**
     * Settles the shared copies against [index], the index the run completed with, and [sharedFiles] and
     * [registryRevision], what the run's last listing named. Answers false where a copy could not be settled, or the
     * registry not read (a newer version's) or not written, which the next run tries again. Throws cancellation, every [SyncRunEndingException], a
     * [SyncScopeMissingException], and whatever stops the step as a whole, for the run to judge.
     */
    suspend fun synchronize(
        folder: SyncFolder,
        index: Map<SyncKey, SyncIndexEntry>,
        sharedFiles: List<RemoteSharedFile>,
        registryRevision: String?,
    ): Boolean = journal.whileApplying {
        // Held from loading the journal until what was applied is removed: the applier must not take the same entries.
        val pending = journal.load()
        // A registry is looked at even with no copy listed: copies deleted by hand leave entries whose links open nothing.
        if (sharedFiles.isEmpty() && pending.isEmpty() && registryRevision == null) return@whileApplying true
        val (revision, document) = read(folder, registryRevision, pending.isEmpty()) ?: return@whileApplying false
        val changes = SharedCopyChanges()
        val applied = mutableListOf<SharedLinksJournal.Entry>()
        var isSettled = true
        val uploaded = mutableSetOf<String>()
        val failure = try {
            pending.forEach { entry ->
                changes.takeFromJournal(entry, folder, document)
                applied += entry
            }
            val names = IndexedNames(index)
            val contested = mutableSetOf<String>()
            val pass = Pass(
                folder = folder,
                index = names,
                sharedFiles = sharedFiles.associateBy { it.shareId },
                // A registry read after the listing may name a share created since, whose copy the listing could not
                // have seen: missing from it, such a copy is not missing from the folder.
                isListingCurrent = revision == registryRevision,
                changes = changes,
                uploaded = uploaded,
                onContested = { contested += it },
            )
            val links = changes.applyTo(document).links
            links.forEach { entry ->
                if (!pass.settle(entry)) isSettled = false
            }
            if (!settleContested(links.filter { it.shareId in contested }, folder, names, changes)) isSettled = false
            logger.log("Sync: shared copies: ${links.size} links, ${applied.size} noted changes applied, ${uploaded.size} copies uploaded, ${contested.size} contested")
            null
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            exception
        }
        val isWritten = try {
            write(folder, document, changes, applied, uploaded)
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            if (failure == null) throw exception
            logger.log("Could not write the shared links after a failed step: ${exception::class.simpleName}")
            false
        }
        failure?.let { throw it }
        isSettled && isWritten
    }

    /**
     * Looks once more at the entries [contested] by another device's upload, most likely of the same bytes, since both
     * devices bring the same change to the same copy. It only looks: a copy that holds anything else is not uploaded
     * over, since [index] may be older than the library the other device built from, and answers false, as one the
     * folder does not list does. The files that differ start a run on the device lacking them, which builds it again.
     */
    private suspend fun settleContested(
        contested: List<SharedLinksEntry>,
        folder: SyncFolder,
        index: IndexedNames,
        changes: SharedCopyChanges,
    ): Boolean {
        if (contested.isEmpty()) return true
        val sharedFiles = folder.list().sharedFiles.associateBy { it.shareId }
        val pass = Pass(
            folder = folder,
            index = index,
            sharedFiles = sharedFiles,
            // Newer than the registry read, so a copy missing from it was never found missing from the folder.
            isListingCurrent = false,
            changes = changes,
            uploaded = null,
            onContested = {},
        )
        return contested.map { it.shareId in sharedFiles && pass.settle(it) }.all { it }
    }

    private suspend fun read(folder: SyncFolder, registryRevision: String?, isJournalEmpty: Boolean): Pair<String?, SharedLinksDocument>? {
        val mirrored = mirror.load()
        // A journal to apply is a reason to read: the edit that writes it reads the registry anyway, and a mirror that is
        // current cannot be told from one that only looks it.
        if (isJournalEmpty && mirrored.revision == registryRevision) return mirrored.revision to mirrored.document
        return when (val read = registry.read(folder)) {
            is SharedLinksRegistry.Read.Readable -> read.revision to read.document
            is SharedLinksRegistry.Read.FromNewerVersion -> {
                logger.log("The shared links are of version ${read.version}, which this version leaves alone.")
                null
            }
        }
    }

    /**
     * Writes [changes] where they change anything, then forgets the journal entries [applied]; false where it gave up.
     * The copies of shares it stops, and those of [uploaded] that another device stopped or found gone since the step read
     * the list, are deleted again ([deleteStoppedCopies]).
     */
    private suspend fun write(
        folder: SyncFolder,
        document: SharedLinksDocument,
        changes: SharedCopyChanges,
        applied: List<SharedLinksJournal.Entry>,
        uploaded: Set<String>,
    ): Boolean {
        // An upload is followed by a read of the list even where it changes no entry (a copy replaced by hand, built again).
        if (changes.applyTo(document) != document || uploaded.isNotEmpty()) {
            // Any read naming a share no more, or naming its copy gone, is final, whatever the edit then answers: an entry
            // once gone never comes back, and a link whose copy was deleted never serves one uploaded again (measured).
            val stoppedElsewhere = mutableMapOf<String, List<String>>()
            val edit = registry.edit(folder) { current ->
                uploaded.filter { shareId -> current.links.none { it.shareId == shareId && !it.copyMissing } }
                    .forEach { shareId -> stoppedElsewhere[shareId] = document.linkPartsOf(shareId) }
                SharedLinksRegistry.Change(document = changes.applyTo(current).takeIf { it != current }, result = Unit)
            }
            folder.deleteStoppedCopies(stoppedElsewhere, logger)
            when (edit) {
                is SharedLinksRegistry.Edit.Done -> folder.deleteStoppedCopies(changes.removed, logger)
                is SharedLinksRegistry.Edit.FromNewerVersion -> return false
                SharedLinksRegistry.Edit.Contended -> return false
            }
        }
        if (applied.isNotEmpty()) journal.remove(applied)
        return true
    }

    /**
     * One look at a step's entries: what it found in the folder and the library, and what it changes. A copy it writes
     * is added to [uploaded], null for a look that uploads nothing, and one another device wrote since [sharedFiles] were
     * listed is left to [onContested].
     */
    private inner class Pass(
        private val folder: SyncFolder,
        private val index: IndexedNames,
        private val sharedFiles: Map<String, RemoteSharedFile>,
        private val isListingCurrent: Boolean,
        private val changes: SharedCopyChanges,
        private val uploaded: MutableSet<String>?,
        private val onContested: (shareId: String) -> Unit,
    ) {

        /** False where the entry could not be settled this time, which the next run tries again. */
        suspend fun settle(entry: SharedLinksEntry) = try {
            settleOrThrow(entry)
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: SyncRunEndingException) {
            throw exception
        } catch (exception: SyncScopeMissingException) {
            throw exception
        } catch (exception: Exception) {
            logger.log("Could not update the shared copy ${entry.shareId}: ${exception::class.simpleName}")
            false
        }

        private suspend fun settleOrThrow(entry: SharedLinksEntry): Boolean {
            val kind = SharedLinkKind.fromId(entry.kind) ?: return true
            val remote = sharedFiles[entry.shareId]
            // A deleted copy's link never comes back, whatever the library holds. Since that is for good, a copy only
            // the listing misses is asked about first: a listing may leave out what the folder holds.
            if (remote == null && isListingCurrent && (entry.copyMissing || !folder.holdsSharedCopy(entry))) {
                markCopyMissing(entry)
                return true
            }
            // Nor does a copy put back by hand: the entry stays `orphaned`, as a version that knows no `copyMissing`
            // shows it, until sharing the item again replaces it.
            if (entry.copyMissing) return true
            val libraryKind = kind.libraryKind
            val indexed = index.find(libraryKind, entry.fileName)
            val localName = indexed?.key?.name ?: entry.fileName
            // A song shared alone is judged by its index entry and not read for that; a setlist is read for the songs it
            // names. Their songs are read only for the pictures they name, below.
            val item = if (kind == SharedLinkKind.SETLIST || indexed == null) libraryFileLocalSource.readLibraryFile(libraryKind, localName) else null
            if ((kind == SharedLinkKind.SETLIST || indexed == null) && item == null) {
                orphan(entry)
                return true
            }
            // A share newer than the listing, which could not have seen its copy.
            if (remote == null) return true
            val songNames = item?.takeIf { kind == SharedLinkKind.SETLIST }?.let {
                contents.setlistSongFileNames(it) ?: throw IllegalStateException("The setlist $localName cannot be read.")
            }
            // The pictures are the one input the index cannot tell from a song's hash, since one a song names may have
            // arrived since, so the songs are read for the names they give, but only where the library holds any picture.
            val images = if (!index.hasImages) {
                emptyList()
            } else if (kind == SharedLinkKind.SETLIST) {
                builder.filesNamedBy(
                    songs = songNames.orEmpty().mapNotNull { name ->
                        libraryFileLocalSource.readLibraryFile(LibraryCollections.SONGS, index.localNameOf(LibraryCollections.SONGS, name))
                    },
                    names = index,
                )
            } else {
                builder.filesNamedBy(songs = listOfNotNull(item ?: libraryFileLocalSource.readLibraryFile(libraryKind, localName)), names = index)
            }
            val expected = sharedCopyFingerprint(
                kind = kind,
                fileName = entry.fileName,
                hash = item?.let(::localContentHash) ?: indexed!!.value.localHash,
                songs = songNames?.map { name -> name to index.find(LibraryCollections.SONGS, name)?.value?.localHash },
                images = images,
                includesDrawings = entry.areDrawingsIncluded,
            )
            if (entry.isBuiltFrom(expected, remote)) {
                if (entry.state == SharedLinksEntry.STATE_ORPHANED) changes.update(entry.shareId) { it.copy(state = SharedLinksEntry.STATE_OK) }
                return true
            }
            val itemBytes = item ?: libraryFileLocalSource.readLibraryFile(libraryKind, localName) ?: run {
                orphan(entry)
                return true
            }
            return build(entry, kind, localName, itemBytes, songNames, remote)
        }

        /** False where the copy holds other bytes and this look uploads nothing. */
        private suspend fun build(
            entry: SharedLinksEntry,
            kind: SharedLinkKind,
            localName: String,
            itemBytes: ByteArray,
            songNames: List<String>?,
            remote: RemoteSharedFile,
        ): Boolean {
            val built = builder.build(kind = kind, fileName = entry.fileName, itemBytes = itemBytes, songNames = songNames, names = index, includesDrawings = entry.areDrawingsIncluded)
            val inputs = sharedCopyFingerprint(
                kind = kind,
                fileName = entry.fileName,
                hash = localContentHash(itemBytes),
                songs = built.songs,
                images = built.images,
                includesDrawings = entry.areDrawingsIncluded,
            )
            val copy = built.copy ?: run {
                // The file is left as it is, so the last version that fit keeps being served.
                changes.update(entry.shareId) {
                    it.copy(state = SharedLinksEntry.STATE_TOO_LARGE, built = SharedCopyBuild(inputs = inputs, build = buildNumber))
                }
                return true
            }
            val hash = folder.contentHashOf(copy)
            val title = contents.titleOf(kind, localName, itemBytes)
            val isCurrent = hash != null && remote.holds(hash, entry.built)
            val revision = if (isCurrent) {
                remote.revision
            } else {
                if (uploaded == null) return false
                when (val written = folder.uploadSharedFile(shareId = entry.shareId, bytes = copy, expectedRevision = remote.revision)) {
                    is RemoteWriteResult.Written -> written.revision.also { uploaded += entry.shareId }
                    // Nothing says yet that the copy holds what this library does, so nothing is recorded for it here.
                    RemoteWriteResult.Conflict -> {
                        onContested(entry.shareId)
                        return true
                    }
                }
            }
            changes.update(entry.shareId) { current ->
                current.copy(
                    state = SharedLinksEntry.STATE_OK,
                    built = SharedCopyBuild(inputs = inputs, build = buildNumber, hash = hash, revision = revision),
                    title = title?.takeIf { it.isNotBlank() } ?: current.title,
                    leftOutAttachments = built.leftOut.size,
                )
            }
            return true
        }

        /**
         * Whether the copy in the folder is the one [expected] builds: the same inputs, built by a build no older than
         * this one, and the very bytes then built, or, for a copy too large to share, none at all.
         */
        private fun SharedLinksEntry.isBuiltFrom(expected: String, remote: RemoteSharedFile): Boolean {
            val built = built ?: return false
            if (built.inputs != expected || built.build < buildNumber) return false
            return built.hash?.let { remote.holds(it, built) } ?: (state == SharedLinksEntry.STATE_TOO_LARGE)
        }

        /**
         * Whether the copy listed holds the bytes hashed [hash]: by the hash listed, or, where the service lists none, by
         * being still at the revision [built] wrote with those bytes, since a copy written in place keeps its id and with
         * it the missing hash, and would otherwise be built and uploaded again by every run. A revision that moved (a
         * writer outside Campfire, or a run's upload its registry edit did not record) is built once more.
         */
        private fun RemoteSharedFile.holds(hash: String, built: SharedCopyBuild?) = when (val listed = contentHash) {
            null -> built?.hash == hash && built.revision == revision
            else -> listed == hash
        }

        private fun orphan(entry: SharedLinksEntry) {
            if (entry.state != SharedLinksEntry.STATE_ORPHANED) changes.update(entry.shareId) { it.copy(state = SharedLinksEntry.STATE_ORPHANED) }
        }

        private fun markCopyMissing(entry: SharedLinksEntry) {
            if (entry.copyMissing && entry.state == SharedLinksEntry.STATE_ORPHANED) return
            changes.update(entry.shareId) { it.copy(state = SharedLinksEntry.STATE_ORPHANED, copyMissing = true) }
        }
    }
}
