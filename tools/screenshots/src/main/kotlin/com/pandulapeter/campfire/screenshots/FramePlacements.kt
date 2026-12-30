/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import androidx.compose.ui.unit.Dp

/** A frame to place: its [kind] and its screen's [aspect], width over height. */
internal class FrameShape(
    val kind: FrameKind,
    val aspect: Float,
) {
    /** The whole frame's height per unit of its width. */
    val heightPerWidth get() = frameHeightPerScreenWidth(kind = kind, aspect = aspect) / frameWidthPerScreenWidth(kind = kind, aspect = aspect)
}

/** Where a whole frame goes on its canvas, and how wide it is. */
internal class FramePlacement(
    val x: Dp,
    val y: Dp,
    val width: Dp,
)

/**
 * Where [screens], the one at the back first, go on a canvas of [width] by [height] from [top] down. One stands centered,
 * as large as fits, a phone running a little off the bottom. Two of a kind overlap, the back one at the top left and the
 * front one at the bottom right, each showing enough of itself to be read. A phone in front of another kind of device
 * stands at the right over a larger one, which runs off an upright canvas. Where [isRightToLeft], left and right are
 * swapped, since what is covered or runs off would otherwise be the side such a language's screens start at.
 */
internal fun framePlacements(screens: List<FrameShape>, width: Dp, height: Dp, top: Dp, isRightToLeft: Boolean): List<FramePlacement> {
    val placements = leftToRightPlacements(screens = screens, width = width, height = height, top = top)
    return if (isRightToLeft) placements.map { FramePlacement(x = width - it.x - it.width, y = it.y, width = it.width) } else placements
}

private fun leftToRightPlacements(screens: List<FrameShape>, width: Dp, height: Dp, top: Dp): List<FramePlacement> {
    val isWide = width > height
    val margin = minOf(width, height) * 0.027f
    val room = height - top - margin
    fun FrameShape.fitted(maxWidth: Dp, maxHeight: Dp) = minOf(maxWidth, maxHeight / heightPerWidth)
    if (screens.size == 1) {
        val shape = screens.single()
        val frameWidth = shape.fitted(maxWidth = width * if (isWide) 0.94f else 0.833f, maxHeight = if (shape.kind == FrameKind.PHONE) (height - top) * 1.04f else room)
        return listOf(FramePlacement(x = (width - frameWidth) / 2, y = top, width = frameWidth))
    }
    val (back, front) = screens
    val isMixed = front.kind == FrameKind.PHONE && back.kind != FrameKind.PHONE
    val backWidth = when {
        !isMixed -> back.fitted(maxWidth = width * if (isWide) 0.57f else 0.65f, maxHeight = room * if (isWide) 0.76f else 0.81f)
        isWide -> back.fitted(maxWidth = width * 0.78f, maxHeight = room)
        else -> width * 1.44f
    }
    val frontWidth = when {
        !isMixed -> front.fitted(maxWidth = width * if (isWide) 0.57f else 0.65f, maxHeight = room * if (isWide) 0.76f else 0.81f)
        else -> front.fitted(maxWidth = width * 0.576f, maxHeight = room * if (isWide) 0.86f else 0.72f)
    }
    // Two devices that would leave the canvas's sides empty are drawn together towards its middle instead.
    val span = minOf(width - margin * 2, if (isMixed) width else (backWidth + frontWidth) * 0.96f)
    val left = (width - span) / 2
    return listOf(
        FramePlacement(x = if (isMixed) margin * 1.7f else left, y = top, width = backWidth),
        FramePlacement(
            x = if (isMixed) width - margin * 1.7f - frontWidth else left + span - frontWidth,
            y = height - margin - frontWidth * front.heightPerWidth,
            width = frontWidth,
        ),
    )
}

/** How wide the whole frame of [kind] is per unit of its screen's width: a laptop's base is 12% wider than its lid. */
internal fun frameWidthPerScreenWidth(kind: FrameKind, aspect: Float) =
    (1f + (kind.bezel + RIM) * 2 * longPerWidth(aspect)) * if (kind == FrameKind.LAPTOP) 1.12f else 1f

/** How tall the whole frame of [kind] is per unit of its screen's width, a laptop's base included. */
internal fun frameHeightPerScreenWidth(kind: FrameKind, aspect: Float) =
    1f / aspect + ((kind.bezel + RIM) * 2 + kind.baseHeight) * longPerWidth(aspect)

/** The screen's longer side per unit of its width, which every measurement of a frame is a share of. */
private fun longPerWidth(aspect: Float) = if (aspect >= 1f) 1f else 1f / aspect
