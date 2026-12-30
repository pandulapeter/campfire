/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songInfo

import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields.Field
import com.pandulapeter.campfire.domain.api.songs.isRenamed
import com.pandulapeter.campfire.domain.api.text.nameForSorting

/**
 * The names a song is sorted by, in the Edit song details form. They follow the title and the artist typed over them: a
 * sort name nobody typed is the old name's and goes with it as the form is saved (`withSongDetails`), so the form shows
 * it gone as soon as the draft is another name, and back once it is the old one again. A draft therefore holds only the
 * sort names that were typed.
 *
 * @param offered What the form was opened with.
 * @param filedArtist The song's first artist, whose the sort name is, where [offered] joins several.
 */
internal class SortNameFields(private val offered: Map<Field, String>, private val filedArtist: String) {

    /** What the form opens on: [offered] but for the sort names, which nobody typed yet. */
    val draft = offered - setOf(Field.SORT_TITLE, Field.SORT_ARTIST)

    /** What the form shows of the fields [draft] does not hold, and what a value typed is a change from. */
    fun offeredFor(draft: Map<Field, String>): Map<Field, String> = offered + buildMap {
        if (isRenamed(offered[Field.TITLE].named(), draft[Field.TITLE].named())) put(Field.SORT_TITLE, "")
        if (isRenamed(filedArtist.named(), artistOf(draft).named())) put(Field.SORT_ARTIST, "")
    }

    /** What the song is sorted by while [field] is empty; null for any field but the sort names, and for a name not there. */
    fun automaticFor(field: Field, draft: Map<Field, String>): String? = when (field) {
        Field.SORT_TITLE -> draft[Field.TITLE]
        Field.SORT_ARTIST -> artistOf(draft)
        else -> null
    }.named()?.let(::nameForSorting)

    private fun artistOf(draft: Map<Field, String>) = draft[Field.ARTIST].let { if (it.named() == offered[Field.ARTIST].named()) filedArtist else it }

    private fun String?.named() = this?.trim()?.ifEmpty { null }
}
