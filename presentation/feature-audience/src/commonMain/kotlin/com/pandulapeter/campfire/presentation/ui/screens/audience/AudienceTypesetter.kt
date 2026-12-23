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

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.pandulapeter.campfire.presentation.ui.audience.AudienceFrame
import kotlin.math.abs
import kotlin.math.max

/**
 * Measures and sets the text of the audience screen, in pixels: [textMeasurer]'s density is 1, so that an `sp` is one of
 * them, whatever the screen's density and the reader's own text size are. Those are about a screen held in the hand.
 *
 * A page is many small pieces of work, and the `breathe` given with one is called between them, for whatever else the thread
 * has to do.
 */
internal class AudienceTypesetter(
    private val textMeasurer: TextMeasurer,
    private val fontFamily: FontFamily?,
    val colors: AudienceColors,
) {

    /** Measures [text] once, each width as a multiple of the text size of a page. */
    suspend fun measure(text: AudiencePageText, breathe: suspend () -> Unit) = MeasuredPage(
        text.sections.map { section ->
            MeasuredPage.MeasuredSection(
                heading = section.heading?.let { measure(it, text.isRightToLeft) },
                lines = section.lines.map { line ->
                    breathe()
                    measure(line, text.isRightToLeft)
                },
            )
        },
    )

    private fun measure(line: AudiencePageText.Line, isRightToLeft: Boolean): MeasuredPage.MeasuredLine {
        val layout = layOut(AnnotatedString(line.text, line.formatting.map { it.toRange() }), line.style, REFERENCE_SIZE, if (isRightToLeft) TextDirection.ContentOrRtl else TextDirection.ContentOrLtr)
        val runs = unbreakableRunsOf(line.text)
        // Each run's chords, one over a blank with the word before it, as (how far into the run it begins, its width).
        val chords = List(runs.size) { mutableListOf<Pair<Float, Float>>() }
        line.chords.forEach { chord ->
            val position = chord.position.coerceIn(0, line.text.length)
            val run = runs.indexOfLast { it.first <= position }.coerceAtLeast(0)
            val left = abs(layout.getHorizontalPosition(position.coerceAtMost(runs[run].last + 1), true) - layout.getHorizontalPosition(runs[run].first, true))
            chords[run] += left / REFERENCE_SIZE to chordLayout(chord.name, REFERENCE_SIZE).size.width / REFERENCE_SIZE
        }
        val widths = runs.mapIndexed { index, run ->
            val width = layout.getPathForRange(run.first, run.last + 1).getBounds().width / REFERENCE_SIZE
            // A word read against its line has its chords reach past its other end, where the line's next word gives them no
            // room: the word itself is counted as wide as they are, so that they stay in the row wherever it is cut.
            val isAgainstLine = layout.getBidiRunDirection(run.first) != layout.getParagraphDirection(0)
            if (!isAgainstLine || chords[index].isEmpty()) return@mapIndexed width
            val reach = chords[index].maxOf { (left, chordWidth) -> left + chordWidth }
            chords[index].indices.forEach { chords[index][it] = chords[index][it].copy(first = 0f) }
            max(width, reach)
        }
        val blank = layOut(AnnotatedString("n n"), line.style, REFERENCE_SIZE, TextDirection.Ltr).size.width - layOut(AnnotatedString("nn"), line.style, REFERENCE_SIZE, TextDirection.Ltr).size.width
        val spaces = runs.indices.map { index ->
            if (index < runs.lastIndex && runs[index + 1].first > runs[index].last + 1) blank / REFERENCE_SIZE else 0f
        }.toMutableList()
        val partings = FloatArray(runs.size)
        val overhangs = FloatArray(runs.size)
        var x = 0f
        var chordEnd = Float.NEGATIVE_INFINITY
        runs.indices.forEach { index ->
            chords[index].forEachIndexed { chordIndex, (left, width) ->
                val missing = chordEnd + AudienceChordStyle.GAP - (x + left)
                // The blank before the word is where the words are parted for the chords over them; within one, or
                // between two with none, the chord moves on alone.
                val isParted = missing > 0f && chordIndex == 0 && index > 0 && spaces[index - 1] > 0f
                if (isParted) {
                    spaces[index - 1] += missing
                    partings[index - 1] = missing
                    x += missing
                }
                chordEnd = max(x + left, if (isParted) x + left else chordEnd + AudienceChordStyle.GAP) + width
            }
            overhangs[index] = if (chords[index].isEmpty()) 0f else max(0f, chordEnd - (x + widths[index]))
            x += widths[index] + spaces[index]
        }
        return MeasuredPage.MeasuredLine(
            style = line.style,
            isRightToLeft = layout.getParagraphDirection(0) == ResolvedTextDirection.Rtl,
            words = runs.mapIndexed { index, run ->
                MeasuredPage.MeasuredWord(
                    start = run.first,
                    end = run.last + 1,
                    width = widths[index],
                    space = spaces[index],
                    parting = partings[index],
                    overhang = overhangs[index],
                    hasChord = chords[index].isNotEmpty(),
                    endsPhrase = line.text.endsPhrase(run),
                )
            },
        )
    }

    /** Sets [text] as [layout] has it. */
    suspend fun set(text: AudiencePageText, measured: MeasuredPage, layout: AudienceLayout, breathe: suspend () -> Unit) = PreparedAudiencePage(
        textSize = layout.size,
        width = layout.width * layout.size,
        height = layout.height * layout.size,
        texts = setRows(text, measured, layout, breathe).flatMap { it.second },
    )

    /** Every row of [layout] with its texts. */
    suspend fun setRows(
        text: AudiencePageText,
        measured: MeasuredPage,
        layout: AudienceLayout,
        breathe: suspend () -> Unit,
    ): List<Pair<AudienceLayout.Row, List<PreparedAudiencePage.PlacedText>>> {
        val rows = mutableListOf<Pair<AudienceLayout.Row, List<PreparedAudiencePage.PlacedText>>>()
        layout.columns.forEach { column ->
            column.rows.forEach { row ->
                breathe()
                val section = text.sections[row.section]
                val line = if (row.line == null) section.heading else section.lines[row.line]
                val measuredLine = if (row.line == null) measured.sections[row.section].heading else measured.sections[row.section].lines[row.line]
                if (line != null && measuredLine != null) {
                    val rowLeft = when {
                        text.isTitleCard -> (layout.width - row.width) / 2
                        text.isRightToLeft -> layout.width - column.left - row.left - row.width
                        else -> column.left + row.left
                    }
                    rows += row to set(line, measuredLine, row, layout.size, rowLeft * layout.size, text.isRightToLeft)
                }
            }
        }
        return rows
    }

    private fun set(
        line: AudiencePageText.Line,
        measured: MeasuredPage.MeasuredLine,
        row: AudienceLayout.Row,
        size: Float,
        left: Float,
        isRightToLeft: Boolean,
    ): List<PreparedAudiencePage.PlacedText> {
        val words = row.words.map { measured.words[it] }
        val start = words.first().start
        val end = words.last().end
        val rowText = buildAnnotatedString {
            append(line.text.substring(start, end))
            line.formatting.forEach { formatting ->
                val first = (formatting.start - start).coerceIn(0, end - start)
                val last = (formatting.end - start).coerceIn(0, end - start)
                if (first < last) addStyle(formatting.style.toSpanStyle(), first, last)
            }
            // The words parted for their chords stay one run of text, so that a script that joins its letters or runs
            // from the right is still set by the text engine, as a whole.
            words.dropLast(1).forEach { word ->
                if (word.parting > 0f) addStyle(SpanStyle(letterSpacing = (word.parting / line.style.scale).em), word.end - start, word.end - start + 1)
            }
        }
        val layout = layOut(rowText, line.style, size, if (measured.isRightToLeft) TextDirection.Rtl else TextDirection.Ltr)
        // A row read from the right ends at its column's side, which its text as it is set now reaches exactly.
        val textLeft = if (isRightToLeft) left + row.width * size - layout.size.width else left
        val chordHeight = if (row.hasChords) AudienceChordStyle.HEIGHT * size else 0f
        val rowTop = row.top * size
        val chords = mutableListOf<PreparedAudiencePage.PlacedText>()
        if (row.hasChords) {
            val isRowReadLeft = measured.isRightToLeft
            line.chords.filter { chord -> measured.words.indexOfLast { it.start <= chord.position }.coerceAtLeast(0) in row.words }.forEach { chord ->
                val position = (chord.position - start).coerceIn(0, rowText.length)
                val chordLayout = chordLayout(chord.name, size)
                val width = chordLayout.size.width.toFloat()
                val x = textLeft + layout.getHorizontalPosition(position, true)
                val runsLeft = layout.getBidiRunDirection(position.coerceAtMost(rowText.length - 1)) == ResolvedTextDirection.Rtl
                val gap = AudienceChordStyle.GAP * size
                val natural = if (runsLeft) x - width else x
                // Nearly touching chords move apart in the direction the words under them are read in. In a line of both
                // directions that can lead out of the row, whose own direction is where the room was made for them.
                val chordLeft = chords.besideOthers(natural, width, gap, movesLeft = runsLeft)
                    .takeIf { runsLeft == isRowReadLeft || it >= textLeft && it + width <= textLeft + layout.size.width }
                    ?: chords.besideOthers(natural, width, gap, movesLeft = isRowReadLeft)
                chords += PreparedAudiencePage.PlacedText(chordLayout, chordLeft, rowTop + (chordHeight - chordLayout.size.height) / 2 + CHORD_DROP * size)
            }
        }
        val texts = chords + PreparedAudiencePage.PlacedText(layout, textLeft, rowTop + chordHeight + (line.style.height * size - layout.size.height) / 2)
        // Words read against the page's direction have their chords reach past the edge the row stands at, where there is no
        // room for them: it is on the row's other side, so the row moves there with its chords.
        val shift = if (isRightToLeft) {
            (left + row.width * size - texts.maxOf { it.left + it.layout.size.width }).coerceAtMost(0f)
        } else {
            (left - texts.minOf { it.left }).coerceAtLeast(0f)
        }
        return if (shift == 0f) texts else texts.map { PreparedAudiencePage.PlacedText(it.layout, it.left + shift, it.top) }
    }

    /** The nearest place to [left] for a chord [width] wide, a [gap] clear of these, moved past every one of them in its way. */
    private fun List<PreparedAudiencePage.PlacedText>.besideOthers(left: Float, width: Float, gap: Float, movesLeft: Boolean): Float {
        var x = left
        while (true) {
            val touched = firstOrNull { x + ROUNDING < it.left + it.layout.size.width + gap && it.left + ROUNDING < x + width + gap } ?: return x
            x = if (movesLeft) touched.left - gap - width else touched.left + touched.layout.size.width + gap
        }
    }

    /** The name of the song over its first page, in one line of [width], cut short rather than broken. */
    fun setTitle(title: String, artist: String, size: Float, width: Float): TextLayoutResult = textMeasurer.measure(
        text = buildAnnotatedString {
            append(title)
            if (artist.isNotBlank()) {
                if (title.isNotBlank()) append("   ")
                pushStyle(SpanStyle(fontWeight = FontWeight.Normal))
                append(artist)
                pop()
            }
        },
        style = TextStyle(color = colors.dim, fontSize = size.sp, fontFamily = fontFamily, fontWeight = FontWeight.Medium, textDirection = TextDirection.Content),
        overflow = TextOverflow.Ellipsis,
        maxLines = 1,
        constraints = Constraints(maxWidth = width.toInt().coerceAtLeast(1)),
    )

    private fun chordLayout(name: String, size: Float) = textMeasurer.measure(
        text = name,
        style = TextStyle(
            color = colors.accent,
            fontSize = (size * AudienceChordStyle.SCALE).sp,
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            textDirection = TextDirection.Ltr,
        ),
        softWrap = false,
        maxLines = 1,
    )

    private fun layOut(text: AnnotatedString, style: AudienceRowStyle, size: Float, direction: TextDirection) = textMeasurer.measure(
        text = text,
        style = TextStyle(
            color = when (style) {
                AudienceRowStyle.LYRICS, AudienceRowStyle.TITLE -> colors.words
                AudienceRowStyle.CHORDS, AudienceRowStyle.HEADING -> colors.accent
                AudienceRowStyle.NOTE, AudienceRowStyle.ARTIST -> colors.dim
            },
            fontSize = (size * style.scale).sp,
            fontFamily = fontFamily,
            fontWeight = when (style) {
                AudienceRowStyle.CHORDS, AudienceRowStyle.HEADING, AudienceRowStyle.TITLE -> FontWeight.Bold
                AudienceRowStyle.LYRICS -> FontWeight.Medium
                AudienceRowStyle.NOTE, AudienceRowStyle.ARTIST -> FontWeight.Normal
            },
            fontStyle = if (style == AudienceRowStyle.NOTE) FontStyle.Italic else FontStyle.Normal,
            // Chords alone are read from the left in every song, as a grid is.
            textDirection = if (style == AudienceRowStyle.CHORDS) TextDirection.Ltr else direction,
        ),
        softWrap = false,
        maxLines = 1,
    )

    private fun AudienceFrame.Formatting.toRange() = AnnotatedString.Range(style.toSpanStyle(), start, end)

    private fun AudienceFrame.Formatting.Style.toSpanStyle() = when (this) {
        AudienceFrame.Formatting.Style.BOLD -> SpanStyle(fontWeight = FontWeight.Bold)
        AudienceFrame.Formatting.Style.ITALIC -> SpanStyle(fontStyle = FontStyle.Italic)
        AudienceFrame.Formatting.Style.UNDERLINE -> SpanStyle(textDecoration = TextDecoration.Underline)
    }

    private companion object {

        /** Large enough that rounding a width to whole pixels does not show at any size a page is set in. */
        const val REFERENCE_SIZE = 100f

        /** How far a chord is moved from the middle of its row towards the words it is over, rather than those above it. */
        const val CHORD_DROP = 0.07f

        /** In pixels: a chord moved right beside another, a gap away, does not touch it. */
        const val ROUNDING = 0.1f
    }
}
