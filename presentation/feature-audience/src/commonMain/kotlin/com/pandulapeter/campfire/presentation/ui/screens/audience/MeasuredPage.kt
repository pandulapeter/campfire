/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.audience

/**
 * A page of the audience screen measured once, whatever size it ends up at: every width in it is a multiple of the page's
 * text size. Finding that size is then arithmetic (`fitAudiencePage`), where laying the text out again at each size tried
 * would hold up the performer's page, which is drawn by the same thread on most platforms.
 */
internal class MeasuredPage(val sections: List<MeasuredSection>) {

    /** @param heading The section's first row, null for a stanza that goes on under the heading before it. */
    class MeasuredSection(val heading: MeasuredLine?, val lines: List<MeasuredLine>)

    /** @param isRightToLeft How the line as a whole is read, and so every row of it, one of another direction's words too. */
    class MeasuredLine(val style: AudienceRowStyle, val words: List<MeasuredWord>, val isRightToLeft: Boolean = false)

    /**
     * What a line is never broken within, usually a word: the characters from [start] to [end] (exclusive) of its text.
     *
     * @param width The text's own.
     * @param space What follows it on the same row, wider than a blank where the chords over it need the room.
     * @param parting How much of [space] is there for those chords alone, over a blank's own width.
     * @param overhang How far its last chord reaches past it, over the words after it or out of the row.
     * @param endsPhrase Whether it ends in punctuation, after which a line is broken best.
     */
    class MeasuredWord(
        val start: Int,
        val end: Int,
        val width: Float,
        val space: Float = 0f,
        val parting: Float = 0f,
        val overhang: Float = 0f,
        val hasChord: Boolean = false,
        val endsPhrase: Boolean = false,
    )
}
