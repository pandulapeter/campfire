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
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.pandulapeter.campfire.chordpro.edit.ChordProHighlighter
import com.pandulapeter.campfire.chordpro.edit.ChordProHighlighting
import com.pandulapeter.campfire.presentation.ui.theme.LocalSecondAccentColor

/**
 * Colours the text as it is typed. Only styles are added, no characters are inserted or removed, so the offsets the
 * text field works with are the offsets of the text itself and no offset mapping is needed.
 *
 * Which parts count as what comes from [ChordProHighlighter], next to the parser; only the styles are decided here,
 * and they are the viewer's, so that a chord looks like a chord in both places. The tokens come through a
 * [ChordProTokenCache], so a value that only moved the caret costs the styles and a content comparison. Compose
 * discards the transformed buffer after each display, so its current API still requires applying every style again.
 *
 * The matches of the editor's search are drawn over the tokens, behind the letters, and the current one in a color of
 * its own, which also takes over the letters' color so that they stay legible on it. [searchHighlights] is snapshot
 * state, which the field observes while it runs the transformation, so the matches follow the query as it is typed.
 * [problems] are too, drawn over the tokens in the error colour as the checks arrive (the notation engine's and the
 * ChordPro problem reader's).
 */
internal class ChordProOutputTransformation(
    private val tokenCache: ChordProTokenCache,
    private val directiveName: SpanStyle,
    private val directiveValue: SpanStyle,
    private val chord: SpanStyle,
    private val annotation: SpanStyle,
    private val comment: SpanStyle,
    private val grooveName: SpanStyle,
    private val invalid: SpanStyle,
    private val searchMatch: SpanStyle,
    private val currentSearchMatch: SpanStyle,
    private val searchHighlights: () -> SearchHighlights?,
    private val problems: () -> FieldProblems?,
) : OutputTransformation {

    override fun TextFieldBuffer.transformOutput() {
        tokenCache.tokensOf(originalText).forEach { token ->
            addStyle(
                when (token.type) {
                    ChordProHighlighter.TokenType.DIRECTIVE_NAME -> directiveName
                    ChordProHighlighter.TokenType.DIRECTIVE_VALUE -> directiveValue
                    ChordProHighlighter.TokenType.CHORD -> chord
                    ChordProHighlighter.TokenType.ANNOTATION -> annotation
                    ChordProHighlighter.TokenType.COMMENT -> comment
                    ChordProHighlighter.TokenType.GROOVE_NAME -> grooveName
                    ChordProHighlighter.TokenType.INVALID,
                    ChordProHighlighter.TokenType.DUPLICATE -> invalid
                },
                token.start,
                token.end,
            )
        }
        problems()?.problemsIn(originalText)?.forEach { (range) ->
            if (range.last < length) addStyle(invalid, range.first, range.last + 1)
        }
        searchHighlights()?.let { highlights ->
            highlights.matchStarts.forEachIndexed { index, start ->
                // The matches are of the text as the search last read it, which a keystroke may have shortened since.
                val end = start + highlights.length
                if (end <= length) addStyle(if (index == highlights.currentIndex) currentSearchMatch else searchMatch, start, end)
            }
        }
    }

    companion object {

        /**
         * The same colours the viewer uses, so that the editor and the preview next to it agree, and the error colour
         * for a line whose value cannot be read, which the song then comes out without, and for a second line of what
         * a song can only say once, and for what a check found ([FieldProblems]). A groove's name is a value underlined,
         * the one look the viewer has no counterpart for, so that it is not taken for a section's or a grid's name.
         */
        fun of(
            tokenCache: ChordProTokenCache,
            primaryColor: Color,
            chordColor: Color,
            secondaryColor: Color,
            outlineColor: Color,
            errorColor: Color,
            searchMatchColor: Color,
            currentSearchMatchColor: Color,
            onCurrentSearchMatchColor: Color,
            searchHighlights: () -> SearchHighlights?,
            problems: () -> FieldProblems?,
        ) = ChordProOutputTransformation(
            tokenCache = tokenCache,
            directiveName = SpanStyle(color = primaryColor, fontWeight = FontWeight.Bold),
            directiveValue = SpanStyle(color = secondaryColor),
            chord = SpanStyle(color = chordColor, fontWeight = FontWeight.Bold),
            annotation = SpanStyle(fontStyle = FontStyle.Italic),
            comment = SpanStyle(color = outlineColor, fontStyle = FontStyle.Italic),
            grooveName = SpanStyle(color = secondaryColor, textDecoration = TextDecoration.Underline),
            invalid = SpanStyle(color = errorColor),
            searchMatch = SpanStyle(background = searchMatchColor),
            currentSearchMatch = SpanStyle(color = onCurrentSearchMatchColor, background = currentSearchMatchColor),
            searchHighlights = searchHighlights,
            problems = problems,
        )
    }
}

/**
 * The field's [ChordProOutputTransformation] in the theme's colours, over the tokens of [text] (a [ChordProTokenCache] of
 * its own, kept while [text] is the same state), made anew only when a colour or one of the lambdas changes.
 */
@Composable
internal fun rememberChordProOutputTransformation(
    text: State<String>,
    searchHighlights: () -> SearchHighlights?,
    problems: () -> FieldProblems?,
): ChordProOutputTransformation {
    val colorScheme = MaterialTheme.colorScheme
    val secondAccentColor = LocalSecondAccentColor.current
    val tokenCache = remember(text) { ChordProTokenCache(editorText = text::value) }
    return remember(colorScheme, secondAccentColor, tokenCache, searchHighlights, problems) {
        ChordProOutputTransformation.of(
            tokenCache = tokenCache,
            primaryColor = colorScheme.primary,
            chordColor = secondAccentColor,
            secondaryColor = colorScheme.onSurfaceVariant,
            outlineColor = colorScheme.outline,
            errorColor = colorScheme.error,
            searchMatchColor = colorScheme.secondaryContainer,
            currentSearchMatchColor = colorScheme.primary,
            onCurrentSearchMatchColor = colorScheme.onPrimary,
            searchHighlights = searchHighlights,
            problems = problems,
        )
    }
}

/**
 * The tokens of the text the editor holds, kept from one run of [ChordProOutputTransformation] to the next. The
 * field runs its output transformation for every new value of its state, and most of those differ from the one
 * before only in where the caret is: a tap, an arrow key, every pointer event of a selection being dragged. The
 * tokens depend on the text alone, so they are only worked out again once that has changed, and then only for the
 * lines the edit changed (see [ChordProHighlighter.highlight]).
 *
 * It is a holder of its own rather than a field of the transformation, because the transformation carries the
 * colours and is made anew on every frame of a theme change, while this has to outlive all of them.
 *
 * @param editorText The editor's text as one string, which the editor copies once per edit for everything that
 * follows it: taken instead of a copy of its own wherever it holds what the field shows.
 */
internal class ChordProTokenCache(private val editorText: () -> String) {

    private var highlighting: ChordProHighlighting? = null

    /** A selection change may supply a different [CharSequence] with the same content. */
    fun tokensOf(text: CharSequence): List<ChordProHighlighter.Token> {
        val cached = highlighting
        if (cached != null && text.matches(cached.text)) return cached.tokens
        val changedText = editorText().takeIf { text.matches(it) } ?: text.toString()
        return ChordProHighlighter.highlight(changedText, cached).also { highlighting = it }.tokens
    }

    private fun CharSequence.matches(other: String): Boolean {
        if (length != other.length) return false
        for (index in indices) {
            if (this[index] != other[index]) return false
        }
        return true
    }
}
