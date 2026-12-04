/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.formats.image

import com.pandulapeter.campfire.data.formats.zip.Crc32
/**
 * The place a photo was taken at, cut from its metadata (the EXIF GPS directory and the XMP GPS properties of a JPEG, PNG,
 * or WebP) by overwriting it where it stands. Nothing moves, so the picture's data, its orientation, and every offset
 * between its parts stay as they are.
 */
object ImageLocation {

    private const val EXIF_PREFIX = "Exif"
    private const val XMP_JPEG_PREFIX = "http://ns.adobe.com/xap/1.0/"
    private const val XMP_PNG_KEYWORD = "XML:com.adobe.xmp"

    /** [bytes] without the place, or [bytes] themselves where there is none or the metadata cannot be read. Never throws. */
    fun cutFrom(bytes: ByteArray): ByteArray {
        val patch = BytePatch(bytes)
        when (ImageFormats.signatureFormatOf(bytes)) {
            ImageFormat.JPEG -> cutFromJpeg(patch)
            ImageFormat.PNG -> cutFromPng(patch)
            ImageFormat.WEBP -> cutFromWebp(patch)
            ImageFormat.GIF, null -> Unit
        }
        return patch.result
    }

    private fun cutFromJpeg(patch: BytePatch) {
        val source = patch.source
        var offset = 2
        while (source.u8(offset) == 0xFF) {
            while (source.u8(offset) == 0xFF) offset++
            val marker = source.u8(offset)
            offset++
            if (JpegHeader.isStandalone(marker)) continue
            // The picture's data, its end, or no marker at all: no metadata follows.
            if (marker <= 0 || marker == 0xD9 || marker == 0xDA) return
            val length = source.u16be(offset)
            if (length < 2 || offset + length > source.size) return
            val start = offset + 2
            offset += length
            if (marker != 0xE1) continue
            if (source.startsWith(EXIF_PREFIX, offset = start)) {
                ExifLocation.cut(patch, start = start, end = offset)
            } else if (source.startsWith(XMP_JPEG_PREFIX, offset = start)) {
                XmpLocation.cut(patch, start = start, end = offset)
            }
        }
    }

    /** A changed chunk gets its checksum again, without which decoders refuse it. */
    private fun cutFromPng(patch: BytePatch) {
        val source = patch.source
        var offset = 8
        while (true) {
            val length = source.u32be(offset)
            val start = offset + 8
            if (length < 0 || start + length + 4 > source.size) return
            val end = start + length.toInt()
            val isChanged = when {
                source.startsWith("eXIf", offset = offset + 4) -> ExifLocation.cut(patch, start = start, end = end)
                source.startsWith("iTXt", offset = offset + 4) && source.startsWith(XMP_PNG_KEYWORD, offset = start) -> XmpLocation.cut(patch, start = start, end = end)
                else -> false
            }
            if (isChanged) {
                val checksum = Crc32.finish(Crc32.update(Crc32.INITIAL, patch.result, offset + 4, length.toInt() + 4))
                repeat(4) { patch.fill(end + it, end + it + 1, (checksum shr (24 - 8 * it)).toByte()) }
            }
            offset = end + 4
        }
    }

    private fun cutFromWebp(patch: BytePatch) {
        val source = patch.source
        var offset = 12
        while (true) {
            val length = source.u32le(offset + 4)
            val start = offset + 8
            if (length < 0 || start + length > source.size) return
            val end = start + length.toInt()
            when {
                source.startsWith("EXIF", offset = offset) -> ExifLocation.cut(patch, start = start, end = end)
                source.startsWith("XMP ", offset = offset) -> XmpLocation.cut(patch, start = start, end = end)
            }
            // Chunks are padded to an even length.
            offset = end + end % 2
        }
    }
}
