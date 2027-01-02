/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import java.awt.image.BufferedImage
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * This opaque picture reduced to [targetWidth] by [targetHeight] pixels, each the average of all it covers, or itself
 * where that is no reduction. Compose's own scaling reads only the pixels next to each sampled point, at a
 * medium filter quality too, so a render drawn at a third of its size would lose some of the lines of a staff and keep others.
 */
internal fun ImageBitmap.reducedTo(targetWidth: Int, targetHeight: Int): ImageBitmap {
    if (targetWidth > width || targetHeight > height || (targetWidth == width && targetHeight == height)) return this
    val pixels = IntArray(width * height).also { readPixels(it) }
    val reduced = averageAreas(pixels = pixels, width = width, height = height, targetWidth = targetWidth, targetHeight = targetHeight)
    return BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_RGB)
        .apply { setRGB(0, 0, targetWidth, targetHeight, reduced, 0, targetWidth) }
        .toComposeImageBitmap()
}

/** The opaque [pixels] of a [width] by [height] picture averaged into [targetWidth] by [targetHeight], a pixel partly covered counting by its share. */
internal fun averageAreas(pixels: IntArray, width: Int, height: Int, targetWidth: Int, targetHeight: Int): IntArray {
    val columns = coverage(size = width, targetSize = targetWidth)
    val rows = coverage(size = height, targetSize = targetHeight)
    val result = IntArray(targetWidth * targetHeight) { OPAQUE }
    val narrowed = FloatArray(targetWidth * height)
    for (shift in intArrayOf(16, 8, 0)) {
        for (y in 0 until height) {
            for (x in 0 until targetWidth) {
                val column = columns[x]
                var sum = 0f
                for (i in column.weights.indices) sum += (pixels[y * width + column.start + i] shr shift and 0xFF) * column.weights[i]
                narrowed[y * targetWidth + x] = sum
            }
        }
        for (y in 0 until targetHeight) {
            val row = rows[y]
            for (x in 0 until targetWidth) {
                var sum = 0f
                for (i in row.weights.indices) sum += narrowed[(row.start + i) * targetWidth + x] * row.weights[i]
                result[y * targetWidth + x] = result[y * targetWidth + x] or (sum.roundToInt().coerceIn(0, 0xFF) shl shift)
            }
        }
    }
    return result
}

/** The pixels from [start] on that one reduced pixel covers along an axis, and the share of it each fills. */
private class Coverage(val start: Int, val weights: FloatArray)

private fun coverage(size: Int, targetSize: Int): List<Coverage> {
    val scale = size.toDouble() / targetSize
    return List(targetSize) { index ->
        val from = index * scale
        val to = from + scale
        val start = from.toInt()
        val end = ceil(to).toInt().coerceAtMost(size)
        Coverage(
            start = start,
            weights = FloatArray(end - start) { ((minOf(to, start + it + 1.0) - maxOf(from, (start + it).toDouble())) / scale).toFloat() },
        )
    }
}

private const val OPAQUE = 0xFF shl 24
