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

import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.source.remote.api.hashing.localContentHash

/**
 * What a shared copy is built from, as one hash (`SharedCopyBuild.inputs`): the item's kind, name, and content hash,
 * then, for a setlist, every song it names in its order with its content hash, or `-` for one not in the library.
 *
 * Every hash is the sync index's `localHash` of the file, so a run can tell from its index alone, without reading a song,
 * whether the copy could differ from the one last built. The names are the ones the registry and the setlist document
 * spell, never this device's spelling of the file, so that every device makes the same fingerprint of the same files.
 *
 * Last come the names of the library's pictures the copy's songs show, which is all a picture needs, its name being its
 * content: what changes a copy is a picture arriving in the library, or leaving it, under a name the songs already gave,
 * which no song's hash says. A copy showing none is fingerprinted as it was before pictures, so it is not built again for
 * them.
 *
 * A share that leaves its drawings out says so on a line of its own, and one that includes them says nothing, so that it is
 * fingerprinted as it was before there was a choice.
 *
 * @param songs The setlist's songs with their hashes, null for a song shared alone.
 * @param images The pictures the copy carries, in the order it carries them.
 */
internal fun sharedCopyFingerprint(
    kind: SharedLinkKind,
    fileName: String,
    hash: String,
    songs: List<Pair<String, String?>>?,
    images: List<String>,
    includesDrawings: Boolean,
): String {
    val lines = listOf("${kind.id} $fileName $hash") + songs.orEmpty().map { (name, songHash) -> "$name ${songHash ?: MISSING}" } +
        images.map { "$IMAGE$it" } + if (includesDrawings) emptyList() else listOf(DRAWINGS_LEFT_OUT)
    return localContentHash(lines.joinToString(separator = "\n").encodeToByteArray())
}

private const val MISSING = "-"

/** Before a picture's name, which no song's file name can be mistaken for, since a song's never holds a `/`. */
private const val IMAGE = "images/"

/** No song's line, which ends in a hash or [MISSING], and no picture's. */
private const val DRAWINGS_LEFT_OUT = "drawings/none"
