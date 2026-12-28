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

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer

/**
 * Draws the field's letters, highlighted, over the field, whose own are laid out plain and never drawn: each line alone,
 * with the styles of its part of the text ([lineSpans]), where the field's [layout] has it, so the caret and the
 * selection the field draws under it fall between its letters. Only the lines within [drawnBand] of the field's
 * scrolling are drawn, so a keystroke in a long song draws, and lays out anew, a few screenfuls of lines rather than the
 * whole song, and a style or a match changing the look of a word never lays the song out again. A field nothing scrolls (its
 * viewport never measured) draws every line.
 *
 * Everything is read while drawing, the layout, [highlighting]'s problems and matches, and what an input method is
 * [composing] being snapshot state, so a change of any of them redraws the field alone. The lines are laid out in the
 * field's [style], whose line height is not trimmed (Material's), so that a line alone is as tall as among the others.
 * [LineLayouts] keeps the lines, so they stay out of the paragraph cache the field's own layout is in ([withoutParagraphCache]).
 * Placed where its coordinates are the text layout's, inside the field's margins.
 */
@Composable
internal fun Modifier.highlightedLines(
    highlighting: FieldHighlighting,
    style: TextStyle,
    scrollState: ScrollState,
    composing: () -> TextRange?,
    layout: () -> TextLayoutResult?,
): Modifier {
    val fontFamilyResolver = LocalFontFamilyResolver.current
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val lineLayouts = remember(measurer) { LineLayouts(measurer) }
    val band = remember(scrollState) { derivedStateOf { drawnBand(scroll = scrollState.value, viewportHeight = scrollState.viewportSize) } }
    return drawWithContent {
        drawContent()
        val fieldLayout = layout() ?: return@drawWithContent
        val text = fieldLayout.layoutInput.text.text
        val tokens = highlighting.tokenCache.tokensOf(text)
        val problems = highlighting.problems()?.problemsIn(text).orEmpty()
        val search = highlighting.searchHighlights()
        val composition = composing()
        val drawn = band.value
        val firstLine = drawn?.let { fieldLayout.getLineForVerticalPosition(it.first.toFloat()) } ?: 0
        val lastLine = drawn?.let { fieldLayout.getLineForVerticalPosition(it.last.toFloat()) } ?: (fieldLayout.lineCount - 1)
        lineLayouts.startDrawing(style = style, fieldLayout = fieldLayout)
        // Around the drawing too, not the measuring alone: Compose lays a text out again as it is first drawn.
        fontFamilyResolver.withoutParagraphCache {
            for (line in firstLine..lastLine) {
                val drawnLine = lineLayouts.drawnLine(fieldLayout, line) { start, end ->
                    lineSpans(
                        start = start,
                        end = end,
                        text = text,
                        tokens = tokens,
                        problems = problems,
                        search = search,
                        composing = composition,
                        styles = highlighting.styles,
                    )
                }
                drawText(textLayoutResult = drawnLine.layout, topLeft = drawnLine.topLeft)
            }
        }
        lineLayouts.finishDrawing()
    }
}

/**
 * The part of a field scrolled [scroll] pixels down a viewport [viewportHeight] tall whose lines are drawn: from a
 * viewport above the viewport-tall step the scroll is in to the end of the next, so it covers the viewport wherever it is
 * in that step and only changes, redrawing the field, once a whole viewport has been scrolled. The viewport above is for
 * content shown lower than [scroll] says, which nothing read here redraws it for: iOS's bounce carries the content by a
 * layer of its own, and a field's own scroll moves its text within it. Null for a field nothing scrolls.
 */
internal fun drawnBand(scroll: Int, viewportHeight: Int): IntRange? {
    if (viewportHeight <= 0) return null
    val stepStart = scroll / viewportHeight * viewportHeight
    return (stepStart - viewportHeight).coerceAtLeast(0)..stepStart + 2 * viewportHeight
}
