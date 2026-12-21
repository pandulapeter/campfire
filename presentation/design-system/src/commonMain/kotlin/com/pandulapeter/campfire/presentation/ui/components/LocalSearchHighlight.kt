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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import com.pandulapeter.campfire.presentation.ui.search.SearchHighlight

/**
 * What the list around a [SearchableText] is searched for, its value null while it is not. Provided as state, so that a
 * letter typed composes the texts that read it again and never the list that provides it.
 */
val LocalSearchHighlight = staticCompositionLocalOf<State<SearchHighlight?>> { NoSearchHighlight }

/** For what stands in a searched list without being searched, a switch at its end. */
val NoSearchHighlight: State<SearchHighlight?> = mutableStateOf(null)

/** The [LocalSearchHighlight] of a list narrowed by [searchState]. */
@Composable
fun rememberSearchHighlight(searchState: SearchState, normalizeForSearch: (String) -> String): State<SearchHighlight?> =
    remember(searchState, normalizeForSearch) { derivedStateOf { SearchHighlight.of(searchState.currentQuery, normalizeForSearch) } }

/** Marks [query] in every [SearchableText] of [content]: a sheet's rows, narrowed by the sheet's own field. */
@Composable
fun SearchHighlightScope(
    query: String,
    normalizeForSearch: (String) -> String,
    content: @Composable () -> Unit,
) = CompositionLocalProvider(
    LocalSearchHighlight provides rememberUpdatedState(remember(query, normalizeForSearch) { SearchHighlight.of(query, normalizeForSearch) }),
    content = content,
)
