/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalTime::class)

package com.pandulapeter.campfire.data.sync.implementation.shared

import com.pandulapeter.campfire.data.model.recovering
import com.pandulapeter.campfire.data.model.share.CreateShareResult
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.share.SharingFailure
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.data.repository.api.SharedLinksRepository
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLocalSource
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncAuthorizationException
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncFolder
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncNetworkException
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncProviders
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncRemoteStorageFullException
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncScopeMissingException
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteWriteResult
import com.pandulapeter.campfire.data.source.remote.api.sync.model.SharedLinkResult
import com.pandulapeter.campfire.data.sync.implementation.SyncEnvironment
import com.pandulapeter.campfire.data.sync.implementation.SyncStateHolder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.koin.core.annotation.Single
import kotlin.time.ExperimentalTime

/**
 * Sharing actions against the connected account's folder, through [SharedLinksRegistry]. Never under the run lock: the
 * copy is named by a fresh id and the list is edited against its revision, so an action and a run, which edits the
 * same list, never clobber each other.
 */
@Single
internal class SharedLinksRepositoryImpl(
    private val syncProviders: SyncProviders,
    private val stateHolder: SyncStateHolder,
    private val mirror: SharedLinksMirror,
    private val registry: SharedLinksRegistry,
    private val journal: SharedLinksJournal,
    private val journalApplier: SharedLinksJournalApplier,
    private val environment: SyncEnvironment,
    private val builder: SharedCopyBuilder,
    private val contents: SharedCopyContents,
    private val libraryFileLocalSource: LibraryFileLocalSource,
) : SharedLinksRepository {

    override val shares = combine(mirror.mirrored, journal.entries) { mirrored, pending -> pendingApplied(mirrored.document, pending).toShares() }
        .distinctUntilChanged()

    /** Renames do not count: one forgotten unapplied only leaves its share orphaned, and its link working as it should. */
    override val hasPendingStops = journal.entries
        .map { entries -> entries.any { it !is SharedLinksJournal.Entry.Rename } }
        .distinctUntilChanged()

    override suspend fun refresh(): SharingFailure? {
        val folder = connectedFolder() ?: return SharingFailure.NOT_CONNECTED
        return failureOf("read the shared links") {
            when (registry.read(folder)) {
                is SharedLinksRegistry.Read.Readable -> null
                is SharedLinksRegistry.Read.FromNewerVersion -> SharingFailure.NEWER_VERSION
            }
        }
    }

    override suspend fun share(
        kind: SharedLinkKind,
        fileName: String,
        title: String,
        includesDrawings: Boolean,
    ): CreateShareResult {
        val folder = connectedFolder() ?: return CreateShareResult.Failed(SharingFailure.NOT_CONNECTED)
        // A stop by name or of everything, and a rename that names no share, are resolved against the list when applied,
        // so one still waiting would catch this share too: the journal goes first, and a share waits for what stays.
        applyPendingJournal(folder)?.let { return CreateShareResult.Failed(it) }
        val shareId = ShareIds.generate()
        var isUploaded = false
        var isKept = false
        var linkParts = emptyList<String>()
        return try {
            val built = copyOf(kind, fileName, includesDrawings) ?: return CreateShareResult.Missing
            // Anyone opening the link takes the copy in as an import, which an older version refuses past the limit.
            val copy = built.copy ?: return CreateShareResult.TooLarge
            when (folder.uploadSharedFile(shareId = shareId, bytes = copy, expectedRevision = null)) {
                is RemoteWriteResult.Written -> isUploaded = true
                // A fresh id that is taken is a copy nobody's list names, which is not this share's to overwrite.
                RemoteWriteResult.Conflict -> return CreateShareResult.Failed(SharingFailure.UNKNOWN)
            }
            val link = when (val result = folder.createSharedLink(shareId)) {
                is SharedLinkResult.Created -> result.also { linkParts = it.parts }
                SharedLinkResult.NotPublic -> return CreateShareResult.Failed(SharingFailure.NOT_PUBLIC)
                SharedLinkResult.Refused -> return CreateShareResult.Failed(SharingFailure.REFUSED)
            }
            val entry = SharedLinksEntry(
                shareId = shareId,
                kind = kind.id,
                fileName = fileName,
                title = title,
                sharedAt = environment.clock.now().toLocalDateTime(TimeZone.currentSystemDefault()).date.toString(),
                leftOutAttachments = built.leftOut.size,
                includesDrawings = false.takeUnless { includesDrawings },
            ).withLinkParts(link)
            if (entry.toShare() == null) {
                environment.logger.log("The service answered a link whose parts make no Campfire link.")
                return CreateShareResult.Failed(SharingFailure.REFUSED)
            }
            // The caller found no share of the item, but another device may have added one since. Every attempt of the
            // edit reads the list again, so that share is found at the latest on the attempt after the conflict its
            // write caused, and answered instead: one item never has two links. A share whose copy is gone is no share
            // to answer, since its link opens nothing: this one takes its place in the same write. The item is looked up
            // in the list as the journal will leave it, which an entry noted since its application may still change.
            // An attempt that wrote this share's entry and met another device's share of the item may still stand as a
            // version of the list that lost the race: Google Drive keeps it in its trash, and a restored folder brings it
            // back, to be merged. So the share is noted in `stopped`, and no merge ever brings it back.
            val pending = journal.load()
            var isWriteTried = false
            val change = { document: SharedLinksDocument ->
                val existing = pendingApplied(document, pending).entryFor(kind, fileName)
                if (existing == null || existing.copyMissing) {
                    isWriteTried = true
                    SharedLinksRegistry.Change(document.copy(links = document.links.filterNot { it.shareId == existing?.shareId } + entry), entry)
                } else if (isWriteTried && shareId !in document.stopped) {
                    SharedLinksRegistry.Change(document.copy(stopped = (document.stopped + shareId).takeLast(SharedLinksDocument.MAX_STOPPED)), existing)
                } else {
                    SharedLinksRegistry.Change(null, existing)
                }
            }
            // Not cancellable, and isKept decided inside: once the list may have been written, this share has to learn
            // whether it was, or the finally below would delete a copy the list names. A withContext whose caller was
            // cancelled meanwhile may throw on its way out instead of returning, so nothing may be decided after it.
            withContext(NonCancellable) {
                val edit = try {
                    registry.edit(folder, change)
                } catch (exception: CancellationException) {
                    throw exception
                } catch (exception: Exception) {
                    // The write may have landed before its answer was lost.
                    return@withContext settleUnclearEdit(folder, shareId, exception.toSharingFailure("share $fileName")) { isKept = true }
                }
                when (edit) {
                    is SharedLinksRegistry.Edit.Done -> {
                        isKept = edit.result.shareId == shareId
                        // A share found in the list is answered only while its copy is there: a list read from a version
                        // another device's stop has not reached yet may still name it, and its link opens nothing. It is
                        // not replaced on this one answer, which may be wrong, leaving a working link no screen lists;
                        // the next run marks a share whose copy is gone, and a share then replaces it.
                        if (!isKept && !folder.holdsSharedCopy(edit.result)) {
                            environment.logger.log("Sharing: the item's share in the list has no copy, so it is not answered")
                            return@withContext CreateShareResult.Failed(SharingFailure.UNKNOWN)
                        }
                        edit.result.toShare()?.let(CreateShareResult::Shared) ?: CreateShareResult.Failed(SharingFailure.UNKNOWN)
                    }

                    // The edit writes nothing then.
                    is SharedLinksRegistry.Edit.FromNewerVersion -> CreateShareResult.Failed(SharingFailure.NEWER_VERSION)
                    // An earlier attempt's write, its answer lost, may be the very one the later attempts met.
                    SharedLinksRegistry.Edit.Contended -> settleUnclearEdit(folder, shareId, SharingFailure.UNKNOWN) { isKept = true }
                }
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            CreateShareResult.Failed(exception.toSharingFailure("share $fileName"))
        } finally {
            // A copy no list names is served by a link nobody was given, and only Stop sharing everything would find it.
            // Deleted only where the list surely does not name it: one kept because nothing could tell is such a
            // leftover at worst, which Stop sharing everything removes.
            if (isUploaded && !isKept) {
                withContext(NonCancellable) {
                    failureOf("delete the unused shared copy $shareId") {
                        folder.deleteSharedFile(shareId, linkParts)
                        null
                    }
                }
            }
        }
    }

    /**
     * The copy of the item [fileName] of [kind], built as every run builds it again, by the library's listing, since a share
     * may come before any run: the next run then finds the same bytes in the folder and uploads nothing. Null where the item
     * is missing, or is no setlist that can be read.
     */
    private suspend fun copyOf(kind: SharedLinkKind, fileName: String, includesDrawings: Boolean): SharedCopyBuilt? {
        val names = ListedNames(libraryFileLocalSource.loadLibraryFiles())
        val itemBytes = libraryFileLocalSource.readLibraryFile(kind.libraryKind, names.localNameOf(kind.libraryKind, fileName)) ?: return null
        val songNames = if (kind == SharedLinkKind.SETLIST) contents.setlistSongFileNames(itemBytes) ?: return null else null
        return builder.build(
            kind = kind,
            fileName = fileName,
            itemBytes = itemBytes,
            songNames = songNames,
            names = names,
            includesDrawings = includesDrawings,
        )
    }

    /**
     * What a share answers after an edit that may have written [shareId]'s entry without saying so: the entry's share
     * where the list names it, and [failure] otherwise. [keep] is called where the copy has to stay: where the list
     * names it, and where the list cannot be read either, since only a copy no list names may be deleted.
     */
    private suspend fun settleUnclearEdit(folder: SyncFolder, shareId: String, failure: SharingFailure, keep: () -> Unit): CreateShareResult {
        val entry = try {
            registeredEntry(folder, shareId)
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            environment.logger.log("Could not tell whether the shared links name $shareId: ${exception::class.simpleName}")
            keep()
            return CreateShareResult.Failed(failure)
        } ?: return CreateShareResult.Failed(failure)
        keep()
        return entry.toShare()?.let(CreateShareResult::Shared) ?: CreateShareResult.Failed(failure)
    }

    /**
     * The entry of [shareId] after an edit that may have written it; null where the list surely does not name it. Throws
     * where it cannot tell, a list of a later version included.
     */
    private suspend fun registeredEntry(folder: SyncFolder, shareId: String) = when (val read = registry.read(folder)) {
        is SharedLinksRegistry.Read.Readable -> read.document.links.firstOrNull { it.shareId == shareId }
        is SharedLinksRegistry.Read.FromNewerVersion -> throw IllegalStateException("The shared links are of version ${read.version}.")
    }

    override suspend fun setDrawingsIncluded(shareId: String, isIncluded: Boolean): SharingFailure? {
        val folder = connectedFolder() ?: return SharingFailure.NOT_CONNECTED
        // A rename still waiting would have the copy built from a file that is gone.
        applyPendingJournal(folder)?.let { return it }
        // Under the step's lock: a run that read the list before would otherwise put the drawings back over the new copy.
        return journal.whileApplying {
            val linkParts = mirror.load().document.linkPartsOf(shareId)
            failureOf("change the drawings of $shareId") {
                if (!isIncluded) uploadWithoutDrawings(folder, shareId)?.let { return@failureOf it }
                val edit = registry.edit(folder) { document ->
                    val entry = document.links.firstOrNull { it.shareId == shareId }
                    val changed = entry?.copy(includesDrawings = false.takeUnless { isIncluded })
                    SharedLinksRegistry.Change(
                        document = document.copy(links = document.links.map { if (it.shareId == shareId) changed ?: it else it }).takeIf { changed != entry },
                        result = entry != null,
                    )
                }
                when (edit) {
                    is SharedLinksRegistry.Edit.Done -> if (edit.result) {
                        null
                    } else {
                        // Stopped on another device meanwhile, whose deletion the upload may have come after.
                        if (!isIncluded) folder.deleteStoppedCopies(mapOf(shareId to linkParts), environment.logger)
                        SharingFailure.UNKNOWN
                    }
                    is SharedLinksRegistry.Edit.FromNewerVersion -> SharingFailure.NEWER_VERSION
                    SharedLinksRegistry.Edit.Contended -> SharingFailure.UNKNOWN
                }
            }
        }
    }

    /**
     * Replaces the copy of [shareId] with one without its drawings, against the revision listed, so that one another device
     * writes meanwhile is never overwritten. Null when the folder holds it.
     */
    private suspend fun uploadWithoutDrawings(folder: SyncFolder, shareId: String): SharingFailure? {
        val entry = when (val read = registry.read(folder)) {
            is SharedLinksRegistry.Read.Readable -> read.document.links.firstOrNull { it.shareId == shareId }
            is SharedLinksRegistry.Read.FromNewerVersion -> return SharingFailure.NEWER_VERSION
        }
        val kind = entry?.let { SharedLinkKind.fromId(it.kind) } ?: return SharingFailure.UNKNOWN
        // Never uploaded as a new file: the link of a copy that is gone does not come back with it.
        val revision = folder.list().sharedFiles.firstOrNull { it.shareId == shareId }?.revision ?: return SharingFailure.UNKNOWN
        val built = copyOf(kind, entry.fileName, includesDrawings = false) ?: return SharingFailure.UNKNOWN
        val copy = built.copy ?: return SharingFailure.TOO_LARGE
        return when (folder.uploadSharedFile(shareId = shareId, bytes = copy, expectedRevision = revision)) {
            is RemoteWriteResult.Written -> null
            RemoteWriteResult.Conflict -> SharingFailure.UNKNOWN
        }
    }

    override suspend fun stopSharing(shareId: String): SharingFailure? = journal.whileApplying {
        // Under the step's lock: a run's shared-copy step that read this share before the stop would otherwise upload its
        // copy again afterwards, against the revision of a file that is gone.
        val folder = connectedFolder() ?: return@whileApplying SharingFailure.NOT_CONNECTED
        // The copy goes first: an entry removed with its copy left behind would leave a working link that no screen shows
        // any more.
        // By the link the screen showed too, which a service may find the copy by where no listing shows it yet.
        val linkParts = mirror.load().document.linkPartsOf(shareId)
        failureOf("stop sharing $shareId") {
            folder.deleteSharedCopy(shareId, linkParts)
            null
        }?.let { return@whileApplying it }
        environment.logger.log("Sharing: the stopped link's copy is deleted, removing it from the list")
        removeStopped(folder, mapOf(shareId to linkParts)).also { failure -> if (failure == null) environment.logger.log("Sharing: the stopped link is off the list") }
    }

    override suspend fun followRename(kind: SharedLinkKind, fileName: String, newFileName: String) = note("note the rename of $fileName") {
        // Naming the share where it is known keeps a new share of another item under the old name where it is.
        val shared = sharedNow().entryFor(kind, fileName)
        if (shared != null || isAccountStored()) {
            listOf(SharedLinksJournal.Entry.Rename(from = fileName, to = newFileName, shareId = shared?.shareId))
        } else {
            emptyList()
        }
    }

    override suspend fun stopSharingDeleted(kind: SharedLinkKind, fileName: String) = note("note the deletion of $fileName") {
        sharedNow().entryFor(kind, fileName)?.let { listOf(SharedLinksJournal.Entry.Stop(it.shareId)) }
            ?: if (isAccountStored()) listOf(SharedLinksJournal.Entry.StopItem(kind = kind.id, fileName = fileName)) else emptyList()
    }

    override suspend fun stopSharingEverything() = note("note the deletion of the library") {
        sharedNow().links.map { SharedLinksJournal.Entry.Stop(it.shareId) } +
            if (isAccountStored()) listOf(SharedLinksJournal.Entry.StopAll) else emptyList()
    }

    /**
     * Whether renames and deletions are noted whatever the mirror names: another device may have shared an item since
     * this one last read the list, so they are resolved against the list when applied. Only while this device holds an
     * account's credentials, which the journal is forgotten with: connected, or failing with credentials still stored.
     * A first connection that failed stores none, and what it noted would wait for the next account and stop its shares.
     * A failure to ask counts as none.
     */
    private suspend fun isAccountStored() = when (val state = stateHolder.value) {
        is SyncState.Connected -> true
        is SyncState.ConnectionFailed -> environment.logger.recovering(
            describe = { "Could not tell whether credentials are stored: ${it::class.simpleName}" },
            fallback = { false },
        ) { syncProviders.byId(state.providerId)?.isConnected() == true }

        else -> false
    }

    /**
     * Appends what [entries] answers to the journal, then tells the account's list, without waiting for it, where an
     * account is connected. The journal comes first, so that whatever the request cannot write, offline or failing, is
     * still there for the next run.
     */
    private suspend fun note(action: String, entries: suspend () -> List<SharedLinksJournal.Entry>) {
        val isNoted = environment.logger.recovering(
            describe = { "Could not $action for the shared links: ${it::class.simpleName}" },
            fallback = { false },
        ) {
            val noted = entries()
            if (noted.isNotEmpty()) journal.append(noted)
            noted.isNotEmpty()
        }
        if (isNoted) connectedFolder()?.let(journalApplier::applySoon)
    }

    /**
     * The shares as the list will have them once the journal is applied: an item renamed while the list could not be
     * told is still shared under its new name, and its next rename must follow it too.
     */
    private suspend fun sharedNow() = pendingApplied(mirror.load().document, journal.load())

    /** [document] as applying [pending], this device's journal, will leave it. */
    private fun pendingApplied(document: SharedLinksDocument, pending: List<SharedLinksJournal.Entry>): SharedLinksDocument {
        val changes = SharedCopyChanges()
        pending.forEach { changes.take(it, document) }
        return changes.applyTo(document)
    }

    /**
     * Applies this device's journal where it holds anything, and answers why entries stay where some do: the cause
     * thrown, or [SharingFailure.UNKNOWN] where nothing was. Free while the journal is empty; otherwise it may wait for
     * a run's shared-copy step, which applies it too.
     */
    private suspend fun applyPendingJournal(folder: SyncFolder): SharingFailure? = failureOf("apply the shared links journal first") {
        if (journal.load().isEmpty()) return@failureOf null
        val failure = journalApplier.apply(folder)
        when {
            journal.load().isEmpty() -> null
            failure != null -> failure.toSharingFailure("apply the shared links journal first")
            else -> SharingFailure.UNKNOWN
        }
    }

    override suspend fun stopSharingEverythingNow(): SharingFailure? = journal.whileApplying {
        // Under the step's lock, as in stopSharing: no step that read the list before the stop uploads a copy afterwards.
        val folder = connectedFolder() ?: return@whileApplying SharingFailure.NOT_CONNECTED
        val stopped = mutableMapOf<String, List<String>>()
        val failure = failureOf("stop sharing everything") {
            // The listing finds the copies no list names; the list finds those a listing taken a moment earlier missed,
            // each by its link too. A copy only the listing shows has no link to ask by.
            val listed = folder.list().sharedFiles.associate { it.shareId to emptyList<String>() }
            val registered = when (val read = registry.read(folder)) {
                is SharedLinksRegistry.Read.Readable -> read.document.links.associate { it.shareId to it.linkParts }
                is SharedLinksRegistry.Read.FromNewerVersion -> return@failureOf SharingFailure.NEWER_VERSION
            }
            (listed + registered).forEach { (shareId, linkParts) ->
                folder.deleteSharedCopy(shareId, linkParts)
                stopped[shareId] = linkParts
            }
            null
        }
        if (stopped.isEmpty()) return@whileApplying failure
        // Also after a failure, so that the shares whose copies did go are not listed as working; a share another
        // device made meanwhile was not among them and stays.
        val removal = removeStopped(folder, stopped)
        failure ?: removal
    }

    /**
     * Removes the entries of [stopped], shares whose copies are already deleted (by id, with their link parts), from the
     * list. Their links work no
     * more whatever happens here, so a list that cannot be edited leaves their stops to the journal, which the next run
     * (or the next share, first) finishes, and they show as stopped meanwhile: only where even the journal cannot be
     * written is the list's failure answered, and stopping again finds the copies gone and edits the list.
     */
    private suspend fun removeStopped(folder: SyncFolder, stopped: Map<String, List<String>>): SharingFailure? {
        val failure = failureOf("remove the stopped shares from the list") {
            val edit = registry.edit(folder) { document ->
                SharedLinksRegistry.Change(
                    document = document.takeIf { it.links.any { entry -> entry.shareId in stopped.keys } }
                        ?.let { it.copy(links = it.links.filterNot { entry -> entry.shareId in stopped.keys }) },
                    result = Unit,
                )
            }
            when (edit) {
                is SharedLinksRegistry.Edit.Done -> null.also { folder.deleteStoppedCopies(stopped, environment.logger) }
                is SharedLinksRegistry.Edit.FromNewerVersion -> SharingFailure.NEWER_VERSION
                SharedLinksRegistry.Edit.Contended -> SharingFailure.UNKNOWN
            }
        } ?: return null
        return failure.takeUnless {
            environment.logger.recovering(
                describe = { "Could not note the stopped shares for the next run: ${it::class.simpleName}" },
                fallback = { false },
            ) {
                journal.append(stopped.keys.map(SharedLinksJournal.Entry::Stop))
                true
            }
        }
    }

    /** The folder of the account on screen; an action never connects, or acts for an account that is failing. */
    private fun connectedFolder(): SyncFolder? {
        val account = (stateHolder.value as? SyncState.Connected)?.account ?: return null
        return syncProviders.byId(account.providerId)
    }

    private suspend fun failureOf(action: String, block: suspend () -> SharingFailure?) = try {
        block()
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        exception.toSharingFailure(action)
    }

    private fun Exception.toSharingFailure(action: String): SharingFailure {
        environment.logger.log("Could not $action: ${this::class.simpleName}")
        return when (this) {
            is SyncScopeMissingException -> SharingFailure.SCOPE_MISSING
            is SyncNetworkException -> SharingFailure.NETWORK
            is SyncRemoteStorageFullException -> SharingFailure.REMOTE_STORAGE_FULL
            is SyncAuthorizationException -> SharingFailure.AUTHORIZATION
            else -> SharingFailure.UNKNOWN
        }
    }
}

/**
 * The entry with the link's parts: Dropbox's in `fileId` and `rlkey`, as versions before Google Drive read them (two
 * parts, in the order Dropbox answers them; any other count is left out, and the entry then makes no link), any other
 * service's under its own name in `provider` and `parts`.
 */
private fun SharedLinksEntry.withLinkParts(link: SharedLinkResult.Created) = when {
    link.provider != SyncProviderId.DROPBOX -> copy(provider = link.provider.id, parts = link.parts)
    link.parts.size == 2 -> copy(fileId = link.parts[0], rlkey = link.parts[1])
    else -> this
}
