/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.MultiParagraph
import androidx.compose.ui.text.MultiParagraphIntrinsics
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.TextLayoutInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.resolveDefaults
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.pandulapeter.campfire.chordpro.language.isStrongRtl
import com.pandulapeter.campfire.presentation.ui.songLayout.CONTINUATION_INDENT
import kotlin.math.abs
import kotlin.math.ceil

/**
 * The words of a line with chords, [text], laid out at any width with room for chords over those of its rows alone that hold
 * one of the chords at [chordPositions], as the PDF prints them: an empty chord row over the others reads as a blank line.
 * [style] is that of a row with chords, [chordlessStyleOf] what sets another apart, by its characters and whether a row with
 * chords is over it in the line.
 *
 * Line heights are a paragraph's, so the line is laid out once to learn its rows, and where some have no chord again with
 * each a paragraph of its own. None holds two rows: off Android the room of a row set in by itself (`firstLine`) is taken
 * for the whole width where the text is padded, so the words would be broken elsewhere. A line that mixes
 * directions keeps every chord row: a row apart from the others would order its words by what is left in it. So does one
 * with a word wider than its column, where a part of the word cut off as a row may not fit there on its own. The rows of
 * the pictures at [hangingPositions], which reach below their words, and the ones under them keep theirs.
 *
 * All of it is laid out anew once a font the words were shaped with has changed ([hasStaleFonts]), as Compose lays out its own
 * texts again: Android's emoji, or a font the web downloads, may arrive after the line was first laid out. Both the uncut words
 * and the layout handed out are asked, at every layout, so that one read while measuring is measured again then: on the web
 * each hears of a font by itself, and the uncut words no longer once they are laid out.
 */
internal class ChordedRows(
    private val text: AnnotatedString,
    private val chordPositions: List<Int>,
    private val hangingPositions: List<Int>,
    private val style: TextStyle,
    private val chordlessStyleOf: (characters: IntRange, followsChords: Boolean) -> ParagraphStyle,
    private val density: Density,
    private val layoutDirection: LayoutDirection,
    private val fontFamilyResolver: FontFamily.Resolver,
    private val localeList: LocaleList,
    private val hasStaleFonts: (MultiParagraphIntrinsics) -> Boolean = { it.hasStaleResolvedFonts },
) {
    private var lastUncut = intrinsicsOf(text)
    private var last: TextLayoutResult? = null

    /** A number reads from the left in a line read from the right. */
    private val mixesDirections = if (style.textDirection == TextDirection.Rtl) {
        text.any { it.isDigit() || it == '\u200E' || it.isLetter() && !isStrongRtl(it.code) }
    } else {
        text.any { isStrongRtl(it.code) }
    }

    private val uncut: MultiParagraphIntrinsics
        get() {
            if (hasStaleFonts(lastUncut) || last?.hasStaleFonts() == true) {
                lastUncut = intrinsicsOf(text)
                last = null
            }
            return lastUncut
        }

    val minWidth get() = ceil(uncut.minIntrinsicWidth).toInt()

    val maxWidth get() = ceil(uncut.maxIntrinsicWidth).toInt()

    /** The line in a column [width] wide. */
    fun layoutAt(width: Int): TextLayoutResult {
        val uncut = uncut
        last?.takeIf { it.size.width == width }?.let { return it }
        return laidOut(uncut, width).also {
            last = it
            // Not stale yet, but read, for a font arriving later to have the line measured again.
            val _ = it.hasStaleFonts()
        }
    }

    private fun TextLayoutResult.hasStaleFonts() = hasStaleFonts(multiParagraph.intrinsics)

    private fun laidOut(uncut: MultiParagraphIntrinsics, width: Int): TextLayoutResult {
        val layout = layoutOf(uncut, width)
        if (mixesDirections) return layout
        val chordedRows = layout.rowsHolding(chordPositions) + layout.rowsHolding(hangingPositions).flatMap { listOf(it, minOf(it + 1, layout.lineCount - 1)) }
        if (chordedRows.size == layout.lineCount) return layout
        val firstChordedRow = chordedRows.min()
        val paragraphs = List(layout.lineCount) { row ->
            val characters = layout.getLineStart(row) until layout.getLineEnd(row)
            val paragraph = if (row in chordedRows) ParagraphStyle() else chordlessStyleOf(characters, row > firstChordedRow)
            AnnotatedString.Range(paragraph.copy(textIndent = TextIndent(firstLine = if (row == 0) 0.sp else CONTINUATION_INDENT.em)), characters.first, characters.last + 1)
        }
        return layoutOf(intrinsicsOf(AnnotatedString(text = text.text, spanStyles = text.spanStyles, paragraphStyles = paragraphs)), width)
            .takeIf { it.startsRowsWhere(layout) } ?: layout
    }

    private fun TextLayoutResult.startsRowsWhere(other: TextLayoutResult) = lineCount == other.lineCount && (0 until lineCount).all { row ->
        val (start, otherStart) = listOf(this, other).map { it.getHorizontalPosition(it.getLineStart(row), usePrimaryDirection = true) }
        abs(start - otherStart) <= 1f
    }

    private fun intrinsicsOf(text: AnnotatedString) = MultiParagraphIntrinsics(
        annotatedString = text,
        style = resolveDefaults(style, layoutDirection),
        placeholders = emptyList(),
        density = density,
        fontFamilyResolver = fontFamilyResolver,
        softWrap = true,
        defaultLocaleList = localeList,
    )

    private fun layoutOf(intrinsics: MultiParagraphIntrinsics, width: Int): TextLayoutResult {
        // A song pasted without its line breaks is wider unwrapped than constraints can say.
        val constraints = Constraints.fitPrioritizingWidth(minWidth = 0, maxWidth = width, minHeight = 0, maxHeight = Constraints.Infinity)
        val paragraphs = MultiParagraph(intrinsics = intrinsics, constraints = constraints)
        return TextLayoutResult(
            layoutInput = TextLayoutInput(
                text = intrinsics.annotatedString,
                style = style,
                placeholders = emptyList(),
                maxLines = Int.MAX_VALUE,
                softWrap = true,
                overflow = TextOverflow.Clip,
                density = density,
                layoutDirection = layoutDirection,
                fontFamilyResolver = fontFamilyResolver,
                constraints = constraints,
                defaultLocaleList = localeList,
            ),
            multiParagraph = paragraphs,
            size = IntSize(width, ceil(paragraphs.height).toInt()),
        )
    }
}

/** Whether [row] of a line [ChordedRows] laid out has room for the chords at [positions] over it. */
internal fun TextLayoutResult.hasChordRow(row: Int, positions: List<Int>) = layoutInput.text.paragraphStyles.isEmpty() || row in rowsHolding(positions)

/** The rows the chords at [positions] stand over. */
internal fun TextLayoutResult.rowsHolding(positions: List<Int>): Set<Int> = positions.mapTo(HashSet()) { getLineForOffset(it.coerceIn(0, layoutInput.text.length)) }
