/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.settingsPage

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import com.pandulapeter.campfire.presentation.ui.components.EDGE_FADE_SIZE
import kotlin.math.roundToInt

/**
 * A [SettingsSection] whose title is pinned ([StickySectionTitles]) by a [PinnedTitleSection]. The title paints the
 * page's color behind itself and fades it out below, as strongly as rows have been scrolled under it, so the rows are
 * gone under the title and fade in below it; pushed out by the section's end, its words fade as they go (a painted
 * backdrop needs a painted leaving).
 */
@Composable
internal fun StickySettingsSection(
    modifier: Modifier = Modifier,
    title: String,
    titlePadding: PaddingValues,
    titles: StickySectionTitles,
    content: @Composable ColumnScope.() -> Unit,
) {
    val density = LocalDensity.current
    PinnedTitleSection(
        modifier = modifier,
        scrollState = titles.scrollState,
        viewport = { titles.viewport },
        pinTop = { with(density) { titles.pinTop.roundToPx() } },
        title = { titleModifier, place ->
            SettingsSectionTitle(
                modifier = titleModifier.stickyTitleBackdrop(titles = titles, place = place),
                text = title,
                contentPadding = titlePadding,
            )
        },
        content = content,
    )
}

/**
 * The backdrop of a pinned title: the page's color behind the title and the room the page keeps above it, and fading
 * out below it, over the rows scrolled under it, and the same color over its words as it leaves. Painted, as the page's top fade is, rather than masked.
 */
private fun Modifier.stickyTitleBackdrop(
    titles: StickySectionTitles,
    place: PinnedTitlePlace,
) = drawWithCache {
    val fadeHeight = EDGE_FADE_SIZE.toPx()
    val roomAbove = titles.topRoomPixels(this).toFloat()
    val fade = Brush.verticalGradient(
        colors = listOf(titles.backgroundColor, titles.backgroundColor.copy(alpha = 0f)),
        startY = size.height,
        endY = size.height + fadeHeight,
    )
    onDrawWithContent {
        val strength = stickyTitleBackdropStrength(scrolledPast = place.scrolledPast, fadeHeight = fadeHeight)
        if (strength > 0f) {
            drawRect(color = titles.backgroundColor, topLeft = Offset(0f, -roomAbove), size = Size(size.width, size.height + roomAbove), alpha = strength)
            drawRect(brush = fade, topLeft = Offset(0f, size.height), size = Size(size.width, fadeHeight), alpha = strength)
        }
        drawContent()
        val leaving = stickyTitleLeaving(scrolledPast = place.scrolledPast, travel = place.travel, titleHeight = size.height.roundToInt())
        if (leaving > 0f) drawRect(color = titles.backgroundColor, alpha = leaving)
    }
}
