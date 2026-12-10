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

import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.library.SyncCollection
import com.pandulapeter.campfire.data.model.library.conflictCopyName

/**
 * Turns what Drive holds into a folder of unique names, as the engine needs it, and says what to change in Drive so
 * that it holds that too. Drive lets several files share a name, and Campfire makes them on purpose: an edit is a new
 * file of the same name (`replaces` naming the old one, trashed afterwards), and two devices writing one name at once
 * make two. So, per role and per name folded by [LibraryFiles.identityKey]:
 *
 * - A live file another live file of its role `replaces` is **superseded**, the trash of an edit not finished (the
 *   writer stopped in between): not listed, and its trash finished.
 * - A live file carrying `supersededBy`, which only a trash writes, was taken back out of the trash: with its folder
 *   (Drive's untrash of a folder untrashes every file in it, those trashed before it too) or by hand. Where following
 *   its `supersededBy` (through the trashed versions the provider asked about, [supersededTrashed]) leads to a live
 *   file, it is **superseded** as well, and goes back to the trash in favour of the version standing at the chain's end
 *   (the owner's ruling, 2026-12-08): a restored folder lists its current versions under their names. Where it leads
 *   to nothing live nor deleted, the user brought back a version nothing replaces now, and it is an ordinary file.
 *   Unless it is [DriveFile.isKeptBeside]: a writer outside Campfire changed it during an edit, and it stands beside the
 *   edit.
 * - A live file marked [DriveFile.isDeleted] was trashed by a deletion and came back with its folder (or by hand): it
 *   goes back to the trash, and so does a version whose `supersededBy` leads to it, since the name was deleted after
 *   them, live or in the trash: another device's repair, or this one's, may have trashed the deleted one before the
 *   versions it superseded, which then lead to nothing live. Unmarked, a deleted song would come back, and one deleted
 *   while another device edited it (whose edit is a new file replacing nothing, `DriveUploads`) would take the name from
 *   the edit, being older.
 * - Of the rest, **the oldest keeps the name** (Drive's creation time, then the id). One with the same bytes as an older
 *   one (checksum and size) is a resent create or two devices writing the same thing: trashed.
 * - Different bytes in a **document collection** are both versions of a conflict reached without a lock: each newer
 *   one is listed and renamed under the next number free among the role's folded names ([conflictCopyName], the name
 *   the engine gives its own conflict copies), so every device downloads it as one.
 * - Different bytes elsewhere are trashed: a content file is named by its bytes (another one under that name is damaged,
 *   and the engine replaces a damaged copy from an intact side), and a folder document or a shared copy cannot be
 *   numbered (a document's writer looks again after writing, and the later one withdraws).
 * - A **folder document with a merge** ([mergedNames]) keeps its other versions instead, while they hold anything the
 *   kept one lacks: [DriveRepair.Merge] writes that into a new version of the kept one, marked as holding them
 *   ([DriveFile.merged]), and a later listing keeps that version, orders the ones it names after it, finds they hold
 *   nothing more, and trashes them. Two library folders each written by devices that saw only their own make two live
 *   versions that are both current, and trashing either would lose what only it holds. The mark only orders: a version
 *   is trashed only once the kept one is read to hold all of it, so a mark that is wrong (an edit of the merged version
 *   that lost to another device's) loses nothing.
 * - While the library has several folders, a **folder document** written since the newest of them was made comes before
 *   any older one. A library the user trashed and restored weeks later is the oldest folder, and its documents the
 *   oldest files; the devices meanwhile wrote into a library made after the trash, so their preferences and shares
 *   stand, and the restored ones are trashed (the owner's ruling). The rule rests on creation times alone, so it still
 *   holds once the merge has moved every document into one folder.
 *
 * Pure and deterministic: devices repairing the same folder at once agree, whatever order Drive listed it in. The
 * provider lists what this answers whether or not the repairs then succeed, so the engine never sees two files under
 * one name; they are tried again by the next listing.
 */
internal object DriveListing {

    /**
     * @param supersededTrashed The trashed versions a live file's `supersededBy` passes through before a live file, by
     *   id, each with the id of the file that superseded it: what the provider asked about by id, the listing showing only
     *   live files.
     * @param deletedTrashed The trashed versions a deletion trashed that a live file's `supersededBy` reached the same way:
     *   that file is deleted too, whether or not the deleted version is still listed.
     * @param newestLibraryCreated The creation time of the newest library folder where there are several (null where
     *   there is one): the folder documents written since come first.
     * @param mergedNames The folder documents with a merge, by [LibraryFiles.identityKey].
     */
    fun resolve(
        children: Map<DriveRole, List<DriveFile>>,
        supersededTrashed: Map<String, String>,
        deletedTrashed: Set<String>,
        newestLibraryCreated: String?,
        mergedNames: Set<String>,
    ): Resolution {
        val repairs = mutableListOf<DriveRepair>()
        val listed = children.mapValues { (role, files) ->
            val order = if (role == DriveRole.Documents && newestLibraryCreated != null) {
                compareBy<DriveFile> { it.createdTime < newestLibraryCreated }.then(CREATION_ORDER)
            } else {
                CREATION_ORDER
            }
            val ordered = files.distinctBy { it.id }.sortedWith(order)
            resolveRole(role, current(ordered, supersededTrashed, deletedTrashed, repairs), repairs, mergedNames.takeIf { role == DriveRole.Documents }.orEmpty())
        }
        return Resolution(listed = listed, repairs = repairs)
    }

