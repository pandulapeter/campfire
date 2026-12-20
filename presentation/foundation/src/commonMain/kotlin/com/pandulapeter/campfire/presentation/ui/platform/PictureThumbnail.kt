/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

import com.pandulapeter.campfire.data.formats.image.ImageInfo

/**
 * A small JPEG of the picture [bytes] hold, its shorter side brought down to the first of [sides] (in pixels, the largest
 * first) it comes out within [maxBytes] at and never made larger, or null where it is no picture this can read or it does
 * so at none. Runs away from the main thread.
 */
suspend fun pictureThumbnail(bytes: ByteArray, sides: List<Int>, maxBytes: Long): ByteArray? {
    val info = ImageInfo.of(bytes) ?: return null
    return reencodePicture(
        bytes = bytes,
        attempts = sides.map { side -> PictureAttempt(encoding = PictureEncoding.JPEG, quality = THUMBNAIL_QUALITY, scale = thumbnailScale(info.width, info.height, side)) },
        maxBytes = maxBytes,
    )
}

/**
 * How far a picture of [width] by [height] pixels is scaled for its thumbnail, as a [PictureAttempt.scale] of the size the
 * re-encoder fits it to: its shorter side down to [side], since a thumbnail is cropped to a square, and never up.
 */
internal fun thumbnailScale(width: Int, height: Int, side: Int): Float {
    val fitted = reencodedSizeOf(width, height)
    return minOf(1f, side.toFloat() / minOf(fitted.width, fitted.height))
}

private const val THUMBNAIL_QUALITY = 0.85f
