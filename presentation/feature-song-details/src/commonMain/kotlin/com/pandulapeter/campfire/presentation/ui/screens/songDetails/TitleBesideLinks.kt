/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints

/**
 * The app bar's [title] with the song's [links] at the end of its room, beside the key chip, where they stand still as a
 * setlist's titles of every length pass. The links take what the title leaves them ([linksMaxWidth]) and the title's
 * touch target the rest, so the empty part of the bar between them still opens the sheet. As tall as the title alone, the
 * links' touch targets reaching past it into the bar's own height, so the bar lays the title out as it would without them.
 */
@Composable
internal fun TitleBesideLinks(
    modifier: Modifier = Modifier,
    title: @Composable () -> Unit,
    links: @Composable () -> Unit,
) = Layout(
    modifier = modifier,
    contents = listOf(title, links),
) { (titleMeasurables, linksMeasurables), constraints ->
    val titleMeasurable = titleMeasurables.single()
    val linksPlaceable = linksMeasurables.singleOrNull()?.let { measurable ->
        val maxWidth = linksMaxWidth(
            room = constraints.maxWidth,
            titleWidth = titleMeasurable.maxIntrinsicWidth(constraints.maxHeight),
            minLinksWidth = MIN_LINKS_WIDTH.roundToPx(),
        )
        measurable.measure(Constraints(maxWidth = maxWidth))
    }
    val titlePlaceable = titleMeasurable.measure(constraints.copy(minWidth = 0, maxWidth = constraints.maxWidth - (linksPlaceable?.width ?: 0)))
    layout(constraints.maxWidth, titlePlaceable.height) {
        titlePlaceable.placeRelative(0, 0)
        linksPlaceable?.placeRelative(constraints.maxWidth - linksPlaceable.width, (titlePlaceable.height - linksPlaceable.height) / 2)
    }
}
