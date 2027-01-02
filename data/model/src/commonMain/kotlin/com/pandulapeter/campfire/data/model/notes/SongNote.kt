/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.notes

/**
 * One thing its reader put on a song for themselves: a stroke, a note, or a picture, kept beside the song ([SongNotes]), never in its
 * text. It never changes: editing one removes it and adds another under a new [id], which is what lets two devices' notes be
 * merged without asking which of them is the newer.
 */
data class SongNote(
    /** Random, and never used again for anything else. */
    val id: String,
    /** The key in [SongNotes.bases] of the song's text as it was when this was put on it; null for what belongs to the whole song. */
    val base: String?,
    /** The written line of that text (0-based, as `ChordProMovedPlaces` has them) this stands above; null where [base] is. */
    val line: Int?,
    val content: Content,
    /**
     * The members this version does not know, as the text of a JSON object, or nothing where there are none: everything a
     * [Content.Unknown] holds besides its place, so that it is written back as it was.
     */
    val unknownFields: String = "",
) {

    sealed interface Content {

        /** A stroke, written as the attributes of the drawing format's `x_campfire_mark` directive (`DRAWING_FORMAT.md`). */
        data class Stroke(val attributes: String) : Content

        data class Text(val text: String) : Content

        /** A picture of `library/note-pictures`, as wide as [width] says in the words of ChordPro's `{image}` ("50%"), if it says. */
        data class Picture(val fileName: String, val width: String?) : Content

        /** What a later version put there and this one does not know how to show: kept, and removed only as a whole. */
        data object Unknown : Content
    }
}
