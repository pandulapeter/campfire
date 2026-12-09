/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation.googleDrive

import com.pandulapeter.campfire.data.model.hashing.Sha256
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.source.remote.api.sync.FolderDocumentMerges

/**
 * Makes a [DriveRepair.Merge]: reads the kept version of a folder document and each other one, and writes what the
 * others hold that it lacks ([FolderDocumentMerges]) as a new version of the kept one, as an edit is written (a new file
 * replacing it, the old one trashed and marked superseded by it), marked as holding them ([DriveRequests.MERGED]). An
 * other version holding nothing it lacks is trashed, superseded by the kept one; the others merged stay live until a
 * later listing finds the new version kept and holding them: written in the same repair, the new version may still lose
 * to another device's edit of the kept one made at the same moment, which would then stand without them.
 *
 * Nothing is written where the kept version changed since it was read (an edit, or a writer outside Campfire), or where
 * the merge would pass the folder document cap. Best effort as every repair: what fails is asked again by the next listing.
 */
internal class DriveDocumentMerger(
    private val requests: DriveRequests,
    private val ids: DriveIds,
    private val merges: FolderDocumentMerges,
    private val maxDocumentSize: Long,
) {

    /** The documents with a merge, by [LibraryFiles.identityKey], as [DriveListing] groups them. */
    val mergedNames = merges.names.mapTo(hashSetOf(), LibraryFiles::identityKey)

    /** Whether the folder document [name] has a merge, its versions kept apart by a listing merged rather than one kept. */
    fun hasMerge(name: String) = LibraryFiles.identityKey(name) in mergedNames

    /**
     * [kept], the bytes of the version kept, with what [others], the versions a listing keeps apart for a merge, hold that
     * it lacks: what a read answers until a listing has written the merge, as the merge will hold it.
     */
    fun merged(name: String, kept: ByteArray, others: List<ByteArray>): ByteArray {
        val merge = mergeOf(name) ?: return kept
        return others.fold(kept) { merged, other -> merge.merge(merged, other) ?: merged }
    }

    private fun mergeOf(name: String) = merges.names.firstOrNull { LibraryFiles.isSameLibraryName(it, name) }?.let(merges::of)

    /**
     * @param parentId The library folder a new version is written into.
     */
    suspend fun merge(repair: DriveRepair.Merge, parentId: String): Merged {
        val kept = live(repair.id) ?: return Merged.NOTHING
        val merge = mergeOf(kept.name) ?: return Merged.NOTHING
        val keptBytes = read(kept) ?: return Merged.NOTHING
        var merged: ByteArray? = null
        val heldAlready = mutableListOf<String>()
        val held = mutableListOf<String>()
        repair.others.forEach { id ->
            val other = live(id) ?: return@forEach
            val otherBytes = read(other) ?: return@forEach
            val next = merge.merge(merged ?: keptBytes, otherBytes)
            if (next != null) merged = next else if (merged == null) heldAlready += id
            held += id
        }
        val trashed = heldAlready.filter { id ->
            requests.update(id = id, trashed = true, appProperties = mapOf(DriveRequests.SUPERSEDED_BY to kept.id)) != null
        }
        val bytes = merged?.takeIf { it.size <= maxDocumentSize } ?: return Merged(written = null, trashed = trashed)
        if (live(kept.id)?.headRevisionId != kept.headRevisionId) return Merged(written = null, trashed = trashed)
        val created = ids.creating { id ->
            requests.createFile(
                id = id,
                name = kept.name,
                parentId = parentId,
                bytes = bytes,
                appProperties = mapOf(DriveRequests.REPLACES to kept.id, DriveRequests.MERGED to markOf(held - heldAlready.toSet())),
            )
        }.toDriveFile() ?: return Merged(written = null, trashed = trashed)
        val superseded = requests.update(id = kept.id, trashed = true, appProperties = mapOf(DriveRequests.SUPERSEDED_BY to created.id))
        // A head that moved in between is a writer outside Campfire: both versions stand, as an edit leaves them, marked so.
        val isSuperseded = superseded != null && superseded.headRevisionId == kept.headRevisionId
        if (superseded != null && !isSuperseded) requests.update(id = kept.id, trashed = false, appProperties = mapOf(DriveRequests.KEPT_BESIDE to created.id))
        return Merged(written = created, trashed = if (isSuperseded) trashed + kept.id else trashed)
    }

    /** As many of [ids] as Drive lets one property name; one left out is merged again, harmlessly, by a later listing. */
    private fun markOf(ids: List<String>): String {
        val room = DriveRequests.MAX_PROPERTY_SIZE - DriveRequests.MERGED.length
        return ids.fold("") { mark, id -> (if (mark.isEmpty()) id else "$mark,$id").takeIf { it.encodeToByteArray().size <= room } ?: mark }
    }

    private suspend fun live(id: String) = requests.get(id)?.takeUnless { it.trashed }?.toDriveFile()

    /** The whole file, or null where it is gone, past the cap, or not what its checksum says. */
    private suspend fun read(file: DriveFile): ByteArray? {
        if (file.size > maxDocumentSize) return null
        val bytes = (requests.media(file.id, declaredSize = file.size, maxSize = maxDocumentSize) as? DriveRequests.Media.Read)?.bytes ?: return null
        val isWhole = bytes.size.toLong() == file.size && (file.sha256Checksum == null || Sha256.hashToHex(bytes) == file.sha256Checksum)
        return bytes.takeIf { isWhole }
    }

    /** What a merge changed in Drive: the new version, if one was written, and the versions trashed. */
    class Merged(
        val written: DriveFile?,
        val trashed: List<String>,
    ) {
        companion object {
            val NOTHING = Merged(written = null, trashed = emptyList())
        }
    }
}
