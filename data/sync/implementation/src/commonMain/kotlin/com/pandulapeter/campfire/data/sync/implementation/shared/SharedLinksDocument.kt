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

import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.JsonElement

/**
 * `shared-links.json` at the root of the cloud folder: the account's list of shared links, which every device connected
 * to it reads and edits. [unknownFields] keep what a later version adds at the top, as each entry's do, so that this
 * version's edit does not drop them; a change that a version cannot safely ignore raises [version] instead.
 *
 * @param stopped The ids of the shares that left the list, oldest first, at most [MAX_STOPPED] ([SharedLinksRegistry]
 *   adds them): a version of the list written before their stop, still standing beside this one (two Google Drive library
 *   folders), is merged into it without them ([SharedLinksMerge]). A version without it keeps it as an unknown member.
 */
internal data class SharedLinksDocument(
    val version: Int = SharedLinksFormat.VERSION,
    val links: List<SharedLinksEntry> = emptyList(),
    val stopped: List<String> = emptyList(),
    val unknownFields: Map<String, JsonElement> = emptyMap(),
) {

    /** The entry of the library file [fileName] of [kind], under any case or Unicode form of the name. */
    fun entryFor(kind: SharedLinkKind, fileName: String) = links.firstOrNull {
        it.kind == kind.id && LibraryFiles.isSameLibraryName(it.fileName, fileName)
    }

    /** This list with the shares of [previous] it no longer names added to [stopped], the oldest dropped past the bound. */
    fun withStopsSince(previous: SharedLinksDocument): SharedLinksDocument {
        val listed = links.mapTo(hashSetOf()) { it.shareId }
        val gone = previous.links.map { it.shareId }.filter { it !in listed && it !in stopped }.distinct()
        return if (gone.isEmpty()) this else copy(stopped = (stopped + gone).takeLast(MAX_STOPPED))
    }

    companion object {
        /** Far more stops than a list written before them would ever be merged back across. */
        const val MAX_STOPPED = 1_000
    }
}

/**
 * One shared item.
 *
 * @param fileId With [rlkey], the parts of the Dropbox link that the Campfire link carries; empty for another provider.
 * @param sharedAt `yyyy-MM-dd`, for display only.
 * @param state One of [STATE_OK], [STATE_ORPHANED], and [STATE_TOO_LARGE]; another version's unknown state reads as ok.
 * @param built What the copy in the folder was last built from, absent until a run first builds it.
 * @param copyMissing The copy is gone from the folder, so the link opens nothing for good; [state] is then
 * [STATE_ORPHANED]. A member rather than a state of its own: a version without it reads an unknown state as ok, and
 * would show the dead link as working, while it keeps an unknown member and writes `orphaned` itself. Never cleared,
 * since a copy put back by hand does not bring a deleted file's link back; sharing the item again replaces the entry.
 * @param leftOutAttachments How many attachments its songs name the copy last built leaves out for their size
 * (`ImportLimits.MAX_SHARED_ATTACHMENTS_SIZE`); a version without it keeps it as an unknown member.
 * @param includesDrawings False where the copy's songs go without what is drawn on them; absent where they keep it, as every
 * entry written before the choice does, so that one including them is written as before. A version without it keeps it as an
 * unknown member, but builds the copy with the drawings.
 * @param provider The service of a link that is not Dropbox's ([SyncProviderId.id]), absent for Dropbox's, so that
 * Dropbox entries are written as before and every version reads them. A registry lives in one service's folder, so it
 * never mixes them, and a version without it never meets another service's: it cannot connect to one.
 * @param parts The parts of a [provider]'s link, in its own order (Google Drive's file id); absent for Dropbox's, whose
 * parts are [fileId] and [rlkey].
 */
@Serializable
internal data class SharedLinksEntry(
    val shareId: String = "",
    val kind: String = "",
    val fileName: String = "",
    val title: String = "",
    val fileId: String = "",
    val rlkey: String = "",
    val sharedAt: String? = null,
    val state: String = STATE_OK,
    val built: SharedCopyBuild? = null,
    val copyMissing: Boolean = false,
    val leftOutAttachments: Int = 0,
    val provider: String? = null,
    val parts: List<String>? = null,
    val includesDrawings: Boolean? = null,
    @Transient val unknownFields: Map<String, JsonElement> = emptyMap(),
) {

    /** Whether the copy's songs keep what is drawn on them, see [includesDrawings]. */
    val areDrawingsIncluded get() = includesDrawings != false

    /** The service whose folder holds the copy. */
    val providerId get() = provider?.let(::SyncProviderId) ?: SyncProviderId.DROPBOX

    /** The parts of the link, in the order [providerId]'s folder answered them. */
    val linkParts get() = if (provider == null) listOf(fileId, rlkey) else parts.orEmpty()

    companion object {
        const val STATE_OK = "ok"
        const val STATE_ORPHANED = "orphaned"
        const val STATE_TOO_LARGE = "tooLarge"
    }
}

/**
 * What a shared copy was built from, so that every device can tell without reading anything whether its own copy could
 * differ: the fingerprint of its [inputs], the [build] number of the Campfire that built it, and the copy's content
 * [hash], which is missing where the inputs made a copy too large to share.
 *
 * @param revision The folder's revision of the copy holding [hash], as the build uploaded it or found it: a copy the
 *   service lists without a hash (Google Drive may, and a copy updated in place keeps its id) is current while it is
 *   still at that revision. Absent where the build wrote none, and dropped by a version that knows no such member, whose
 *   edit only costs one more build.
 */
@Serializable
internal data class SharedCopyBuild(
    val inputs: String,
    val build: Int,
    val hash: String? = null,
    val revision: String? = null,
)
