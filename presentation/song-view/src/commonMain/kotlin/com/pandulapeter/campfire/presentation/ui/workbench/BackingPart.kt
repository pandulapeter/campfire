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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.chart.PART_HEAD_MAX_WIDTH
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSectionTitle

/**
 * One of the Visual side's parts, the groove, the tempo, or the chart, all on its one page: its [title] over its
 * [content], or the content alone where it has none, a title coming or going (the song editor's chart, once the song
 * holds a grid) folding in or out with its last words kept, and an [action] at its end where one is given (the chart's
 * From a song…), capped at the start edge on a wide window. None of the Visual page's scrolls by itself: the page scrolls them all.
 */
@Composable
internal fun BackingPart(
    modifier: Modifier = Modifier,
    title: String?,
    contentPadding: PaddingValues,
    action: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) = Column(modifier = modifier.fillMaxWidth()) {
    val layoutDirection = LocalLayoutDirection.current
    // The words the title last had, drawn while it folds away; a plain holder, since nothing is to recompose for it.
    val lastTitle = remember { arrayOf(title.orEmpty()) }
    if (title != null) lastTitle[0] = title
    AnimatedVisibility(
        visible = title != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        val startPadding = contentPadding.calculateStartPadding(layoutDirection) + 16.dp
        val endPadding = contentPadding.calculateEndPadding(layoutDirection) + if (action == null) 16.dp else 8.dp
        // Capped at the start edge as the step grid's footer is, so that on a wide window the action stays by its part.
        Row(
            modifier = Modifier.widthIn(max = PART_HEAD_MAX_WIDTH + startPadding + endPadding).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SettingsSectionTitle(
                modifier = Modifier.weight(1f),
                text = lastTitle[0],
                contentPadding = PaddingValues(
                    start = startPadding,
                    end = if (action == null) endPadding else 0.dp,
                    top = 16.dp,
                    bottom = 8.dp,
                ),
            )
            if (action != null) Box(modifier = Modifier.padding(end = endPadding)) { action() }
        }
    }
    content()
}
