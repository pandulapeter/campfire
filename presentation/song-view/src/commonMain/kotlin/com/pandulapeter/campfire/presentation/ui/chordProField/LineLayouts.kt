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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

/**
 * The layouts of the lines [highlightedLines] draws, each line laid out alone with its own styles, kept from one drawing
 * to the next: a keystroke draws the lines around the caret again, and only the one it changed is laid out anew. Every
 * drawing keeps what it drew and lets go of the rest, so what is kept is never more than the lines drawn.
 *
 * A kept line is laid out anew once a font it was laid out with has changed ([hasStaleFonts]), as Compose lays out its
 * own texts again: a font the web downloads for a character the bundled ones lack, or Android's emoji arriving after
 * the line was first drawn, would otherwise leave it drawn without them, where the field's own layout has them. Read
 * while drawing, which a font arriving then draws again.
 */
internal class LineLayouts(
    private val measurer: TextMeasurer,
    private val hasStaleFonts: (TextLayoutResult) -> Boolean = { it.multiParagraph.intrinsics.hasStaleResolvedFonts },
) {

    private var style: TextStyle? = null
    private var kept = HashMap<Line, TextLayoutResult>()
    private var drawn = HashMap<Line, TextLayoutResult>()

    private var density: Density? = null
    private var layoutDirection: LayoutDirection? = null

    /**
     * Starts a drawing in [style] of the lines of [fieldLayout], forgetting what was laid out in another style, density,
     * or direction. The lines are laid out in the density, font scale, and direction the field's layout was, never the
     * screen's of the moment: iOS keeps the field's layout from before a change of the text size until the text changes,
     * and letters in the new size would stand off its caret.
     */
    fun startDrawing(style: TextStyle, fieldLayout: TextLayoutResult) {
        val density = fieldLayout.layoutInput.density
        val layoutDirection = fieldLayout.layoutInput.layoutDirection
        if (style != this.style || density != this.density || layoutDirection != this.layoutDirection) {
            kept.clear()
            this.style = style
            this.density = density
            this.layoutDirection = layoutDirection
        }
    }

    /**
     * Line [line] of [fieldLayout] laid out alone, without its line break, with the [spans] of its part of the text (from
     * where it starts to where it ends), and where it is drawn for its letters to stand where the field's do.
     */
    fun drawnLine(
        fieldLayout: TextLayoutResult,
        line: Int,
        spans: (start: Int, end: Int) -> List<AnnotatedString.Range<SpanStyle>>,
    ): DrawnLine {
        val text = fieldLayout.layoutInput.text.text
        val start = fieldLayout.getLineStart(line)
        var end = fieldLayout.getLineEnd(line)
        while (end > start && (text[end - 1] == '\n' || text[end - 1] == '\r')) end--
        val lineLayout = layout(text = text.substring(start, end), spans = spans(start, end))
        return DrawnLine(
            layout = lineLayout,
            // Lined up by where each puts the caret before the line's first letter, and by the baseline, whatever width or
            // height the line alone is laid out in. Not by the line's edge: Skia gives the break after a right-to-left
            // line a letter's width, which moves the line's letters by as much in the field and not its edge.
            topLeft = Offset(
                x = fieldLayout.getHorizontalPosition(start, usePrimaryDirection = true) -
                    lineLayout.getHorizontalPosition(0, usePrimaryDirection = true),
                y = fieldLayout.getLineBaseline(line) - lineLayout.firstBaseline,
            ),
        )
    }

    private fun layout(text: String, spans: List<AnnotatedString.Range<SpanStyle>>): TextLayoutResult {
        val line = Line(text, spans)
        val layout = drawn[line] ?: kept.remove(line)?.takeUnless(hasStaleFonts) ?: measurer.measure(
            text = AnnotatedString(text, spans),
            style = checkNotNull(style),
            // Never wrapped, as the field's lines never are, and never cut, whatever its width.
            softWrap = false,
            constraints = Constraints(),
            layoutDirection = checkNotNull(layoutDirection),
            density = checkNotNull(density),
        )
        drawn[line] = layout
        return layout
    }

    /** Ends the drawing, keeping only the lines it drew. */
    fun finishDrawing() {
        val previous = kept
        previous.clear()
        kept = drawn
        drawn = previous
    }

    /** A line of the field laid out alone ([layout]), and where its top left corner is drawn in the field's text layout. */
    class DrawnLine(
        val layout: TextLayoutResult,
        val topLeft: Offset,
    )

    private data class Line(
        val text: String,
        val spans: List<AnnotatedString.Range<SpanStyle>>,
    )
}
