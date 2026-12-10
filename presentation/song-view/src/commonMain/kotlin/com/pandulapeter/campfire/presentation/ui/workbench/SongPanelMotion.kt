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

import androidx.compose.animation.core.Animatable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * How a song's head (its card and groove) travels between the top of the song and the side panel of a wide window
 * ([SongVisualLayout]), staged rather than crossfaded: what leaves fades out where it stands ([headAlpha] in the song,
 * [panelAlpha] in the panel), then everything glides by position on one spring ([glide], 0 with no panel, 1 with it:
 * the panel growing in from the end edge, the head's room in the song closing and the song rising into the transport's),
 * then what arrives fades in. Starts where it already is, so that a window opened wide draws its panel on its first frame.
 */
@Stable
internal class SongPanelMotion(isPanel: Boolean) {
    val headAlpha = Animatable(if (isPanel) 0f else 1f)
    val glide = Animatable(if (isPanel) 1f else 0f)
    val panelAlpha = Animatable(if (isPanel) 1f else 0f)
}

/** A [SongPanelMotion] travelling to [isPanel] whenever it changes, a change midway turning back from where it is. */
@Composable
internal fun rememberSongPanelMotion(isPanel: Boolean): SongPanelMotion {
    val motion = remember { SongPanelMotion(isPanel) }
    val scheme = MaterialTheme.motionScheme
    LaunchedEffect(isPanel) {
        if (isPanel) {
            motion.headAlpha.animateTo(0f, scheme.fastEffectsSpec())
            motion.glide.animateTo(1f, scheme.defaultSpatialSpec())
            motion.panelAlpha.animateTo(1f, scheme.defaultEffectsSpec())
        } else {
            motion.panelAlpha.animateTo(0f, scheme.fastEffectsSpec())
            motion.glide.animateTo(0f, scheme.defaultSpatialSpec())
            motion.headAlpha.animateTo(1f, scheme.defaultEffectsSpec())
        }
    }
    return motion
}

/**
 * Lays this out [shown] of its height (read as it lays out, so a glide moves what follows without composing anything),
 * clipped: the head's room in the song closing as it travels into the panel, by position alone, its content never
 * reflowing.
 */
internal fun Modifier.shownOfItsHeight(shown: () -> Float) = clipToBounds().layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, (placeable.height * shown().coerceIn(0f, 1f)).roundToInt()) { placeable.place(0, 0) }
}

/**
 * Lays this out [inset] lower, the room above it given up as the inset shrinks (read as it lays out): the song rising
 * into the transport's row as the transport becomes the panel's.
 */
internal fun Modifier.topInset(inset: () -> Dp) = layout { measurable, constraints ->
    val top = inset().coerceAtLeast(0.dp).roundToPx()
    val maxHeight = if (constraints.hasBoundedHeight) (constraints.maxHeight - top).coerceAtLeast(0) else constraints.maxHeight
    val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = maxHeight))
    layout(placeable.width, placeable.height + top) { placeable.place(0, top) }
}

/**
 * The side panel's width in a [windowWidth] window, its end inset aside: about a third of it, never narrower than the
 * card and the groove need nor wider than they use.
 */
internal fun songPanelWidthOf(windowWidth: Dp) = (windowWidth * SONG_PANEL_SHARE).coerceIn(SONG_PANEL_MIN_WIDTH, SONG_PANEL_MAX_WIDTH)

private const val SONG_PANEL_SHARE = 0.34f
private val SONG_PANEL_MIN_WIDTH = 360.dp
private val SONG_PANEL_MAX_WIDTH = 520.dp
