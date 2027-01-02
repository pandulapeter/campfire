/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.run

import com.pandulapeter.campfire.data.source.remote.api.sync.SyncRemoteStorageFullException
import com.pandulapeter.campfire.data.sync.implementation.index.SyncIndexDocument
import com.pandulapeter.campfire.data.sync.implementation.merge.MergedFolderDocument
import com.pandulapeter.campfire.data.sync.implementation.SyncIndexEntry
import com.pandulapeter.campfire.data.sync.implementation.SyncKey
import com.pandulapeter.campfire.data.sync.implementation.SyncOperation
import com.pandulapeter.campfire.data.model.library.SyncCollection
import com.pandulapeter.campfire.data.model.library.SyncCollections
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.sync.SyncDeletionDirection
import com.pandulapeter.campfire.data.model.sync.SyncDeletionPolicy
import com.pandulapeter.campfire.data.model.sync.SyncProgress
import com.pandulapeter.campfire.data.model.sync.SyncSummary
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLock
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLocalSource
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncFolder
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteFile
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteSharedFile
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit

/**
 * Carries out what [SyncPlanner] worked out.
 *
 * Everything here is written so that a run which is interrupted - the network drops, the app is killed, the user
 * stops it - leaves the library usable and the next run able to pick up: the index has a file as moved only once it
 * has, and names what is about to be sent before it goes ([SyncIndexEntry.sent]), so anything half done simply looks
 * unsynced next time rather than done. The index is
 * handed out as it grows rather than only when a pass completes, because a run that is stopped after four hundred
 * downloads has to keep those four hundred: forgotten, every one of them would come back as a file present on both
 * sides with nothing to say which is newer, and any the user edited in between would end up as a conflict copy.
 *
 * A failure on one file does not end the run. A file the storage cannot read must not keep the other four hundred
 * from travelling: it is left out of the plan on both sides, its index entry kept for the run that can read it, and
 * named in the summary. Only the failures that make every further call pointless - the credentials being refused, the
 * service being unreachable, the remote folder being full - stop it. A file that failed is named in the summary,
 * because a run that says nothing about it reads as a backup that works.
 *
 * Every change this makes to a library file is decided about and carried out under [libraryFileLock], the lock the
 * app's repositories write under, and nothing else is: a request is never made while it is held. Each one is
 * reported to [synchronize]'s `onLocalFileChanged` once it is on disk, and not before: whoever re-reads the file for it
 * must not be able to read it ahead of the change. That is what lets the repositories re-read the files a run touched
 * rather than the whole library.
 *
 * The engine never reads a document's format itself. [references] says which content files a document names, which are
 * kept while one names them ([SyncPlanner]); [conflictPolicies] lets a document whose two versions differ only in parts
 * nobody chose be one document rather than a conflict, see [ConflictResolver.resolveWith]. [plantedContentHash] is the
 * other exception to keeping both: a file the app planted and nobody touched since yields to the cloud folder's
 * version, and to the folder's lack of one where it holds documents ([withUntouchedPlantedFilesLeftBehind]), unless a
 * document of the user's own names it ([documentReferences], read only then).
 */
