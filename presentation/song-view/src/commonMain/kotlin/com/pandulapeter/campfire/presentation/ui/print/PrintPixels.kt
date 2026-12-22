/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.print

/** How the pixels of a page are written into a PDF, each kind of page in as few bits as it can do with. */
internal enum class PrintPixels(val colorSpace: String, val bitsPerComponent: Int) {

    /** Text and lines alone. */
    SIXTEEN_GRAYS("DeviceGray", 4),

    /** A page holding a picture, whose shades sixteen would band. */
    GRAYS("DeviceGray", 8),

    /** A page holding a drawing. */
    COLORS("DeviceRGB", 8);

    /** The bytes a row of [width] pixels takes. */
    fun rowBytes(width: Int) = when (this) {
        SIXTEEN_GRAYS -> printRowBytes(width)
        GRAYS -> width
        COLORS -> 3 * width
    }

    /** Packs [rows] rows of ARGB [pixels] into [packed] from row [firstRow] on. */
    fun pack(pixels: IntArray, width: Int, rows: Int, packed: ByteArray, firstRow: Int) = when (this) {
        SIXTEEN_GRAYS -> packPrintRows(pixels, width, rows, packed, firstRow)
        GRAYS -> packGrayRows(pixels, width, rows, packed, firstRow)
        COLORS -> packColorRows(pixels, width, rows, packed, firstRow)
    }

    companion object {
        fun of(page: PrintPage) = if (page.marks.isNotEmpty()) COLORS else if (page.images.isNotEmpty()) GRAYS else SIXTEEN_GRAYS
    }
}

/** The bytes a row of [width] pixels takes at four bits a pixel: every row starts on a byte boundary. */
internal fun printRowBytes(width: Int) = (width + 1) / 2

/**
 * Packs [rows] rows of ARGB [pixels] into [packed] from row [firstRow] on, two pixels a byte with the first one in the
 * high nibble and an odd row's last low nibble white. Each gray is rounded to the nearest of the sixteen levels, since
 * dropping the low bits would turn every pixel from 240 to 254 white and darken the mid-grays of antialiased edges.
 */
internal fun packPrintRows(pixels: IntArray, width: Int, rows: Int, packed: ByteArray, firstRow: Int) {
    val rowBytes = printRowBytes(width)
    for (row in 0 until rows) {
        val source = row * width
        val target = (firstRow + row) * rowBytes
        for (column in 0 until rowBytes) {
            val high = printLevel(pixels[source + 2 * column])
            val low = if (2 * column + 1 < width) printLevel(pixels[source + 2 * column + 1]) else 15
            packed[target + column] = (high shl 4 or low).toByte()
        }
    }
}

/**
 * Packs [rows] rows of ARGB [pixels] into [packed] from row [firstRow] on, a byte a pixel: the 256 grays of a page holding
 * a picture, whose shades sixteen would band.
 */
internal fun packGrayRows(pixels: IntArray, width: Int, rows: Int, packed: ByteArray, firstRow: Int) {
    for (row in 0 until rows) {
        val source = row * width
        val target = (firstRow + row) * width
        for (column in 0 until width) packed[target + column] = printGray(pixels[source + column]).toByte()
    }
}

/** The nearest of the sixteen grays a 4-bit image holds, 0 black and 15 white. */
private fun printLevel(argb: Int) = (printGray(argb) * 15 + 127) / 255

/** Packs [rows] rows of ARGB [pixels] into [packed] from row [firstRow] on, a byte for each of a pixel's red, green, and blue. */
internal fun packColorRows(pixels: IntArray, width: Int, rows: Int, packed: ByteArray, firstRow: Int) {
    var target = firstRow * width * 3
    for (index in 0 until rows * width) {
        val argb = pixels[index]
        packed[target++] = (argb shr 16).toByte()
        packed[target++] = (argb shr 8).toByte()
        packed[target++] = argb.toByte()
    }
}
