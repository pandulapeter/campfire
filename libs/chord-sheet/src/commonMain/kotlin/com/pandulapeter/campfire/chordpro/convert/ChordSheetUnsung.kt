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

/** The lines printed under a row of chords that no chord is set into, since nothing of them is sung. */
internal object ChordSheetUnsung {

    /**
     * Whether a row of chords is set over [line]: not over a rule or a chart drawn in signs (`||1|2| |||1||`), nor over a
     * direction, nor over words with chords among them already.
     */
    fun holdsChordsOver(line: Rendered) = !isDrawing(line.text) && !isDirection(line.text.trim()) && !ChordSheetConverter.showsInlineChords(line)

    /** Whether [text] is a rule, a chart, or a string of a tab: a tab's signs alone, or more dashes than anything and no word. */
    private fun isDrawing(text: String): Boolean {
        val printed = text.count { !it.isWhitespace() }
        return printed >= 6 && ("------" in text && !word.containsMatchIn(text) && text.count { it == '-' } * 2 > printed ||
            '|' in text && text.all { it.isWhitespace() || it in "-|" || it in '0'..'9' })
    }

    /**
     * Whether [text] says how to play the row over it: no chord (`N.C.`), a meter, a verse's number, a count, or a remark in
     * parentheses that opens with one (`(4 times)`). Any other words in parentheses may be an echo, which is sung.
     */
    private fun isDirection(text: String) = noChord.matches(text) || meter.matches(text) || ChordSheetVerseNumbers.isAlone(text) ||
        ChordSheetHeadings.isCount(text) || text.startsWith('(') && text.indexOf(')') == text.lastIndex && ChordSheetHeadings.opensWithCount(text.drop(1))

    private val word = Regex("\\p{L}{2}")
    private val noChord = Regex("\\(?N\\. ?C\\.?\\)?|NC")
    private val meter = Regex("\\(?[0-9]{1,2}/[0-9]{1,2}\\)?")
}
