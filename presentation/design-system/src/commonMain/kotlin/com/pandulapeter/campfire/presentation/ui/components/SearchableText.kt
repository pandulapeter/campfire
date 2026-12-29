/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow

/**
 * A text of a list that can be searched, with what the search looks for marked in it ([LocalSearchHighlight]) in the
 * colors of the matches in the song editor. Only colors are changed, never the weight, so that no line breaks or is cut
 * elsewhere as a letter is typed; without a match it is the plain text.
 *
 * @param autoSize Makes the text smaller where it does not fit ([shrinkToFit]), marked or not.
 * @param searched The part of [text] the search compares, where the rest is the app's own words (a tempo, a count).
 */
@Composable
fun SearchableText(
    modifier: Modifier = Modifier,
    text: String,
    searched: String = text,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    autoSize: TextAutoSize? = null,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
) {
    val highlight = LocalSearchHighlight.current.value
    val ranges = remember(highlight, text, searched) {
        val offset = text.indexOf(searched)
        if (highlight == null || offset < 0) emptyList() else highlight.rangesIn(searched).map { it.first + offset..it.last + offset }
    }
    val steadyLines = if (autoSize == null) rememberSteadyLines(text = text, style = style) else null
    val textModifier = if (steadyLines == null) modifier else modifier.then(steadyLines.modifier)
    val textLayoutListener: ((TextLayoutResult) -> Unit)? = if (steadyLines == null) {
        onTextLayout
    } else {
        { layout ->
            steadyLines.onTextLayout(layout)
            onTextLayout?.invoke(layout)
        }
    }
    if (ranges.isEmpty()) {
        Text(
            modifier = textModifier,
            text = text,
            style = style,
            color = color,
            maxLines = maxLines,
            overflow = overflow,
            autoSize = autoSize,
            onTextLayout = textLayoutListener,
        )
    } else {
        val matchStyle = SpanStyle(color = MaterialTheme.colorScheme.onSecondaryContainer, background = MaterialTheme.colorScheme.secondaryContainer)
        val markedText = remember(text, ranges, matchStyle) {
            buildAnnotatedString {
                append(text)
                ranges.forEach { addStyle(style = matchStyle, start = it.first, end = it.last + 1) }
            }
        }
        Text(
            modifier = textModifier,
            text = markedText,
            style = style,
            color = color,
            maxLines = maxLines,
            overflow = overflow,
            autoSize = autoSize,
            onTextLayout = textLayoutListener ?: {},
        )
    }
}
