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

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.hashing.Sha256
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.library.SyncCollection
import com.pandulapeter.campfire.data.model.sync.SyncSummary
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLocalSource
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLock
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteWriteResult
import com.pandulapeter.campfire.data.sync.implementation.SyncIndexEntry
import com.pandulapeter.campfire.data.sync.implementation.SyncKey
import com.pandulapeter.campfire.data.sync.implementation.SyncOperation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * How a content file moves (in Campfire, a picture or an attachment). Its name is its content
 * (`LibraryFiles.isLibraryFileNamedFor`), so two copies of one name are the same file unless one is damaged, and a
 * content file is never a conflict: a copy whose bytes are not what its name says is never uploaded, never written into
 * the library, and is replaced by an intact one from the other side wherever there is one. That check is also what
 * stands in for the hash [readLocalListing] does not take of a content file.
 *
 * [imageWritesGates] are, by content collection, the app's gate around storing a content file and writing the document
 * that names it (Campfire's `ImageRepository.withImagesKept`): [deleteLocally] decides inside it, so that a document saved during the run naming
 * a file this run was about to delete either is on disk when the deletion looks, or is written after the file is gone
 * and stores it again.
 */
internal class ImageTransfers(
    private val libraryFileLocalSource: LibraryFileLocalSource,
    private val libraryFileLock: LibraryFileLock,
    private val references: Map<SyncCollection, SyncReferences>,
    private val logger: Logger,
    private val imageWritesGates: Map<SyncCollection, ContentWritesGate>,
    private val batchSize: Int,
) {

    /**
     * The folder's copies found not to be what their names say, with the content hash the folder gave them: one
     * is not downloaded again while the listing shows it unchanged, which would fetch the whole file on every run and
     * every change of the folder only to refuse it again. In memory for the life of the process (the engine is one), and
     * forgotten once the listing shows other content under the name or none.
     */
    private val damagedInFolder = mutableMapOf<SyncKey, String>()
    private val damagedInFolderLock = Mutex()

    /**
     * The pass's deletions of content files here, as one batch: the plan knew what the documents named when the run
     * listed the library, which says nothing about a document saved since. So what every referencing document here names
     * is read again, under the library's lock and inside its collection's gate, and a file one names now goes back up
     * instead; where a referencing document cannot be read, nothing is deleted. A file an unsaved document names
     * ([HeldContentFiles.named]) is kept the same way, and one only a restorable document names is left here, for the app
     * to move away after the run. A file changed since the listing goes up too, as [sendUp] decides.
     */
    suspend fun deleteLocally(pass: SyncPass, operations: List<SyncOperation>): List<Pair<SyncOperation, SyncEngine.OperationOutcome>> =
        operations.groupBy { it.key.kind }.flatMap { (content, ofContent) -> deleteLocally(pass, content, ofContent) }

    private suspend fun deleteLocally(
        pass: SyncPass,
        content: SyncCollection,
        operations: List<SyncOperation>,
    ): List<Pair<SyncOperation, SyncEngine.OperationOutcome>> {
        var decided = emptyList<Pair<SyncOperation, SyncEngine.OperationOutcome?>>()
        throughGateOf(content) { held ->
            decided = libraryFileLock.withLock {
                // What the editor's unsaved text names counts as named: a Save after this would otherwise name a picture
                // gone from every device.
                val named = namedNow(content)?.plus(held.named)
                val restorable = held.restorable
                if (named == null || restorable == null) return@withLock operations.map { it to SyncEngine.OperationOutcome() }
                operations.map { operation ->
                    val isRestorableOnly = operation.key.name in restorable && operation.key.name !in named
                    operation to if (isRestorableOnly) SyncEngine.OperationOutcome() else deleteUnlessNamed(pass, operation.key, named)
                }
            }
        }
        return decided.map { (operation, outcome) ->
            operation to (outcome ?: sendUp(pass, SyncOperation.Upload(operation.key, expectedRevision = null)))
        }
    }

    private suspend fun throughGateOf(content: SyncCollection, block: suspend (held: HeldContentFiles) -> Unit) =
        imageWritesGates[content]?.invoke(block) ?: block(HeldContentFiles())

    /** Null where the picture goes back up instead. Must be called under [libraryFileLock]. */
    private suspend fun deleteUnlessNamed(pass: SyncPass, key: SyncKey, named: Set<String>): SyncEngine.OperationOutcome? {
        val local = libraryFileLocalSource.readLibraryFile(key.kind, key.name) ?: return SyncEngine.OperationOutcome(removals = setOf(key))
        if (key.name in named || localHashOf(key, local) != pass.index[key]?.localHash) return null
        // Finished together once started, as SyncEngine's deletions are.
        withContext(NonCancellable) {
            libraryFileLocalSource.deleteLibraryFile(key.kind, key.name)
            pass.run.onLocalFileChanged(key)
        }
        return SyncEngine.OperationOutcome(removals = setOf(key), summary = SyncSummary(deletedLocally = 1))
    }

    /**
     * Every file of [content] a document here names as the files are now ([references]), or null where one cannot be
     * read. Read [batchSize] at a time, as [readLocalListing] reads them, since an editor's Save waits on the locks this runs under.
     */
    private suspend fun namedNow(content: SyncCollection): Set<String>? = try {
        val documents = libraryFileLocalSource.loadLibraryFiles().filter { references[it.kind]?.target == content }
        if (documents.any { it.size > it.kind.maxSize }) return null
        coroutineScope {
            documents.chunked(batchSize).flatMapTo(mutableSetOf()) { batch ->
                batch.map { file ->
                    async { libraryFileLocalSource.readLibraryFile(file.kind, file.name)?.let(references.getValue(file.kind)::of).orEmpty() }
                }.awaitAll().flatten()
            }
        }
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        logger.log("Kept the files this run would have deleted: the documents naming files could not be read (${exception.message}).")
        null
    }

    /**
     * A download, or a content file on both sides that the index does not know in step. An intact copy here is the file,
     * which only needs the index entry, unless the service says the folder's copy holds other bytes, which this one then
     * replaces.
     */
    suspend fun bringDown(pass: SyncPass, key: SyncKey, revision: String): SyncEngine.OperationOutcome {
        val (settled, sizeHere) = settleWithCopyHere(pass, key, revision)
        if (settled != null) return settled
        if (isKnownDamaged(pass, key)) return damagedFolderCopy(pass, key, "the cloud folder's copy is still the damaged one, not downloaded again")
        val downloaded = pass.downloadToWrite(key)
        if (!isIntact(key, downloaded.bytes)) {
            pass.run.provider.contentHashOf(downloaded.bytes)?.let { hash -> damagedInFolderLock.withLock { damagedInFolder[key] = hash } }
            return damagedFolderCopy(pass, key, "the cloud folder's copy is not the file its name says")
        }
        val isWritten = libraryFileLock.withLock {
            // Anything intact under this name is this very file, written meanwhile by the app (an import or a Save). Only a
            // file that was not there before the download, or is of another size now, can be one, so only such a file is
            // read.
            val currentSize = libraryFileLocalSource.libraryFileSize(key.kind, key.name)
            val isWrittenMeanwhile = currentSize != null && currentSize != sizeHere &&
                libraryFileLocalSource.readLibraryFile(key.kind, key.name)?.let { isIntact(key, it) } == true
            if (isWrittenMeanwhile) {
                false
            } else {
                // Finished together once started, as SyncEngine's download is.
                withContext(NonCancellable) {
                    libraryFileLocalSource.writeLibraryFile(key.kind, key.name, downloaded.bytes)
                    pass.run.onLocalFileChanged(key)
                }
                true
            }
        }
        return SyncEngine.OperationOutcome(
            entries = mapOf(key to SyncIndexEntry(localHashOf(key, downloaded.bytes), downloaded.revision)),
            summary = if (isWritten) SyncSummary(downloaded = 1) else SyncSummary(),
        )
    }

    /** Whether the folder's copy is one found damaged before, unchanged since; forgets every other one first. */
    private suspend fun isKnownDamaged(pass: SyncPass, key: SyncKey) = damagedInFolderLock.withLock {
        damagedInFolder.entries.removeAll { (damaged, hash) -> pass.remoteFiles[damaged]?.contentHash != hash }
        key in damagedInFolder
    }

    /**
     * A folder copy that is not what its name says, with no intact copy here to replace it. It is a failure only where a
     * document here names it, or an unsaved one does, since only then is something missing here; otherwise it is
     * left out quietly, the index left alone. It is never deleted from the folder either way: whether a document on
     * another device names it, nothing here can tell, and a content file is never deleted on a guess. Where some
     * referencing document here could not be read, it counts as named.
     */
    private suspend fun damagedFolderCopy(pass: SyncPass, key: SyncKey, reason: String): SyncEngine.OperationOutcome {
        var isHeld = false
        throughGateOf(key.kind) { held -> isHeld = key.name in held.named }
        val isNamed = isHeld || pass.references.namedIn(key.kind)?.contains(key.name) != false
        return if (isNamed) failed(key, reason) else SyncEngine.OperationOutcome()
    }

    /**
     * What [bringDown] settles with the copy here alone: the outcome where it is intact, with the size of the copy that
     * was there. The copy is read and let go of here, so a 50 MB file is never held beside its download.
     */
    private suspend fun settleWithCopyHere(pass: SyncPass, key: SyncKey, revision: String): Pair<SyncEngine.OperationOutcome?, Long?> {
        val local = libraryFileLocalSource.readLibraryFile(key.kind, key.name) ?: return null to null
        if (!isIntact(key, local)) return null to local.size.toLong()
        val remoteHash = pass.remoteFiles[key]?.contentHash
        val localHash = pass.run.provider.contentHashOf(local)
        // Where either side cannot say, nothing says the folder's copy is damaged, and a copy that is would be refused
        // by every device that tried to download it rather than spread.
        val outcome = if (remoteHash == null || localHash == null || localHash == remoteHash) {
            SyncEngine.OperationOutcome(entries = mapOf(key to SyncIndexEntry(localHashOf(key, local), revision)))
        } else {
            upload(pass, key, local, expectedRevision = revision)
        }
        return outcome to local.size.toLong()
    }

    /** An upload: of an intact file only, a damaged one being replaced from the folder where the folder has it. */
    suspend fun sendUp(pass: SyncPass, operation: SyncOperation.Upload): SyncEngine.OperationOutcome {
        val key = operation.key
        // Deleted between the listing and now, which the next run will see as a deletion and handle properly.
        val bytes = libraryFileLocalSource.readLibraryFile(key.kind, key.name) ?: return SyncEngine.OperationOutcome()
        if (isIntact(key, bytes)) return upload(pass, key, bytes, operation.expectedRevision)
        val remote = pass.remoteFiles[key] ?: return failed(key, "this device's copy is not the file its name says")
        return bringDown(pass, key, remote.revision)
    }

    private suspend fun upload(pass: SyncPass, key: SyncKey, bytes: ByteArray, expectedRevision: String?) =
        when (val result = pass.run.provider.upload(key.kind, key.name, bytes, expectedRevision)) {
            is RemoteWriteResult.Written -> SyncEngine.OperationOutcome(
                entries = mapOf(key to SyncIndexEntry(localHashOf(key, bytes), result.revision)),
                summary = SyncSummary(uploaded = 1),
            )

            // Another device put the file there meanwhile: the next pass finds it on both sides and settles it here.
            RemoteWriteResult.Conflict -> SyncEngine.OperationOutcome(isUnresolved = true)
        }

    /** Hashed a slice at a time with a yield between them, since a content file may be 50 MB. */
    private suspend fun isIntact(key: SyncKey, bytes: ByteArray) = LibraryFiles.isLibraryFileNamedFor(key.name, Sha256.hashToHexYielding(bytes))

    /** The index is left alone, so the next run sees this file as it was and tries again. */
    private fun failed(key: SyncKey, reason: String): SyncEngine.OperationOutcome {
        logger.log("Could not sync \"${key.path}\": $reason.")
        return SyncEngine.OperationOutcome(summary = SyncSummary(failed = listOf(key.name)))
    }
}
