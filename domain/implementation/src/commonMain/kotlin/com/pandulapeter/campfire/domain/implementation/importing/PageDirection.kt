/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.importing

import com.pandulapeter.campfire.chordpro.convert.ChordSheetConverter
import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.data.model.importing.PageLineMarks
import com.pandulapeter.campfire.domain.api.importing.pageLineDirectionsOf
import com.pandulapeter.campfire.domain.api.importing.pageTextLinesOf

/** The side a page counts its song's columns from, by the marks its read left on the lines. */
internal object PageDirection {

    /** The side the whole page [text] is read from by its [marks], as [of] settles it. */
    fun of(text: String, marks: List<PageLineMarks?>?): WritingDirection? =
        if (marks == null) null else of(pageTextLinesOf(text, marks).map { it.text }, pageLineDirectionsOf(text, marks))

    /**
     * The side most of the chord rows of [lines] are marked with in [directions] (line for line), and most of the lyrics
     * right under one; null, for the letters to tell, where neither says or the two contradict each other: rows without a
     * lyric (an intro, a solo) may be set the other way. Only these lines are read by their columns: a menu or a comment of
     * the page's, in its own direction, says nothing of the song's.
     */
    fun of(lines: List<String>, directions: List<WritingDirection?>): WritingDirection? {
        val isRow = lines.map { ChordSheetConverter.isChordLine(it.replace('\u00a0', ' ')) }
        val ofRows = mostOf(lines.indices.filter { isRow[it] }.mapNotNull(directions::getOrNull))
        val ofLyrics = mostOf(lines.indices.filter { !isRow[it] && it > 0 && isRow[it - 1] && lines[it].isNotBlank() }.mapNotNull(directions::getOrNull))
        return if (ofRows == null || ofLyrics == null || ofRows == ofLyrics) ofRows ?: ofLyrics else null
    }

    /** The side more than half of [votes] are for, null for none. */
    private fun mostOf(votes: List<WritingDirection>): WritingDirection? {
        val fromTheRight = votes.count { it == WritingDirection.RIGHT_TO_LEFT }
        val fromTheLeft = votes.size - fromTheRight
        return when {
            fromTheRight > fromTheLeft -> WritingDirection.RIGHT_TO_LEFT
            fromTheLeft > fromTheRight -> WritingDirection.LEFT_TO_RIGHT
            else -> null
        }
    }
}
