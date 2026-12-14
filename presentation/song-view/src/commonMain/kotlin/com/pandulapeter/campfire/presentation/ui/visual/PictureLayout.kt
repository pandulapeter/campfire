/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

/**
 * The sizes a picture's sheet offers: its own (no width, height, or scale written, the song view fitting it to the
 * column), or a share of the column's width, which the song view honours on every screen and in the PDF alike.
 */
internal enum class PictureSize(val width: String?) {
    AUTOMATIC(null),
    SMALL("25%"),
    MEDIUM("50%"),
    LARGE("75%"),
}

/** Where a picture's sheet stands it in its column, by its `align`, written only away from ChordPro's own centre. */
internal enum class PictureAlignment(val align: String?) {
    LEFT("left"),
    CENTER(null),
    RIGHT("right"),
}

/** The [PictureSize] a picture's [attributes] are written in, or null for a size written by hand that none of them is. */
internal fun pictureSizeOf(attributes: Map<String, String>): PictureSize? {
    if ("height" in attributes || "scale" in attributes) return null
    return PictureSize.entries.firstOrNull { it.width == attributes["width"]?.replace(" ", "") }
}

/** What [size] writes: its width alone, any height or scale written by hand taken out, which would size it otherwise. */
internal fun pictureSizeChanges(size: PictureSize): Map<String, String?> = mapOf("width" to size.width, "height" to null, "scale" to null)

/** The [PictureAlignment] of a picture's [attributes], as the song view reads them, the old `center` flag included. */
internal fun pictureAlignmentOf(attributes: Map<String, String>): PictureAlignment = when (attributes["align"]?.lowercase()) {
    "left" -> PictureAlignment.LEFT
    "right" -> PictureAlignment.RIGHT
    "center" -> PictureAlignment.CENTER
    else -> if (attributes["center"]?.trim()?.lowercase() in setOf("0", "false")) PictureAlignment.LEFT else PictureAlignment.CENTER
}

/** What [alignment] writes: its `align`, the old `center` flag taken out, which the song view would read over it. */
internal fun pictureAlignmentChanges(alignment: PictureAlignment): Map<String, String?> = mapOf("align" to alignment.align, "center" to null)
