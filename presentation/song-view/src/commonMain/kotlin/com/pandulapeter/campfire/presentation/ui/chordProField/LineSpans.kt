/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProField

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.chordpro.edit.ChordProHighlighter

/**
 * The styles of the line from [start] to [end] (exclusive) of [text], in [styles], as ranges of the
 * line itself: its [tokens], then the [problems], the matches of the editor's search ([search]), and what an input
 * method is [composing], each later one drawn over the ones before. The tokens and the matches are sorted by where they
 * start, so only those around the line are read: a line costs the same in the longest song as in the shortest.
 *
 * The tokens are found line by line ([ChordProHighlighter.highlight]), so a line's are those from the first one starting
 * in it. The problems and matches are of the text as it was last read, which a keystroke may have shortened since, so
 * those past its end are left out.
 *
 * On a line of Arabic letters a token the field lays out plain ([FieldFontStyles]) is drawn without its weight and slant
 * too: Skia shapes such a line's spaces and brackets with its letters, and a bold chord splitting that run would move
 * them from where the field has them. Laid out bold in the field instead, the chords of a long Arabic or Persian song
 * cost Android most of a second a letter.
 */
internal fun lineSpans(
    start: Int,
    end: Int,
    text: CharSequence,
    tokens: List<ChordProHighlighter.Token>,
    problems: List<FieldProblem>,
    search: SearchHighlights?,
    composing: TextRange?,
    styles: ChordProFieldStyles,
): List<AnnotatedString.Range<SpanStyle>> {
    val spans = ArrayList<AnnotatedString.Range<SpanStyle>>()
    fun add(style: SpanStyle, from: Int, to: Int) {
        if (from < end && to > start && from < to) spans += AnnotatedString.Range(style, maxOf(from, start) - start, minOf(to, end) - start)
    }
    val textLength = text.length
    val isArabicLine = (start until end).any { text[it].isArabic() }
    var index = firstIndex(tokens.size) { tokens[it].start >= start }
    while (index < tokens.size && tokens[index].start < end) {
        val token = tokens[index++]
        val style = styles.of(token.type)
        val isPlainInField = isArabicLine && isEvenlyWide(text, token.start, minOf(token.end, textLength))
        add(if (isPlainInField) style.copy(fontWeight = null, fontStyle = null) else style, token.start, token.end)
    }
    // Few enough to read whole, and one may reach over several lines.
    problems.forEach { (range) ->
        if (range.first >= end) return@forEach
        if (range.last < textLength) add(styles.invalid, range.first, range.last + 1)
    }
    if (search != null) {
        var match = firstIndex(search.matchStarts.size) { search.matchStarts[it] + search.length > start }
        while (match < search.matchStarts.size && search.matchStarts[match] < end) {
            val matchStart = search.matchStarts[match]
            if (matchStart + search.length <= textLength) {
                add(if (match == search.currentIndex) styles.currentSearchMatch else styles.searchMatch, matchStart, matchStart + search.length)
            }
            match++
        }
    }
    if (composing != null) add(styles.composition, composing.min, composing.max)
    return spans
}

/** Whether this is a letter of the Arabic script, Persian's and Urdu's too, or of a script joined like it. */
internal fun Char.isArabic() = this in '\u0600'..'\u08FF' || this in '\uFB50'..'\uFDFF' || this in '\uFE70'..'\uFEFF'

/** The first of [size] indices for which [isAtOrAfter] holds, it holding for every index after one it holds for. */
private inline fun firstIndex(size: Int, isAtOrAfter: (Int) -> Boolean): Int {
    var low = 0
    var high = size
    while (low < high) {
        val middle = (low + high) ushr 1
        if (isAtOrAfter(middle)) high = middle else low = middle + 1
    }
    return low
}
