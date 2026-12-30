/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.api.songs

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields
import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields.Field

/**
 * [text], a song's, with [changes] written into its details. A `{sorttitle}` or `{sortartist}` is only the old name's,
 * so it goes with a title or a first artist given another name ([isRenamed]), unless [changes] says what the new one is
 * sorted by.
 */
fun withSongDetails(text: String, changes: Map<Field, String?>): String {
    val old = ChordProParser.parseMetadata(text)
    val edited = ChordProMetadataFields.set(text = text, values = changes)
    val new = ChordProParser.parseMetadata(edited)
    val isSortTitleStale = Field.TITLE in changes && Field.SORT_TITLE !in changes && old.sortTitle != null && isRenamed(old.title, new.title)
    val isSortArtistStale = Field.ARTIST in changes && Field.SORT_ARTIST !in changes && old.sortArtist != null && isRenamed(old.artists.firstOrNull(), new.artists.firstOrNull())
    if (!isSortTitleStale && !isSortArtistStale) return edited
    return edited.split('\n').filterNot { line ->
        line.contains("sort", ignoreCase = true) && ChordProParser.parseMetadata(line).let { named ->
            (isSortTitleStale && named.sortTitle != null) || (isSortArtistStale && named.sortArtist != null)
        }
    }.joinToString("\n")
}

/**
 * Whether [new] is another name than [old] rather than the same one added to or cut (`東京` to `東京 (live)`), whose reading,
 * the name it is sorted by, still holds.
 */
fun isRenamed(old: String?, new: String?) = when {
    old == null || new == null -> old != new
    else -> !old.contains(new, ignoreCase = true) && !new.contains(old, ignoreCase = true)
}
