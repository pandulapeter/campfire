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

import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import com.pandulapeter.campfire.chordpro.edit.ChordProHighlighter

/**
 * The only styles the field lays its own text out with: the weight and slant of a token whose letters would stand
 * elsewhere in them. The field's letters are never drawn (its lines are, [highlightedLines]), so its caret and selection
 * fall between the drawn letters only where the two are laid out with letters of the same width. The bundled monospaced
 * font's letters before Hebrew are as wide in bold as in regular, and its slant is drawn by leaning the same letters;
 * its Hebrew and Arabic are wider in bold, and most letters past them come from the system's fonts, whose bold or italic
 * can be wider too. A token holding one keeps its weight and slant in the field, the rest are laid out plain, so that
 * typing into a long song lays out a text with next to no styles.
 */
internal class FieldFontStyles(
    private val tokenCache: ChordProTokenCache,
    private val styles: ChordProFieldStyles,
) : OutputTransformation {

    private var tokens: List<ChordProHighlighter.Token>? = null
    private var kept: List<AnnotatedString.Range<SpanStyle>> = emptyList()

    override fun TextFieldBuffer.transformOutput() {
        val current = tokenCache.tokensOf(originalText)
        if (current !== tokens) {
            kept = keptFontStyles(originalText, current, styles)
            tokens = current
        }
        kept.forEach { addStyle(it.item, it.start, it.end) }
    }
}

/** The weight and slant of each of [tokens] in [text] whose letters are not all of the same width in every style. */
internal fun keptFontStyles(
    text: CharSequence,
    tokens: List<ChordProHighlighter.Token>,
    styles: ChordProFieldStyles,
): List<AnnotatedString.Range<SpanStyle>> = tokens.mapNotNull { token ->
    val style = styles.of(token.type)
    if (style.fontWeight == null && style.fontStyle == null) return@mapNotNull null
    val end = token.end.coerceAtMost(text.length)
    if (isEvenlyWide(text, token.start, end)) null else AnnotatedString.Range(SpanStyle(fontWeight = style.fontWeight, fontStyle = style.fontStyle), token.start, end)
}

/** Whether the letters of [text] from [start] to [end] (exclusive) are as wide in bold and italic as plain. */
internal fun isEvenlyWide(text: CharSequence, start: Int, end: Int) =
    (start until end).all { text[it] < FIRST_UNEVEN_CHARACTER || text[it] in ACCIDENTALS }

/** Hebrew's first letter: the bundled font's letters before it are as wide in bold as in regular. */
private const val FIRST_UNEVEN_CHARACTER = '֐'

/** The flat, natural, and sharp signs, drawn into the bundled font at the same width in both weights. */
private val ACCIDENTALS = '♭'..'♯'
