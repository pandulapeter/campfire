/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.model

import kotlinx.serialization.Serializable

/**
 * The on-disk shape of a `deleted/<id>.json`: either a [song] or a [setlist]. Setlists, and the entries of the ones that
 * held a song, are kept as the text of a setlist file ([SetlistDocumentFormat]), so that the rules of reading one, its
 * unknown members included, are the same here.
 *
 * @param version Above [FORMAT_VERSION] only in a record this version cannot read, which it leaves alone.
 */
@Serializable
internal data class RecentlyDeletedDocument(
    val version: Int = FORMAT_VERSION,
    val deletedAt: Long,
    val song: DeletedSongDocument? = null,
    val setlist: DeletedSetlistDocument? = null,
) {
    companion object {
        const val FORMAT_VERSION = 1
    }
}

/**
 * @param setlists The setlists that held the song, by the file name they had then, each a setlist file's text of its
 *   entries alone.
 * @param movedSetlists The ones filed under another name since, or anew, which may be one that [setlists] has too.
 */
@Serializable
internal data class DeletedSongDocument(
    val fileName: String,
    val text: String,
    val setlists: Map<String, String> = emptyMap(),
    val movedSetlists: List<MovedSetlistDocument> = emptyList(),
    val transposition: Int? = null,
    val tempo: Int? = null,
    val capo: Int? = null,
    val autoScrollSpeed: Int? = null,
    val beatLevels: Map<String, List<String>>? = null,
    val foldedSections: Set<String>? = null,
    val midiNumbers: Map<String, List<Int?>>? = null,
    val unsavedTexts: List<EditorDraftDocument> = emptyList(),
)

@Serializable
internal data class MovedSetlistDocument(
    val fileName: String,
    val since: Long,
    val text: String,
)

@Serializable
internal data class DeletedSetlistDocument(
    val fileName: String,
    val text: String,
)
