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

/**
 * [isFromLabel] is a chord row set into no lyric: the one a heading's label or a book's title was followed by on its line, which
 * no lyric is written under, or one of a song whose rows lost their columns ([ChordSheetRowColumns]). [origin]
 * is the index of the sheet's line it was read from among all the document's lines, in [ChordSheetPageLines]' order.
 * [isDetail] marks a line the caller knows to be one of the song's details ([ChordSheetDetailLines]).
 *
 * What the line says on its own, whatever stands around it, is read from it once, by whoever asks first. A copy is read
 * again, so a line is only copied where it changes.
 */
internal data class Rendered(
    val text: String,
    val positions: DoubleArray,
    val source: ChordSheet.Line,
    val isFromLabel: Boolean = false,
    /** Whether this is a chord row written above the lyric under it because its song's rows lost their columns. */
    val hasLostColumns: Boolean = false,
    val isMarginLabel: Boolean = false,
    val isHeaderPart: Boolean = false,
    val origin: Int? = null,
    val isDetail: Boolean = false,
    /** Whether its chords in brackets among the words are the page's own notation, and no text to be escaped. */
    val hasInlineChords: Boolean = false,
    /** Whether the line is its song's title, which nothing in its words then makes a detail: by the book it is from, or by its type on its page. */
    val isSongTitle: Boolean = false,
    /** How the book this line is from writes its songs, or null where its document is one song. */
    val writing: ChordSheetWriting? = null,
    /** Whether this is the row of the chords printed behind the lyric under it ([ChordSheetChordsBehind]), and so surely one. */
    val isBehindWords: Boolean = false,
    /** Where the chords over a row holding right-to-left text in reading order hang from. */
    val bidi: ChordSheetBidiAnchors? = null,
    /** Where the words among a row's chords stand that are none, from the first letter of each to its last ([ChordSheetLooseRows]). */
    val remarks: List<ClosedRange<Double>> = emptyList(),
) {
    /** Which of the readings below were read, and what each found: a `lazy` for each would hold more than the line does. */
    private var readings = 0
    private var readRow: ChordRow? = null
    private var readHeading: ChordSheetHeadings.Heading? = null
    private var readMetadata: Pair<String, String>? = null
    private var readSpelledRow: List<Pair<String?, String>>? = null
    private var readSmallLatinRow: List<Token>? = null
    private var readTail: ChordSheetChordsBehind.Tail? = null

    /** The row of chords the line is by its words and its type; null for any other line. */
    val row: ChordRow?
        get() {
            once(ROW) { readRow = ChordSheetChordWords.chordRow(this) }
            return readRow
        }

    /** The heading the line reads as, ambiguous or not. */
    val heading: ChordSheetHeadings.Heading?
        get() {
            once(HEADING) { readHeading = ChordSheetHeadings.parse(text) }
            return readHeading
        }

    /** Whether the line is a heading without the lines around it to tell. */
    val isHeading get() = heading?.isAmbiguous == false

    /** The field and value the line names, where it is one labelled value. */
    val metadata: Pair<String, String>?
        get() {
            once(METADATA) { readMetadata = if (isSongTitle) null else ChordSheetMetadata.metadata(text) }
            return readMetadata
        }

    /** The line as a row of names with their accidentals spelled out, or null where it is none. */
    val spelledRow: List<Pair<String?, String>>?
        get() {
            once(SPELLED_ROW) { readSpelledRow = ChordSheetSpellings.spelledRow(text) }
            return readSpelledRow
        }

    /** The line as a row of Latin names in small letters or with a flat in capitals, as they are written, or null where it is none. */
    val smallLatinRow: List<Token>?
        get() {
            once(SMALL_LATIN_ROW) { readSmallLatinRow = ChordSheetSpellings.smallLatinRow(text) }
            return readSmallLatinRow
        }

    /** The chords printed behind the line's words, where it may end in some. */
    val tail: ChordSheetChordsBehind.Tail?
        get() {
            once(TAIL) { readTail = ChordSheetChordsBehind.tail(this) }
            return readTail
        }

    private inline fun once(reading: Int, read: () -> Unit) {
        if (readings and reading != 0) return
        read()
        readings = readings or reading
    }

    private companion object {
        const val ROW = 1
        const val HEADING = 2
        const val METADATA = 4
        const val SPELLED_ROW = 8
        const val SMALL_LATIN_ROW = 16
        const val TAIL = 32
    }
}

/** The spaces before the line's first character. */
internal val Rendered.indent get() = text.length - text.trimStart().length

/** Where the line's first character is printed, in a plain text its column: the spaces typed before it are no part of the line's text. */
internal val Rendered.left get() = positions.getOrElse(indent) { 0.0 }

/** The glyphs of the line that leave ink on the page, which its spaces do not. */
internal val ChordSheet.Line.ink get() = spans.filter { it.text.isNotBlank() }

/** The stretch of this line from [start] until [end], each of its characters staying where it is printed. */
internal fun Rendered.slice(start: Int, end: Int = text.length) = copy(text = text.substring(start, end), positions = positions.copyOfRange(start, end))

/** This line without the characters at which [isDropped], those left staying where they are printed. */
internal inline fun Rendered.without(isDropped: (Int) -> Boolean): Rendered {
    val kept = text.indices.filterNot(isDropped)
    return copy(text = kept.map { text[it] }.joinToString(""), positions = DoubleArray(kept.size) { positions[kept[it]] }, bidi = null)
}

/**
 * This row with [words] on it instead of its own, each standing where the stretch of this one it was read from did
 * ([Token.index] to [Token.end]), its letters spread over that stretch's width, so that a measured row still meets the
 * syllables it was printed over; in text laid out in characters each keeps its column wherever the words before it leave
 * room for it.
 */
internal fun Rendered.rewritten(words: List<Token>): Rendered {
    val written = StringBuilder()
    val places = mutableListOf<Double>()
    fun add(char: Char, position: Double) {
        written.append(char)
        places += maxOf(position, places.lastOrNull() ?: position)
    }
    for (word in words) {
        val start = positions[word.index]
        val last = positions[word.end - 1]
        val after = positions.getOrNull(word.end) ?: (last + (last - start) / maxOf(1, word.end - word.index - 1) + 0.01)
        val column = if (written.isEmpty()) word.index else maxOf(word.index, written.length + 1)
        while (written.length < column) add(' ', positions.getOrNull(written.length) ?: start)
        word.text.forEachIndexed { index, char -> add(char, start + (after - start) * index / word.text.length) }
    }
    return copy(text = written.toString(), positions = places.toDoubleArray(), bidi = null)
}

/** A word of a row and where it starts; [end] is where it does, past any comma or slash [text] is without. */
internal data class Token(val text: String, val index: Int, val end: Int = index + text.length)

/**
 * A row of chords, and the playing note it may end in, `G   D   (let ring)`. The note is kept apart from the
 * tokens, which every rule that judges the row reads, and is written after the line rather than set as a chord.
 * [notes] are the ones printed before or between the chords, `(x) C D` or `G D (to v:) Em` (a songbook's `[*…]`
 * annotations), each one word to four in parentheses, set where they stand like the chords.
 */
internal class ChordRow(val tokens: List<Token>, val annotation: String?, val notes: List<Token>)
