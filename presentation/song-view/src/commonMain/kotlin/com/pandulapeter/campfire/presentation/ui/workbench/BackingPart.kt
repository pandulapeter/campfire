/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.settingsPage.PinnedTitleSection
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSectionTitle

/**
 * One of the Visual side's parts, the style, the tempo, or the chart, all on its one page: its [title] over its
 * [content], or the content alone where it has none, a title coming or going (the song editor's chart, once the song
 * holds a grid) folding in or out with its last words kept, and an [action] right after it where one is given (Replace
 * the chart… over the Backing screen's text), never at the row's far end, where nothing says what it acts on. None of the
 * Visual page's scrolls by itself: the page scrolls them all. Given a [pinnedTitle] (the Backing screen's parts), the
 * part is a [PinnedTitleSection] whose title pins on the transport's line ([PinnedPartTitle]) and takes no action.
 */
@Composable
internal fun BackingPart(
    modifier: Modifier = Modifier,
    title: String?,
    contentPadding: PaddingValues,
    action: (@Composable () -> Unit)? = null,
    pinnedTitle: PinnedPartTitleState? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    // The words the title last had, drawn while it folds away; a plain holder, since nothing is to recompose for it.
    val lastTitle = remember { arrayOf(title.orEmpty()) }
    if (title != null) lastTitle[0] = title
    if (pinnedTitle != null) {
        PinnedTitleSection(
            modifier = modifier,
            scrollState = pinnedTitle.scrollState,
            viewport = pinnedTitle.viewport,
            pinTop = { pinnedTitle.pinTop },
            pinnedBottom = { pinnedTitle.pinnedBottom },
            title = { titleModifier, _ ->
                BackingPartTitle(title = title, lastTitle = lastTitle[0], contentPadding = contentPadding, action = action, pinnedTitle = pinnedTitle, titleModifier = titleModifier)
            },
            content = content,
        )
    } else {
        Column(modifier = modifier.fillMaxWidth()) {
            BackingPartTitle(title = title, lastTitle = lastTitle[0], contentPadding = contentPadding, action = action, pinnedTitle = null, titleModifier = Modifier)
            content()
        }
    }
}

/** A part's title, folding in or out as it comes or goes, its [lastTitle] words kept while it folds away. */
@Composable
private fun BackingPartTitle(
    title: String?,
    lastTitle: String,
    contentPadding: PaddingValues,
    action: (@Composable () -> Unit)?,
    pinnedTitle: PinnedPartTitleState?,
    titleModifier: Modifier,
) {
    val layoutDirection = LocalLayoutDirection.current
    AnimatedVisibility(
        visible = title != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        val startPadding = contentPadding.calculateStartPadding(layoutDirection) + PART_TITLE_MARGIN
        val endPadding = contentPadding.calculateEndPadding(layoutDirection) + PART_TITLE_MARGIN
        if (pinnedTitle != null) {
            PinnedPartTitle(text = lastTitle, startPadding = startPadding, endPadding = endPadding, state = pinnedTitle, titleModifier = titleModifier)
        } else Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SettingsSectionTitle(
                // With an action the title is only as wide as its words, so that the action stands right beside them.
                modifier = if (action == null) Modifier.weight(1f) else Modifier.width(IntrinsicSize.Max),
                text = lastTitle,
                contentPadding = PaddingValues(
                    start = startPadding,
                    end = if (action == null) endPadding else 0.dp,
                    top = 16.dp,
                    bottom = 8.dp,
                ),
            )
            // Lowered by half of what the title has more above it than under it, so that the two share a middle line.
            if (action != null) Box(modifier = Modifier.padding(start = 12.dp, end = endPadding, top = 8.dp)) { action() }
        }
    }
}
