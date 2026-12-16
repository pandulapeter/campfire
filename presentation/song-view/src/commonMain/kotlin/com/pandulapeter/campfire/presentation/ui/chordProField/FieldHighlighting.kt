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

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.presentation.ui.theme.LocalSecondAccentColor

/**
 * What the field's lines are highlighted with: the tokens of its text ([tokenCache]), the [styles] they and the rest are
 * drawn in, and the [problems] and [searchHighlights] drawn over them. The last two are snapshot state, read while the
 * lines are drawn ([highlightedLines]), so a match or a problem arriving redraws the field and never lays it out again.
 */
@Stable
internal class FieldHighlighting(
    val tokenCache: ChordProTokenCache,
    val styles: ChordProFieldStyles,
    val searchHighlights: () -> SearchHighlights?,
    val problems: () -> FieldProblems?,
)

/**
 * The field's [FieldHighlighting] in the theme's colours, over the tokens of [text] (a [ChordProTokenCache] of its own,
 * kept while [text] is the same state), made anew only when a colour or one of the lambdas changes.
 */
@Composable
internal fun rememberFieldHighlighting(
    text: State<String>,
    searchHighlights: () -> SearchHighlights?,
    problems: () -> FieldProblems?,
): FieldHighlighting {
    val colorScheme = MaterialTheme.colorScheme
    val secondAccentColor = LocalSecondAccentColor.current
    val tokenCache = remember(text) { ChordProTokenCache(editorText = text::value) }
    val styles = remember(colorScheme, secondAccentColor) {
        ChordProFieldStyles.of(
            primaryColor = colorScheme.primary,
            chordColor = secondAccentColor,
            secondaryColor = colorScheme.onSurfaceVariant,
            outlineColor = colorScheme.outline,
            errorColor = colorScheme.error,
            searchMatchColor = colorScheme.secondaryContainer,
            currentSearchMatchColor = colorScheme.primary,
            onCurrentSearchMatchColor = colorScheme.onPrimary,
        )
    }
    return remember(tokenCache, styles, searchHighlights, problems) {
        FieldHighlighting(tokenCache = tokenCache, styles = styles, searchHighlights = searchHighlights, problems = problems)
    }
}
