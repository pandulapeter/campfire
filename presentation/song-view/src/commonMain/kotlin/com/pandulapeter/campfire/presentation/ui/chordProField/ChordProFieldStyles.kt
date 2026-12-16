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

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.pandulapeter.campfire.chordpro.edit.ChordProHighlighter

/**
 * How the field's lines are highlighted: a style for each kind of token [ChordProHighlighter] finds, next to the
 * parser, and for what is drawn over them, a problem, a match of the editor's search (the current one in a colour of
 * its own, which also takes over the letters' colour so that they stay legible on it), and the part an input method is
 * still composing. Only the styles are decided here, and they are the viewer's, so that a chord looks like a chord in
 * both places.
 */
@Immutable
internal class ChordProFieldStyles(
    val directiveName: SpanStyle,
    val directiveValue: SpanStyle,
    val chord: SpanStyle,
    val annotation: SpanStyle,
    val comment: SpanStyle,
    val styleName: SpanStyle,
    val invalid: SpanStyle,
    val searchMatch: SpanStyle,
    val currentSearchMatch: SpanStyle,
    val composition: SpanStyle,
) {

    /** The style a token of [type] is drawn in. */
    fun of(type: ChordProHighlighter.TokenType) = when (type) {
        ChordProHighlighter.TokenType.DIRECTIVE_NAME -> directiveName
        ChordProHighlighter.TokenType.DIRECTIVE_VALUE -> directiveValue
        ChordProHighlighter.TokenType.CHORD -> chord
        ChordProHighlighter.TokenType.ANNOTATION -> annotation
        ChordProHighlighter.TokenType.COMMENT -> comment
        ChordProHighlighter.TokenType.STYLE_NAME -> styleName
        ChordProHighlighter.TokenType.INVALID,
        ChordProHighlighter.TokenType.DUPLICATE -> invalid
    }

    companion object {

        /**
         * The same colours the viewer uses, so that the field and the song it becomes agree, and the error colour
         * for a line whose value cannot be read, which the song then comes out without, and for a second line of what
         * a song can only say once, and for what a check found ([FieldProblems]). A style's name is a value underlined,
         * the one look the viewer has no counterpart for, so that it is not taken for a section's or a grid's name. What
         * an input method composes is underlined, as a text field does it.
         */
        fun of(
            primaryColor: Color,
            chordColor: Color,
            secondaryColor: Color,
            outlineColor: Color,
            errorColor: Color,
            searchMatchColor: Color,
            currentSearchMatchColor: Color,
            onCurrentSearchMatchColor: Color,
        ) = ChordProFieldStyles(
            directiveName = SpanStyle(color = primaryColor, fontWeight = FontWeight.Bold),
            directiveValue = SpanStyle(color = secondaryColor),
            chord = SpanStyle(color = chordColor, fontWeight = FontWeight.Bold),
            annotation = SpanStyle(fontStyle = FontStyle.Italic),
            comment = SpanStyle(color = outlineColor, fontStyle = FontStyle.Italic),
            styleName = SpanStyle(color = secondaryColor, textDecoration = TextDecoration.Underline),
            invalid = SpanStyle(color = errorColor),
            searchMatch = SpanStyle(background = searchMatchColor),
            currentSearchMatch = SpanStyle(color = onCurrentSearchMatchColor, background = currentSearchMatchColor),
            composition = SpanStyle(textDecoration = TextDecoration.Underline),
        )
    }
}