    /**
     * The files of a role that are neither superseded nor deleted, in their order; the others get their trash as a repair.
     * A deleted one stays among the live ones the chains follow, so that a version it superseded leads to its deletion.
     */
    private fun current(
        ordered: List<DriveFile>,
        supersededTrashed: Map<String, String>,
        deletedTrashed: Set<String>,
        repairs: MutableList<DriveRepair>,
    ): List<DriveFile> {
        val replacedBy = HashMap<String, DriveFile>()
        ordered.forEach { file ->
            val replaced = file.replaces
            if (replaced != null && replaced !in replacedBy) replacedBy[replaced] = file
        }
        val chains = SupersededChains(live = ordered.associateBy { it.id }, supersededTrashed = supersededTrashed, deletedTrashed = deletedTrashed)
        return ordered.filter { file ->
            val replacement = if (file.supersededBy == null) replacedBy[file.id] else chains.nextLive(file)
            val standing = if (file.isDeleted) file else replacement?.let(chains::standing) ?: file
            // Decided by the marks alone, never by whether a repair has been made: the listing that asks for the trash is
            // not the last one to find the file live while it is not made yet, failed, or another device's trash of the
            // deleted head has already taken that head out of the listing.
            val isDeleted = standing.isDeleted || chains.endsInDeletion(standing)
            when {
                isDeleted -> repairs += DriveRepair.TrashDeleted(id = file.id)
                standing.id != file.id -> repairs += DriveRepair.Trash(id = file.id, supersededBy = standing.id)
            }
            !isDeleted && standing.id == file.id
        }
    }

    private fun resolveRole(role: DriveRole, current: List<DriveFile>, repairs: MutableList<DriveRepair>, mergedNames: Set<String>): List<ListedFile> {
        val groups = current.groupBy { LibraryFiles.identityKey(it.name) }
        val takenKeys = groups.keys.toHashSet()
        val isNumbered = (role as? DriveRole.Collection)?.collection?.role == SyncCollection.Role.DOCUMENT
        return groups.keys.sorted().flatMap { key ->
            val isMerged = key in mergedNames
            val group = groups.getValue(key).let { group ->
                if (isMerged) {
                    val named = group.flatMapTo(hashSetOf()) { it.merged }
                    group.sortedBy { it.id in named }
                } else {
                    group
                }
            }
            val kept = mutableListOf<DriveFile>()
            val toMerge = mutableListOf<DriveFile>()
            // Equal bytes only where Drive gave a checksum: without one, two files cannot be shown to be one.
            val keptByBytes = HashMap<Pair<String, Long>, DriveFile>()
            group.forEach { file ->
                val bytes = file.sha256Checksum?.let { it to file.size }
                // Of two versions written from one, the later is a writer's that lost the race and withdraws: no merge.
                val sameBase = kept.firstOrNull()?.takeIf { isMerged && file.replaces != null && it.replaces == file.replaces }
                val same = bytes?.let(keptByBytes::get) ?: sameBase ?: kept.firstOrNull()?.takeUnless { isNumbered || isMerged }
                if (same == null && isMerged && kept.isNotEmpty()) {
                    toMerge += file
                } else if (same == null) {
                    kept += file
                    if (bytes != null) keptByBytes[bytes] = file
                } else {
                    repairs += DriveRepair.Trash(id = file.id, supersededBy = same.id)
                }
            }
            if (toMerge.isNotEmpty()) repairs += DriveRepair.Merge(id = kept.first().id, others = toMerge.map { it.id })
            // Every name of a group folds alike, and so do its numbered names: the search for a free number goes on from
            // where the last one stopped.
            var number = 2
            kept.mapIndexed { position, file ->
                if (position == 0) {
                    ListedFile(name = file.name, file = file)
                } else {
                    var name = conflictCopyName(file.name, number)
                    while (LibraryFiles.identityKey(name) in takenKeys) name = conflictCopyName(file.name, ++number)
                    number++
                    takenKeys += LibraryFiles.identityKey(name)
                    repairs += DriveRepair.Rename(id = file.id, name = name)
                    ListedFile(name = name, file = file)
                }
            }
        }
    }

    private val CREATION_ORDER = compareBy<DriveFile>({ it.createdTime }, { it.id })

    /**
     * @param listed Per role, what the engine sees: every name once, under the name it is listed by, which is the name
     *   a [DriveRepair.Rename] gives it.
     */
    class Resolution(
        val listed: Map<DriveRole, List<ListedFile>>,
        val repairs: List<DriveRepair>,
    )

    data class ListedFile(
        val name: String,
        val file: DriveFile,
    )
}

/** A change [DriveListing] asks of Drive, best effort: one not made is asked again by the next listing. */
internal sealed interface DriveRepair {

    /** The file changed. */
    val id: String

    /** Trashes a file, marking it as replaced by [supersededBy], whose version stands for it. */
    data class Trash(override val id: String, val supersededBy: String) : DriveRepair

    /** Trashes again a file a deletion trashed, or a version superseded by one, taken back out of the trash since. */
    data class TrashDeleted(override val id: String) : DriveRepair

    /** Gives a newer version of a name the conflict copy's name it is listed under. */
    data class Rename(override val id: String, val name: String) : DriveRepair

    /** Brings into the folder document [id], the version kept, what its [others] hold that it lacks ([DriveDocumentMerger]). */
    data class Merge(override val id: String, val others: List<String>) : DriveRepair
}
