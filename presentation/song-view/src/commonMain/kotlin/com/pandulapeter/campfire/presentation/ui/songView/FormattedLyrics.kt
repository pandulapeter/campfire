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

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.em
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProLine.Lyrics.Formatting

/** The text of [line], set in the ranges its markup gave it, their colours made to read on the surface. */
@Composable
internal fun rememberFormattedText(line: ChordProLine.Lyrics): AnnotatedString {
    val background = MaterialTheme.colorScheme.surface
    return remember(line, background) { formattedText(line.text, line.formatting, background) }
}

/** [text] set in the ranges of [formatting], their colours made to read on [background]. */
internal fun formattedText(text: String, formatting: List<Formatting>, background: Color) = AnnotatedString(
    text = text,
    spanStyles = formattingSpans(formatting, background).map { span ->
        span.copy(start = span.start.coerceIn(0, text.length), end = span.end.coerceIn(0, text.length))
    },
)

/** The spans [formatting] is drawn with. A null [background] is the PDF's page, which is gray and draws no colour. */
internal fun formattingSpans(formatting: List<Formatting>, background: Color?): List<AnnotatedString.Range<SpanStyle>> {
    val spans = formatting.mapNotNull { range ->
        val style = when (range.style) {
            Formatting.Style.BOLD -> SpanStyle(fontWeight = FontWeight.Bold)
            Formatting.Style.ITALIC -> SpanStyle(fontStyle = FontStyle.Italic)
            Formatting.Style.UNDERLINE -> SpanStyle(textDecoration = TextDecoration.Underline)
            Formatting.Style.STRIKETHROUGH -> SpanStyle(textDecoration = TextDecoration.LineThrough)
            Formatting.Style.SUPERSCRIPT -> SpanStyle(fontSize = SCRIPT_SIZE, baselineShift = BaselineShift.Superscript)
            Formatting.Style.SUBSCRIPT -> SpanStyle(fontSize = SCRIPT_SIZE, baselineShift = BaselineShift.Subscript)
            Formatting.Style.COLOR -> range.color?.let { color -> background?.let { SpanStyle(color = writtenColorOn(it, color)) } }
        }
        style?.let { AnnotatedString.Range(item = it, start = range.start, end = range.end) }
    }
    return spans + bothDecorations(formatting)
}

/** Where a text is underlined and struck through at once, since the later of two decorations would take the other's place. */
private fun bothDecorations(formatting: List<Formatting>) = formatting.filter { it.style == Formatting.Style.UNDERLINE }.flatMap { underline ->
    formatting.filter { it.style == Formatting.Style.STRIKETHROUGH && it.start < underline.end && it.end > underline.start }.map { strike ->
        AnnotatedString.Range(
            item = SpanStyle(textDecoration = TextDecoration.Underline + TextDecoration.LineThrough),
            start = maxOf(underline.start, strike.start),
            end = minOf(underline.end, strike.end),
        )
    }
}

/** How large a raised or lowered text is drawn, as a part of the size of the text it stands in. */
internal const val SCRIPT_SCALE = 0.7f

private val SCRIPT_SIZE = SCRIPT_SCALE.em
