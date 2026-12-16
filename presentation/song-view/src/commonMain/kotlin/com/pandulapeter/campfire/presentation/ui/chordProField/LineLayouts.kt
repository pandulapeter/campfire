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
 */
internal class LineLayouts(private val measurer: TextMeasurer) {

    private var style: TextStyle? = null
    private var density: Density? = null
    private var layoutDirection: LayoutDirection? = null
    private var kept = HashMap<Line, TextLayoutResult>()
    private var drawn = HashMap<Line, TextLayoutResult>()

    /** Starts a drawing in [style], forgetting what was laid out in another style, density, or direction. */
    fun startDrawing(style: TextStyle, density: Density, layoutDirection: LayoutDirection) {
        if (style != this.style || density != this.density || layoutDirection != this.layoutDirection) {
            kept.clear()
            this.style = style
            this.density = density
            this.layoutDirection = layoutDirection
        }
    }

    /** The layout of [text], one line of the field, with its [spans]. */
    fun layout(text: String, spans: List<AnnotatedString.Range<SpanStyle>>): TextLayoutResult {
        val line = Line(text, spans)
        val layout = drawn[line] ?: kept.remove(line) ?: measurer.measure(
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

    private data class Line(
        val text: String,
        val spans: List<AnnotatedString.Range<SpanStyle>>,
    )
}
