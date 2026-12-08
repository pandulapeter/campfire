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

import com.pandulapeter.campfire.data.source.remote.api.sync.FolderDocumentMerges

/**
 * Two versions of the list of shares that a folder holds at once, both current (a Google Drive with two library folders,
 * each written by devices that saw only their own), merged by share id (the owner's ruling, 2026-12-08): every entry of
 * either stays, but one either version's `stopped` names, since that share's copy is deleted and its link dead. For an id
 * in both, the kept version's entry stands (the one the provider keeps, so a library made later wins, as for every
 * folder document), marked `copyMissing` where the other's is, since that is never cleared. The stops are the union.
 *
 * Null, for the provider to let the other version go, where the kept one lacks nothing of it, and where either is not a
 * list this version reads, as the provider would keep one version without a merge.
 */
internal object SharedLinksMerge : FolderDocumentMerges.Merge {

    override fun merge(kept: ByteArray, other: ByteArray): ByteArray? {
        val keptDocument = readable(kept) ?: return null
        val otherDocument = readable(other) ?: return null
        val merged = merged(keptDocument, otherDocument)
        return if (merged == keptDocument) null else SharedLinksFormat.encode(merged).encodeToByteArray()
    }

    fun merged(kept: SharedLinksDocument, other: SharedLinksDocument): SharedLinksDocument {
        val stopped = (kept.stopped + other.stopped).distinct()
        val stoppedIds = stopped.toHashSet()
        val othersById = other.links.associateBy { it.shareId }
        val keptIds = kept.links.mapTo(hashSetOf()) { it.shareId }
        val links = kept.links.filter { it.shareId !in stoppedIds }.map { entry ->
            if (!entry.copyMissing && othersById[entry.shareId]?.copyMissing == true) {
                entry.copy(state = SharedLinksEntry.STATE_ORPHANED, copyMissing = true)
            } else {
                entry
            }
        } + other.links.filter { it.shareId !in keptIds && it.shareId !in stoppedIds }
        // A stop is only ever added and the list of them kept whole here: trimming one a version still names would bring
        // it back with the next merge, and that version would have it again with the one after.
        return kept.copy(links = links, stopped = stopped, unknownFields = other.unknownFields + kept.unknownFields)
    }

    private fun readable(bytes: ByteArray) = (SharedLinksFormat.decode(bytes.decodeToString()) as? SharedLinksFormat.Decoded.Readable)?.document
}