internal class SyncEngine(
    private val libraryFileLocalSource: LibraryFileLocalSource,
    private val libraryFileLock: LibraryFileLock,
    /** The documents the user put here since they last went up, which the app marks as it writes them. */
    private val createdFiles: CreatedFiles,
    /** What the documents of each referencing collection name; a collection missing from it names nothing. */
    private val references: Map<SyncCollection, SyncReferences>,
    /** The collections whose conflicts a [ConflictPolicy] may settle; any other keeps both versions of every one. */
    conflictPolicies: Map<SyncCollection, ConflictPolicy>,
    /**
     * What the app planted under a name, as a content hash, or null for a file it did not plant; see
     * [ConflictResolver.resolveWith].
     */
    private val plantedContentHash: suspend (SyncKey) -> String?,
    /** The documents each referencing collection's documents name, read only to keep a planted one the user's names. */
    private val documentReferences: Map<SyncCollection, DocumentReferences>,
    /** Where the failures of single files are written. */
    private val logger: Logger,
    /** What the library is made of, which is how the keys of the index are read back. */
    val collections: SyncCollections,
    /**
     * Above this many bytes, a library file is moved alone rather than beside others: every file is held in memory whole
     * while it moves, several at once ([CONCURRENT_TRANSFERS], [CONCURRENT_DOWNLOADS] of downloads). Below it, that many
     * at once (at most 96 MiB of downloads) are what a phone spares a run.
     */
    private val largeFileThreshold: Long,
    /**
     * The app's folder document, whose base the index keeps: carried through the run, without the entries of the files
     * a `KEEP_AND_UPLOAD` makes new here, and written into every index with the fields this version owns in it.
     */
    private val folderDocument: MergedFolderDocument<*>,
    /**
     * By content collection, what runs the deletion of its files here exclusively of the app's writes of such a file and the
     * document naming it; one missing holds nothing besides, its files and documents written under [libraryFileLock] together.
     */
    imageWritesGates: Map<SyncCollection, ContentWritesGate> = emptyMap(),
) {

    private val conflictResolver = ConflictResolver(libraryFileLocalSource, libraryFileLock, conflictPolicies, plantedContentHash, logger)
    private val imageTransfers = ImageTransfers(libraryFileLocalSource, libraryFileLock, references, logger, imageWritesGates, READ_BATCH_SIZE)
    private val lostFileRestorer = LostFileRestorer(libraryFileLocalSource, references, logger)
    private val documentTransfers = DocumentTransfers(libraryFileLocalSource, libraryFileLock, conflictResolver, logger)
    private val remoteDeletions = RemoteDeletions(::failedOutcome)

    /**
     * @param onTransfersStarting Called before each pass's first request that changes anything, on either side, with the index
     *   to store first: a run cut off after it may have moved what no index says, which the next one is told by
     *   `SyncIndexDocument.isRunInProgress` and [SyncIndexEntry.sent].
     */
    suspend fun synchronize(
        provider: SyncFolder,
        document: SyncIndexDocument,
        accountId: String,
        onProgress: (SyncProgress) -> Unit,
        onIndexChanged: suspend (snapshot: () -> SyncIndexDocument) -> Unit,
        onLocalFileChanged: suspend (SyncKey) -> Unit,
        onTransfersStarting: suspend (snapshot: () -> SyncIndexDocument) -> Unit = {},
        deletionPolicy: SyncDeletionPolicy,
        answeredQuestion: Result.DeletionsNeedConfirmation? = null,
    ): Result {
        // An index written for a different account describes a different remote folder, and acting on it would read
        // that folder's absent files as deletions of this one's files.
        var index = document.takeIf { it.accountId == accountId }?.toIndex(collections).orEmpty()
        var syncedPreferences = folderDocument.baseIn(document).takeIf { document.accountId == accountId }
        // A save made while the question about them is open has made the folder again, without the files it held.
        val missingFoldersAskedAbout = document.takeIf { it.accountId == accountId }?.missingFolders.orEmpty().mapNotNull(collections::byId)
        var plantedFilesGoUp = document.takeIf { it.accountId == accountId }?.plantedFilesGoUp == true
        var summary = SyncSummary()
        val run = SyncRun(
            provider = provider,
            accountId = accountId,
            lastSyncedAt = document.lastSyncedAt,
            isAfterCutOff = document.accountId == accountId && document.isRunInProgress,
            createdFiles = createdFiles,
            onProgress = onProgress,
            onIndexChanged = onIndexChanged,
            onLocalFileChanged = onLocalFileChanged,
        )

        // Two passes at most. A file that a second device changed between this run's listing and its upload comes
        // back as a conflict; the second pass sees the revision it actually has now and resolves it properly. If it
        // happens again the run stops rather than chasing a device that is writing continuously, and the next sync
        // settles it.
        var pass = 0
        var unresolved = emptySet<SyncKey>()
        var cursor: String? = null
        var documentRevisions = emptyMap<String, String>()
        var sharedFiles = emptyList<RemoteSharedFile>()
        var asksForFollowUp = false
        val startIndex = index
        var lastListed = emptyList<RemoteFile>()
        var lastMarks = emptyMap<SyncKey, Long>()
        var lastLocalListing: LocalListing? = null
        val runDeletions = RunDeletions()
        while (pass < MAXIMUM_PASSES) {
            // Listing both sides is the part of a run with nothing to show for it yet, so the progress reported
            // here has no total and the indicator spins rather than sitting at zero.
            onProgress(SyncProgress())
            val listing = provider.list()
            val listed = listing.files
            cursor = listing.cursor
            documentRevisions = listing.documentRevisions
            sharedFiles = listing.sharedFiles
            index = withoutForeignEntries(index = index, listed = listed, libraryFileLocalSource = libraryFileLocalSource, libraryFileLock = libraryFileLock, logger = logger)
            // Under the lock, where the app marks a file and writes it, so that every one marked here is listed below.
            val marks = libraryFileLock.withLock { run.marks() }
            val localListing = readLocalListing(
                libraryFileLocalSource = libraryFileLocalSource,
                logger = logger,
                collections = collections,
                references = references,
                batchSize = READ_BATCH_SIZE,
                largeFileThreshold = largeFileThreshold,
            )
            lastListed = listed
            lastMarks = marks
            lastLocalListing = localListing
            val created = createdFiles.heldIn(localListing, marks, libraryFileLock)
            val tooLarge = localListing.tooLarge
            val unreadable = localListing.unreadable
            if (pass == 0) summary = summary.plus(SyncSummary(failed = tooLarge.map { it.name }))
            // Every pass: a file can be readable in the first one and not in the second.
            summary = summary.plus(SyncSummary(failed = unreadable.map { it.name }))
            val prepared = preparePass(
                index = index,
                listed = listed,
                local = localListing.states,
                tooLarge = tooLarge,
                unreadable = unreadable,
                created = created,
                isAfterCutOff = run.isAfterCutOff,
                canHoldFileName = libraryFileLocalSource::canHoldFileName,
                deletionPolicy = deletionPolicy,
                syncedPreferences = syncedPreferences,
                withoutEntriesOf = folderDocument::withoutEntriesOf,
            )
            index = prepared.index
            syncedPreferences = prepared.syncedPreferences
            val local = prepared.local
            val remote = prepared.remote
            val caseCollisions = prepared.caseCollisions
            val planningIndex = prepared.planningIndex
            // Named once per run rather than tried again every time: this device's file system cannot hold the name,
            // which no number of runs will change. Split off before the names are folded, so that such a name is never
            // matched onto a local one either.
            if (pass == 0) summary = summary.plus(SyncSummary(failed = prepared.unstorable))
            val planned = SyncPlanner.planned(
                local = local,
                remote = remote,
                index = planningIndex,
                references = localListing.references,
            )
            // Before the deletion guard counts them, so that a listing that was wrong raises no question either.
            val (plan, goUp) = planned.operations.withoutDeletionsTheFolderDenies(
                provider = provider,
                index = planningIndex,
                logger = logger,
                onProgress = onProgress,
            ).withUntouchedPlantedFilesLeftBehind(
                local = local,
                remote = remote,
                hasSynced = document.accountId == accountId && document.lastSyncedAt > 0,
                plantedFilesGoUp = plantedFilesGoUp,
                plantedContentHash = plantedContentHash,
            ) { planted -> documentReferences.namedByUnplanted(planted, localListing, libraryFileLocalSource, logger) }
            if (planned.holdsDeletionsBack) asksForFollowUp = true
            logger.log("Sync: pass ${pass + 1}, ${remote.size} files in the folder and ${local.size} here: ${plan.describedForLog()}")
            // Which is what most runs find, so nothing below this costs anything on an ordinary launch.
            if (plan.isEmpty()) {
                unresolved = emptySet()
                break
            }
            val missingFolders = localListing.missingFolders + missingFoldersAskedAbout
            val deletesWhatMissingFoldersHeld = plan.any { it is SyncOperation.DeleteRemote && it.key.kind in missingFolders }
            val question = runDeletions.check(
                plan = plan,
                knownKeys = prepared.knownKeys,
                isLocalFolderLost = local.none { it.key.kind.countsAsLibrary } || deletesWhatMissingFoldersHeld,
                policy = deletionPolicy,
                answeredQuestion = answeredQuestion,
            )?.copy(missingFolders = missingFolders)
            if (question != null) {
                logger.log("Sync: stopped to ask before ${question.count} of ${question.total} files are deleted (${question.direction})")
                // An answer about this device is carried out first where a missing folder keeps the other question asked, or
                // the two would alternate for ever. Any other question is remembered by nothing but its proportion, which
                // the files moved here would dilute until a later run deleted the rest unasked.
                if (question.direction == SyncDeletionDirection.LOCAL || !deletionPolicy.waivesLocalGuard || !deletesWhatMissingFoldersHeld) return question
            }
            val currentPass = SyncPass(
                run = run,
                index = index,
                remoteFiles = remote.associateBy { it.key },
                caseCollisions = caseCollisions,
                syncedPreferences = syncedPreferences,
                largeFiles = localListing.largeFiles + remote.filter { it.size > largeFileThreshold }.map { it.key },
                references = localListing.references,
                missingFolders = question?.missingFolders.orEmpty(),
                plantedFilesGoUp = goUp,
            )
            plantedFilesGoUp = goUp
            val sending = index.withSent(plan, local)
            val updated = sending.toMutableMap()
            val outcome = try {
                onTransfersStarting { currentPass.unfinishedIndex(updated, folderDocument::ownedFieldsIn) }
                apply(
                    pass = currentPass,
                    updated = updated,
                    // Left out of the finished plan and not before planning, whose rules look at the deletions of both sides.
                    plan = if (question == null) plan else plan.filterNot { it is SyncOperation.DeleteRemote },
                )
            } finally {
                // What was only about to go is known now, unless the process ended first.
                currentPass.index.forEach { (key, entry) -> if (updated[key] === sending[key]) updated[key] = currentPass.withGone(key, entry) }
            }
            if (question != null) return question
            index = outcome.index
            summary = summary.plus(outcome.summary)
            unresolved = outcome.unresolved
            run.onPassEnded()
            if (unresolved.isEmpty()) break
            pass++
        }
        // Still contested when the passes ran out, so the two sides differ and nothing this run did settled it. Named
        // the way a file that failed is, since a run that says nothing about it would count as the last successful one
        // and read as a library that is in step.
        summary = summary.plus(SyncSummary(failed = unresolved.map { it.name }))
        // The next run downloads what came back, whose integrity check is what guards against a wrong revision.
        if (lastLocalListing != null && lostFileRestorer.restoreMissing(provider, lastLocalListing, lastListed, before = startIndex, after = index)) {
            asksForFollowUp = true
        }

        run.settledMarks += provider.marksInStep(lastMarks, index, lastListed, logger)
        return Result.Completed(
            summary = summary,
            cursor = cursor,
            documentRevisions = documentRevisions,
            sharedFiles = sharedFiles,
            asksForFollowUp = asksForFollowUp,
            index = SyncIndexDocument.of(
                providerId = provider.id.id,
                accountId = accountId,
                lastSyncedAt = document.lastSyncedAt,
                index = index,
                syncedPreferences = syncedPreferences,
                syncedPreferencesFields = folderDocument.ownedFieldsIn(syncedPreferences),
            ).copy(plantedFilesGoUp = plantedFilesGoUp, settledMarks = run.settledMarks.toMap()),
        )
    }

    /**
     * Carries out [plan], changing the index stored before it ([updated], see [SyncIndexEntry.sent]) as each operation ends.
     *
     * Every operation is at least one request of its own, and run one after another, a first sync of a few hundred
     * files would be a few hundred round trips end to end, the slowest thing the app does by a wide margin. Files do not
     * depend on each other, so they go at once, [CONCURRENT_TRANSFERS] at a time ([CONCURRENT_DOWNLOADS] for downloads):
     * enough to hide the latency, few enough that the service answers with files rather than with rate limiting.
     *
     * The ordering that does matter is kept between the groups: outgoing content files, incoming files, other uploads, those of
     * copies the app empties ([DocumentTransfers.uploadFoldedCopy]), deletions. A document uploaded before the files it names,
     * by a run killed in between, names files the folder lacks, and a conflict uploads this device's version of a document
     * too, so the content files go first of all, needing nothing else on disk; a download has to be on disk before anything
     * that reads the library acts on it, and a deletion that ran before a download would undo it. Remote deletions go to the
     * provider together ([RemoteDeletions.delete]), and a content file's here as one batch ([ImageTransfers.deleteLocally]),
     * neither spread over the permits. A large file moves alone besides ([largeFileThreshold]): a few attachments at 50 MB
     * each, held whole, are more than a phone's heap.
     *
     * [SyncRun.onIndexChanged] is called under the same lock the results are merged under, so the snapshots arrive in
     * the order they were taken and the last one handed out is always the most complete. What is handed out is a way to
     * take the snapshot rather than the snapshot, since building one costs as much as the index is long and most of
     * them are never written. It reads the pass's own map, so it may be called in exactly three places:
     * inside [synchronize]'s `onTransfersStarting`, ahead of the pass's first operation, inside
     * [SyncRun.onIndexChanged], which runs under the lock, and after [synchronize] has returned or thrown, when nothing
     * writes to that map any more. Never from a coroutine launched out of [SyncRun.onIndexChanged].
     */
    private suspend fun apply(pass: SyncPass, updated: MutableMap<SyncKey, SyncIndexEntry>, plan: List<SyncOperation>): PassOutcome = coroutineScope {
        val run = pass.run
        var summary = SyncSummary()
        val unresolved = mutableSetOf<SyncKey>()
        var completed = 0
        // Remote deletions the provider has reported finished whose operations are not recorded yet: they are recorded
        // only once the whole call answers, minutes later for a large deletion, and the count moves with them meanwhile.
        var deletionsReportedAhead = 0
        // Whichever request finishes first writes to all of those, so the merging is done in one place.
        val results = Mutex()
        val permits = Semaphore(CONCURRENT_TRANSFERS)
        val downloadPermits = Semaphore(CONCURRENT_DOWNLOADS)
        val largeFilePermit = Semaphore(1)
        run.onProgress(SyncProgress(completed = 0, total = plan.size))

        suspend fun record(operation: SyncOperation, outcome: OperationOutcome) = results.withLock {
            updated += outcome.entries
            updated -= outcome.removals
            run.settledMarks += outcome.settledMarks
            summary = summary.plus(outcome.summary)
            if (outcome.isUnresolved) unresolved += operation.key
            completed++
            if (operation is SyncOperation.DeleteRemote && deletionsReportedAhead > 0) deletionsReportedAhead--
            run.onProgress(SyncProgress(completed = (completed + deletionsReportedAhead).coerceAtMost(plan.size), total = plan.size))
            run.onIndexChanged { pass.unfinishedIndex(updated, folderDocument::ownedFieldsIn) }
        }

        val entryOf: suspend (SyncKey) -> SyncIndexEntry? = { key -> results.withLock { updated[key] } }
        plan.groupBy { it.order }.entries.sortedBy { it.key }.forEach { (_, group) ->
            group.filterIsInstance<SyncOperation.DeleteRemote>().takeIf { it.isNotEmpty() }
                ?.let { deletions ->
                    remoteDeletions.delete(pass, deletions) { count ->
                        results.withLock {
                            deletionsReportedAhead = (deletionsReportedAhead + count).coerceAtMost(deletions.size)
                            run.onProgress(SyncProgress(completed = (completed + deletionsReportedAhead).coerceAtMost(plan.size), total = plan.size))
                        }
                    }
                }?.forEach { (operation, outcome) -> record(operation, outcome) }
            val pictureDeletions = group.filter { it is SyncOperation.DeleteLocal && it.isImage }
            imageTransfers.deleteLocally(pass, pictureDeletions).forEach { (operation, outcome) -> record(operation, outcome) }
            group.filterNot { it is SyncOperation.DeleteRemote || it in pictureDeletions }.map { operation ->
                // A large file takes its own permit first, so that one waiting for it holds none of the others' meanwhile.
                val gate = if (operation.key in pass.largeFiles) largeFilePermit else null
                val ofKind = if (operation is SyncOperation.Download) downloadPermits else permits
                async {
                    record(operation, gate.withOptionalPermit { ofKind.withPermit { if (run.accountFull.value == null) runOperation(pass, operation, entryOf) else OperationOutcome() } })
                }
            }.awaitAll()
            run.accountFull.value?.let { throw it }
        }
        PassOutcome(summary = summary, index = updated, unresolved = unresolved)
    }

    private suspend fun runOperation(pass: SyncPass, operation: SyncOperation, entryOf: suspend (SyncKey) -> SyncIndexEntry?): OperationOutcome = try {
        when (operation) {
            // A content file's name is its content, so both sides holding one hold the same file or one of them is damaged:
            // there is never a conflict to keep two versions of.
            is SyncOperation.Download -> if (operation.isImage) imageTransfers.bringDown(pass, operation.key, operation.revision) else documentTransfers.download(pass, operation)
            is SyncOperation.Upload -> when {
                operation.isImage -> imageTransfers.sendUp(pass, operation)
                operation.isFoldedCopy -> documentTransfers.uploadFoldedCopy(pass, operation, entryOf)
                else -> documentTransfers.upload(pass, operation)
            }
            is SyncOperation.Resolve -> if (operation.isImage) {
                imageTransfers.bringDown(pass, operation.key, operation.revision)
            } else {
                documentTransfers.resolve(pass, operation, isFirstMeeting = pass.isFirstMeeting(operation.key))
            }
            is SyncOperation.DeleteLocal -> documentTransfers.deleteLocally(pass, operation)

            is SyncOperation.DeleteRemote -> remoteDeletions.delete(pass, listOf(operation), onFinished = {}).single().second

            is SyncOperation.Forget -> OperationOutcome(removals = setOf(operation.key))
        }
    } catch (exception: SyncRemoteStorageFullException) {
        pass.run.accountFull.value = exception
        OperationOutcome()
    } catch (exception: Exception) {
        if (exception.endsTheRun) throw exception
        failedOutcome(operation.key, exception.message, isLocalStorageFull = pass.noteIfRefusedForSpace(operation, exception))
    }

    /** The index is left alone, so the next run sees this file as it was and tries again. */
    private fun failedOutcome(key: SyncKey, reason: String?, isLocalStorageFull: Boolean = false): OperationOutcome {
        logger.log("Could not sync \"${key.path}\": $reason")
        return OperationOutcome(summary = SyncSummary(failed = listOf(key.name), isLocalStorageFull = isLocalStorageFull))
    }

    sealed interface Result {

        /**
         * @param cursor The cursor of the last listing, see `RemoteListing.cursor`: every change made after it is either
         *   this run's, and so in [index], or one the run did not see.
         * @param documentRevisions The folder-level documents' revisions, as the run's last listing named them.
         * @param sharedFiles The shared copies, as the run's last listing named them, for the shared-copy step.
         * @param asksForFollowUp Whether the run left something for one more run to finish, which nothing else would
         *   start: content files no document names any more, kept while the documents were changing
         *   ([SyncPlan.holdsDeletionsBack]), or files a document names brought back into the folder from its history
         *   ([LostFileRestorer]).
         */
        data class Completed(
            val summary: SyncSummary,
            val cursor: String?,
            val documentRevisions: Map<String, String>,
            val sharedFiles: List<RemoteSharedFile>,
            val asksForFollowUp: Boolean,
            val index: SyncIndexDocument,
        ) : Result

        /**
         * The plan would have deleted [count] of the [total] files the index knows from the side [direction] names, and asks
         * first. Nothing of it moved, unless the run had an answer about this device and the question is about a missing
         * folder: then everything but the deletions in the cloud did. [missingFolders] are the document collections whose
         * folder is gone from this device, or was when an earlier run asked: remembered in the index for as long as the
         * question is open.
         */
        data class DeletionsNeedConfirmation(
            val count: Int,
            val total: Int,
            val direction: SyncDeletionDirection,
            val missingFolders: Set<SyncCollection> = emptySet(),
        ) : Result
    }

    /**
     * What one operation changed, merged into the pass by whoever finishes first. [settledMarks] are the marks of
     * [CreatedFiles] whose files are accounted for once [entries] are stored.
     */
    internal data class OperationOutcome(
        val entries: Map<SyncKey, SyncIndexEntry> = emptyMap(),
        val removals: Set<SyncKey> = emptySet(),
        val summary: SyncSummary = SyncSummary(),
        val isUnresolved: Boolean = false,
        val settledMarks: Map<SyncKey, Long> = emptyMap(),
    )

    private data class PassOutcome(
        val summary: SyncSummary,
        val index: Map<SyncKey, SyncIndexEntry>,
        val unresolved: Set<SyncKey>,
    )

    private companion object {
        const val MAXIMUM_PASSES = 2

        /** How many library files are read at once: hashed while the run prepares, checked before pictures are deleted. */
        const val READ_BATCH_SIZE = 64

        /**
         * Chosen for the round trip rather than for the CPU: the transfers are small text files and almost all of
         * the time is spent waiting on the network, so this is about how many answers can be in flight before the
         * service starts rate limiting instead.
         */
        const val CONCURRENT_TRANSFERS = 6

        /** Downloads drew no rate limiting at twice that where uploads did at six (Dropbox, measured), and took half the time. */
        const val CONCURRENT_DOWNLOADS = 12
    }
}
