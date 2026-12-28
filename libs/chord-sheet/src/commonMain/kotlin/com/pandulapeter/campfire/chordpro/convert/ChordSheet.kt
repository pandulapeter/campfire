/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

import com.pandulapeter.campfire.chordpro.language.WritingDirection

/**
 * Positioned text in arbitrary, consistent units. No document format crosses this boundary.
 *
 * @property direction The side a plain text's columns were said to be counted from ([ofPlainText]); null where only its
 *   letters tell, and for any other sheet.
 */
public data class ChordSheet(val pages: List<Page>, val originalText: String? = null, val direction: WritingDirection? = null) {
    /** @property isUnread Whether some or all of what the document has on this page could not be read; [lines] are what could. */
    public data class Page(val lines: List<Line>, val isUnread: Boolean = false)

    /**
     * @property baseline Where the line's text sits on its page, in the page's units and growing downwards, which tells
     *   rows of one printed line from lines printed one under another; null where the source has no such position (a
     *   Word document, plain text).
     * @property column The column of its page the line was set in, numbered from 0 in reading order: each column has
     *   edges of its own. Null where the source has no columns (a Word document, plain text) and for a line crossing the
     *   gutter between two (a heading over both), which belongs to neither.
     */
    public data class Line(val spans: List<Span>, val isHeading: Boolean = false, val baseline: Double? = null, val column: Int? = null)

    /**
     * @property pieces What a span written in its reading order over text drawn otherwise is made of (a PDF's
     *   `ActualText`), in that order, each where it is drawn, so that its characters can still be found on the page.
     *   Empty for a span that is what it shows.
     */
    public data class Span(
        val text: String,
        val start: Double,
        val end: Double,
        val size: Double = 1.0,
        val isBold: Boolean = false,
        val isMonospace: Boolean = false,
        val isRaised: Boolean = false,
        val isItalic: Boolean = false,
        val pieces: List<Span> = emptyList(),
    )

    public companion object {
        /**
         * [text] laid out in character columns, as a monospace display shows it; one whose letters mostly read from the
         * right as a right-to-left display shows it ([ChordSheetPlainText]). [direction] is the side the display it was
         * read from counts its columns from, where that is known, whatever its letters say.
         *
         * @throws ChordSheetTooLargeException where the text is longer than [ChordSheetLimits] allows.
         */
        public fun ofPlainText(text: String, direction: WritingDirection? = null): ChordSheet {
            ChordSheetLimits.requireFits(text)
            return ChordSheet(
                pages = listOf(Page(ChordSheetPlainText.lines(text, direction))),
                originalText = text,
                direction = direction,
            )
        }
    }
}
