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

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.chordpro.edit.ChordProHighlighter
import kotlin.test.Test
import kotlin.test.assertEquals

class LineSpansTest {

    @Test
    fun `a line has its own tokens counted from its start`() {
        val text = "{title: Song}\n[C]Sing [G]along\n[Am]End"
        val start = text.indexOf("[C]")
        assertEquals(
            listOf(range(STYLES.chord, 0, 3), range(STYLES.chord, 8, 11)),
            spansOfLine(text, start),
        )
    }

    @Test
    fun `a line of a long song has the same styles as in a short one`() {
        val line = "[Am]There is a [C]house {comment: in New Orleans}"
        val short = "$line\n$line"
        val long = (1..2_000).joinToString("\n") { line }
        assertEquals(spansOfLine(short, short.lastIndexOf(line)), spansOfLine(long, long.lastIndexOf(line)))
        assertEquals(spansOfLine(short, 0), spansOfLine(long, 1_000 * (line.length + 1)))
    }

    @Test
    fun `the search’s matches are drawn over the tokens with the current one in its own style cut at the line’s edges`() {
        val text = "[C]Sing along\nsing a long song"
        val search = SearchHighlights(matchStarts = listOf(4, 11, 19, 25), length = 4, currentIndex = 2)
        assertEquals(
            listOf(range(STYLES.chord, 0, 3), range(STYLES.searchMatch, 4, 8), range(STYLES.searchMatch, 11, 13)),
            spansOfLine(text, 0, search = search),
        )
        assertEquals(
            listOf(range(STYLES.searchMatch, 0, 1), range(STYLES.currentSearchMatch, 5, 9), range(STYLES.searchMatch, 11, 15)),
            spansOfLine(text, text.indexOf('\n') + 1, search = search),
        )
    }

    @Test
    fun `a match or a problem past the end of a text a keystroke shortened is left out`() {
        val text = "Sing along"
        val search = SearchHighlights(matchStarts = listOf(0, 8), length = 4, currentIndex = 0)
        val problems = listOf(FieldProblem(range = 5..9, reason = REASON), FieldProblem(range = 8..12, reason = REASON))
        assertEquals(
            listOf(range(STYLES.invalid, 5, 10), range(STYLES.currentSearchMatch, 0, 4)),
            spansOfLine(text, 0, problems = problems, search = search),
        )
    }

    @Test
    fun `a problem over several lines is drawn on each of them and what is composed over everything`() {
        val text = "[C]Sing\nalong\nnow"
        val problems = listOf(FieldProblem(range = 4..9, reason = REASON))
        val middle = text.indexOf("along")
        assertEquals(
            listOf(range(STYLES.invalid, 0, 2), range(STYLES.composition, 1, 5)),
            spansOfLine(text, middle, problems = problems, composing = TextRange(middle + 1, middle + 8)),
        )
        assertEquals(listOf(range(STYLES.invalid, 0, 3)), spansOfLine(text, text.indexOf("now"), problems = listOf(FieldProblem(range = 14..16, reason = REASON))))
    }

    @Test
    fun `on a line of arabic letters a chord the field lays out plain is drawn without its weight`() {
        val text = "[Am]مرحبا [دو]كلمة\n[C]Sing"
        val plainChord = STYLES.chord.copy(fontWeight = null)
        assertEquals(listOf(range(plainChord, 0, 4), range(STYLES.chord, 10, 14)), spansOfLine(text, 0))
        assertEquals(listOf(range(STYLES.chord, 0, 3)), spansOfLine(text, text.indexOf("[C]")))
    }

    private fun spansOfLine(
        text: String,
        start: Int,
        problems: List<FieldProblem> = emptyList(),
        search: SearchHighlights? = null,
        composing: TextRange? = null,
    ) = lineSpans(
        start = start,
        end = text.indexOf('\n', start).takeIf { it >= 0 } ?: text.length,
        text = text,
        tokens = ChordProHighlighter.tokenize(text),
        problems = problems,
        search = search,
        composing = composing,
        styles = STYLES,
    )

    private fun range(style: SpanStyle, start: Int, end: Int) = AnnotatedString.Range(style, start, end)
}

internal val STYLES = ChordProFieldStyles.of(
    primaryColor = Color.Blue,
    chordColor = Color.Red,
    secondaryColor = Color.Gray,
    outlineColor = Color.DarkGray,
    errorColor = Color.Magenta,
    searchMatchColor = Color.Yellow,
    currentSearchMatchColor = Color.Green,
    onCurrentSearchMatchColor = Color.White,
)

private val REASON = FieldProblem.Reason.Notation("Bad bar")
