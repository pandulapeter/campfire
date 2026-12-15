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

import com.pandulapeter.campfire.chordpro.language.isStrongRtl

/**
 * Where each character of a row that holds right-to-left text is drawn. Campfire's export writes such a row as one text
 * in its reading order, and the import puts another producer's glyphs, or a plain text's columns, into that order too
 * ([ChordSheet.Span.pieces] being its glyphs), which runs leftwards and, around a Latin word, rightwards again, so its
 * characters' positions no longer grow with their index: a chord is set on the character it hangs from as the export
 * hangs it, a right-to-left letter's chord ending at the letter's right edge and a left-to-right one's starting at its
 * left.
 */
internal class ChordSheetBidiAnchors private constructor(
    private val left: DoubleArray,
    private val right: DoubleArray,
    private val classes: IntArray,
) {
    /**
     * The lookup of the row's first [length] characters, to within [tolerance] of a chord's edge. In text laid out in
     * characters ([isCharacterColumns]) chords and lyrics share one advance, so a chord stands over what it hangs from to
     * within a fraction of a character ([COLUMN_SLACK] of an em): a chord over the spaces between two words is between
     * them, not on the end of the word right of it.
     */
    fun lookup(length: Int, tolerance: Double, isCharacterColumns: Boolean) = Lookup(
        length = length,
        slack = if (isCharacterColumns) tolerance * COLUMN_SLACK else tolerance,
        rounding = if (isCharacterColumns) 0.0 else ROUNDING,
    )

    /**
     * The characters of a row by where their edges are drawn, sorted once for all of its chords: a hostile row has a chord
     * at every letter, and looking each one's character up letter by letter would take hours.
     */
    inner class Lookup internal constructor(private val length: Int, private val slack: Double, private val rounding: Double) {
        private val drawn = (0 until minOf(length, classes.size)).filterNot { left[it].isNaN() }
        private val rowStart = drawn.minOfOrNull { left[it] }
        private val rightmost = drawn.maxByOrNull { right[it] }?.takeIf { classes[it] == RIGHT_TO_LEFT }
        private val letterRights = edges(right, RIGHT_TO_LEFT)
        private val letterLefts = edges(left, LEFT_TO_RIGHT)
        private val spaceRights = edges(right, NEUTRAL)
        private val spaceLefts = edges(left, NEUTRAL)

        private fun edges(places: DoubleArray, kind: Int) = ChordSheetEdges(places, drawn.filter { classes[it] == kind })

        /**
         * The character a chord whose left edge is at [chordStart] and whose right edge is at [chordEnd] hangs from, the
         * row's length (its end) for a chord right after its last one, which in a right-to-left row ends where its
         * characters start on the left, and one more for one further left, over the spaces and padding the export draws
         * past the end, which is sung after the line and a space. A chord past the right end of a row starting with a
         * right-to-left letter hangs from that letter. Null where no character is within the tolerance. A
         * chord's right edge is allowed a point more ([ROUNDING]) for a PDF of 5.2 or older.
         * A space is taken only where no letter is: a chord hanging leftwards from a word's first letter often ends right
         * where a space after the word starts.
         */
        fun indexOf(chordStart: Double, chordEnd: Double): Int? {
            val nearest = nearest(letterRights, letterLefts, chordStart, chordEnd) ?: nearest(spaceRights, spaceLefts, chordStart, chordEnd)
            if (nearest == null && rightmost != null && chordEnd > right[rightmost]) return rightmost
            if (nearest == null && rowStart != null && chordEnd <= rowStart + slack + rounding) {
                return if (rowStart - chordEnd <= slack + rounding) length else length + 1
            }
            return nearest
        }

        private fun nearest(rights: ChordSheetEdges, lefts: ChordSheetEdges, chordStart: Double, chordEnd: Double) =
            listOfNotNull(rights.nearest(chordEnd, slack + rounding), lefts.nearest(chordStart, slack))
                .minWithOrNull(compareBy({ it.distance }, { it.index }))?.index
    }

    /** The characters of a row, a span at a time, in the order the converter renders them. */
    class Builder {
        private val left = mutableListOf<Double>()
        private val right = mutableListOf<Double>()
        private val classes = mutableListOf<Int>()
        private var isReordered = false
        private var isLost = false

        /** A space the converter puts between two spans, which no chord hangs from. */
        fun gap() {
            left += Double.NaN
            right += Double.NaN
            classes += NEUTRAL
        }

        /**
         * The characters of [span] as the converter renders them: [keep] turns each, between the characters before and
         * after it in the span's text (or its pieces' texts in order, which spell it), into what it renders, nothing for
         * padding, so that a joiner is judged by the neighbours the whole span's cleaning saw; [rendered] is the text that
         * came of them, which no longer maps onto them where it is not as long. A span with no pieces is placed as the
         * converter places it, [width] a character.
         */
        fun span(span: ChordSheet.Span, keep: (character: Char, before: Char?, after: Char?) -> String, rendered: String, width: Double) {
            var count = 0
            val characters = if (span.pieces.isEmpty()) span.text else span.pieces.joinToString("") { it.text }
            var index = 0
            fun add(character: Char, start: Double, end: Double) {
                repeat(keep(character, characters.getOrNull(index - 1), characters.getOrNull(index + 1)).length) {
                    left += start
                    right += end
                    classes += classOf(character)
                    count++
                }
                index++
            }
            if (span.pieces.isEmpty()) {
                span.text.forEach { character -> (span.start + count * width).let { add(character, it, it + width) } }
            } else {
                span.pieces.forEach { piece -> piece.text.forEach { add(it, piece.start, piece.end) } }
                // A row of no right-to-left letter is drawn out of its order too where a right-to-left paragraph lays it
                // out (`2 2 tonight` in a Hebrew song, its number at the right).
                val isOutOfOrder = span.pieces.zipWithNext().any { (before, after) -> after.start < before.start - OUT_OF_ORDER }
                if (isOutOfOrder || span.text.any { isStrongRtl(it.code) }) isReordered = true
            }
            if (count != rendered.length) isLost = true
        }

        /**
         * The row's anchors, or null for a row with no right-to-left text or glyphs out of order written in its order,
         * read by its positions.
         */
        fun build() = if (isReordered && !isLost) {
            ChordSheetBidiAnchors(left.toDoubleArray(), right.toDoubleArray(), classes.toIntArray())
        } else {
            null
        }
    }

    internal companion object {
        /**
         * Where each character of [rendered], what [span] renders as, starts where the span is written in reading order
         * over its glyphs ([ChordSheet.Span.pieces]), so that a chord row or a lyric so written is placed by them; null
         * where the span has no pieces or they no longer map onto what it renders.
         */
        fun starts(span: ChordSheet.Span, rendered: String): DoubleArray? {
            if (span.pieces.isEmpty() || span.pieces.sumOf { it.text.length } != rendered.length) return null
            val starts = DoubleArray(rendered.length)
            var index = 0
            span.pieces.forEach { piece ->
                val width = (piece.end - piece.start) / piece.text.length.coerceAtLeast(1)
                repeat(piece.text.length) { starts[index++] = piece.start + it * width }
            }
            return starts
        }

        /**
         * Which edge a chord on [character] may hang from: a right-to-left letter's right, a left-to-right one's left
         * (a digit's too), and either for a space, which takes the direction of what is around it. A combining mark (a
         * Hebrew point, an Arabic vowel) is none: it belongs to the letter before it, and a PDF often draws it within the
         * next letter's glyph, sharing that letter's edges, where a chord taking it would split a letter from its marks.
         */
        private fun classOf(character: Char) = when {
            character.category.let { it == CharCategory.NON_SPACING_MARK || it == CharCategory.ENCLOSING_MARK || it == CharCategory.COMBINING_SPACING_MARK } -> MARK
            isStrongRtl(character.code) -> RIGHT_TO_LEFT
            character.isLetterOrDigit() -> LEFT_TO_RIGHT
            else -> NEUTRAL
        }

        /** How far, in the sheet's units, a glyph may start left of the one before it and still follow it. */
        private const val OUT_OF_ORDER = 0.01

        /**
         * How far short of its edge a chord hanging leftwards may end: an export of 5.2 or older set it by its width
         * rounded up to a whole point, leaving its glyphs up to a point short, where the export now sets it by the
         * advance it is drawn with and ends it on the edge.
         */
        private const val ROUNDING = 1.0

        /** How far, in ems, a chord's edge may miss its character's in text laid out in characters: rounding, not a column. */
        private const val COLUMN_SLACK = 0.25

        private const val NEUTRAL = 0
        private const val LEFT_TO_RIGHT = 1
        private const val RIGHT_TO_LEFT = 2
        private const val MARK = 3
    }
}
