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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntOffset
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_chart
import com.pandulapeter.campfire.presentation.resources.backing_style
import com.pandulapeter.campfire.presentation.ui.components.list.placedLayer
import kotlinx.coroutines.launch

/**
 * The Backing screen's pinned titles, drawn over its page and under its transport: the copies of the two
 * [PinnedPartTitle]s, placed where the [titles] say as the page scrolls. They are outside the page, since the page
 * fades out under them, and have nothing behind them, a list's section headers having none either. Only the titles'
 * places in the page are read out, so these say nothing.
 */
@Composable
internal fun PinnedPartTitlesOverlay(
    titles: PinnedPartTitles,
    contentPadding: PaddingValues,
) = Box(modifier = Modifier.clearAndSetSemantics {}) {
    val scope = rememberCoroutineScope()
    val layoutDirection = LocalLayoutDirection.current
    val startPadding = contentPadding.calculateStartPadding(layoutDirection) + PART_TITLE_MARGIN
    val endPadding = contentPadding.calculateEndPadding(layoutDirection) + PART_TITLE_MARGIN
    PinnedPartTitle(
        modifier = Modifier
            .placedLayer(read = { titles.placement }) { placement ->
                translationY = placement.styleTop.toFloat()
                alpha = placement.styleOpacity
            }
            .then(titles.scrollsPage),
        text = stringResource(Res.string.backing_style),
        startPadding = startPadding,
        endPadding = endPadding,
        state = titles.style,
        isCopy = true,
        onClick = { scope.launch { titles.scrollToStyle() } },
    )
    PinnedPartTitle(
        modifier = Modifier
            .offset { IntOffset(0, titles.placement.chartTop.coerceAtMost(OUT_OF_SIGHT)) }
            // Drawn or not rather than faded by a layer, which the web build does not draw again for its alpha alone.
            .drawWithContent { if (titles.placement.isChartPinned) drawContent() }
            .then(titles.scrollsPage),
        text = stringResource(Res.string.backing_chart),
        startPadding = startPadding,
        endPadding = endPadding,
        state = titles.chart,
        isCopy = true,
        onClick = { scope.launch { titles.scrollToChart() } },
    )
}

/** Where the chart's copy is placed while the chart's place is unknown or far below: no offset may be near the largest `Int`. */
private const val OUT_OF_SIGHT = 1 shl 20
