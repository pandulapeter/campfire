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

import com.pandulapeter.campfire.data.formats.image.ImageFormat

/**
 * The encodings a picture of [source] format is tried in, in order, each tried only where the one before came out over
 * the limit: a PNG first where the picture came as a PNG, GIF, or WebP, which may hold transparency or line art, then a
 * JPEG (a photo's natural format, the PNG's transparency flattened onto white), then smaller and smaller JPEGs. Bounded,
 * so a picture no attempt fits stays refused rather than shrinking to a thumbnail.
 */
fun pictureAttemptsFor(source: ImageFormat?): List<PictureAttempt> {
    val jpegs = listOf(
        PictureAttempt(encoding = PictureEncoding.JPEG, quality = JPEG_QUALITY, scale = 1f),
        PictureAttempt(encoding = PictureEncoding.JPEG, quality = JPEG_QUALITY, scale = SMALLER),
        PictureAttempt(encoding = PictureEncoding.JPEG, quality = LOWER_JPEG_QUALITY, scale = SMALLER),
        PictureAttempt(encoding = PictureEncoding.JPEG, quality = LOWER_JPEG_QUALITY, scale = SMALLER * SMALLER),
    )
    val isLossless = source == ImageFormat.PNG || source == ImageFormat.GIF || source == ImageFormat.WEBP
    return if (isLossless) listOf(PictureAttempt(encoding = PictureEncoding.PNG, quality = 1f, scale = 1f)) + jpegs else jpegs
}

private const val JPEG_QUALITY = 0.85f
private const val LOWER_JPEG_QUALITY = 0.8f
private const val SMALLER = 0.75f
