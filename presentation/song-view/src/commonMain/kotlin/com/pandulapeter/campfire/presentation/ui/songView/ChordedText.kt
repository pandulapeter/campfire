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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLocaleList
import androidx.compose.ui.semantics.getTextLayoutResult
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.em
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.songLayout.InlinePictureBox
import com.pandulapeter.campfire.presentation.ui.songLayout.extraRoom
import kotlin.math.roundToInt

/**
 * The words of [line], padded to fit its chords, in [style] and [color], with room for chords over the rows that hold one of
 * [chordPositions] alone ([ChordedRows]). A `Text` in all else; it is none because the rows of a line, and so its height, follow from its width,
 * which the grid search asks the height at any of. [boxes] are its pictures' and [layout] the one last handed to
 * [onTextLayout], a state the caller's own drawing reads too.
 */
@Composable
internal fun ChordedText(
    modifier: Modifier = Modifier,
    line: ChordProLine.Lyrics,
    chordPositions: List<Int>,
    boxes: List<InlinePictureBox>,
    style: TextStyle,
    color: Color,
    textMeasurements: SongTextMeasurements,
    layout: () -> TextLayoutResult?,
    onTextLayout: (TextLayoutResult) -> Unit,
) {
    val text = rememberFormattedText(line)
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val fontFamilyResolver = LocalFontFamilyResolver.current
    val localeList = LocalLocaleList.current
    val rows = remember(line, chordPositions, text, boxes, style, textMeasurements, density, layoutDirection, fontFamilyResolver, localeList) {
        ChordedRows(
            text = text,
            chordPositions = chordPositions,
            hangingPositions = line.pictures.indices.filter { boxes[it].foot < 0f }.map { line.pictures[it].position },
            style = style,
            chordlessStyleOf = { characters, followsChords ->
                chordlessRowStyle(
                    boxes = boxes.filterIndexed { index, _ -> line.pictures[index].position in characters },
                    followsChords = followsChords,
                    fontSize = with(density) { style.fontSize.toPx() },
                    textMeasurements = textMeasurements,
                )
            },
            density = density,
            layoutDirection = layoutDirection,
            fontFamilyResolver = fontFamilyResolver,
            localeList = localeList,
        )
    }
    Layout(
        modifier = modifier
            .semantics {
                this.text = text
                getTextLayoutResult { results -> layout()?.let(results::add) == true }
            }
            .drawBehind { layout()?.let { drawText(textLayoutResult = it, color = color) } },
        measurePolicy = remember(rows, onTextLayout) { ChordedTextMeasurePolicy(rows, onTextLayout) },
    )
}

private class ChordedTextMeasurePolicy(private val rows: ChordedRows, private val onTextLayout: (TextLayoutResult) -> Unit) : MeasurePolicy {

    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val layout = rows.layoutAt(widthOf(constraints.maxWidth).coerceAtLeast(constraints.minWidth))
        onTextLayout(layout)
        return layout(
            width = layout.size.width,
            height = layout.size.height.coerceIn(constraints.minHeight, constraints.maxHeight),
            alignmentLines = mapOf(FirstBaseline to layout.firstBaseline.roundToInt(), LastBaseline to layout.lastBaseline.roundToInt()),
        ) {}
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) = rows.minWidth

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) = rows.maxWidth

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) = heightAt(width)

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) = heightAt(width)

    private fun heightAt(width: Int) = rows.layoutAt(widthOf(width)).size.height

    private fun widthOf(width: Int) = if (width == Constraints.Infinity) rows.maxWidth else width
}

/**
 * How a row with no chord of a line that has some is set, with the pictures in [boxes] in it: as tall as a line without
 * chords. Before the line's chords it is placed as such a line; under a row with some ([followsChords]) at its top, near
 * the words it goes on from, the room under which is to keep the next chords apart from them.
 */
internal fun chordlessRowStyle(boxes: List<InlinePictureBox>, followsChords: Boolean, fontSize: Float, textMeasurements: SongTextMeasurements): ParagraphStyle {
    val extra = boxes.extraRoom(fontSize, textMeasurements.lyricsAscent)
    val leading = (textMeasurements.lyricsLineHeight - textMeasurements.lyricsTextHeight).coerceAtLeast(0)
    val over = if (followsChords || extra > 0f) extra else leading / 2f
    return ParagraphStyle(
        // A multiple of the font size, as a row's with chords is.
        lineHeight = ((extra + textMeasurements.lyricsLineHeight) / fontSize).em,
        lineHeightStyle = LineHeightStyle(
            alignment = LineHeightStyle.Alignment(topRatio = if (over == 0f) 0f else over / (extra + leading)),
            trim = LineHeightStyle.Trim.None,
        ),
    )
}
