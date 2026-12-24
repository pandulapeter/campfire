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

/** The part of a picture's file past its header, walked by the lengths it declares and never decoded. */
object ImageData {

    /**
     * Whether the picture [bytes] holds ends before the data its header promises, as a broken download leaves one, so that
     * decoders, which fail on none of these, would draw it blank or in part. Of a JPEG and a GIF, which say nothing of how much
     * data is to come and are often written without their end mark, only one that ends before any of it is cut off: the
     * rest is shown as far as it goes. False for anything that is not one of the four formats. Never throws.
     */
    fun isCutOff(bytes: ByteArray): Boolean {
        val file = HeaderBytes(bytes, limit = bytes.size)
        return when (ImageFormats.signatureFormatOf(bytes)) {
            ImageFormat.PNG -> isPngCutOff(file)
            ImageFormat.JPEG -> isJpegCutOff(file)
            ImageFormat.GIF -> isGifCutOff(file)
            ImageFormat.WEBP -> 8 + file.u32le(4) > file.size
            null -> false
        }
    }

    /**
     * Its chunks (a length, a name, the data, and a checksum) run up to the one called `IEND`. A file whose chunks are all
     * whole and which lacks only that one is shown as any other.
     */
    private fun isPngCutOff(file: HeaderBytes): Boolean {
        var offset = 8L
        var hasData = false
        while (offset + 8 <= file.size) {
            if (file.startsWith("IEND", offset = offset.toInt() + 4)) return false
            if (file.startsWith("IDAT", offset = offset.toInt() + 4)) hasData = true
            offset += 12 + file.u32be(offset.toInt())
        }
        return !hasData || offset > file.size
    }

    /** The marker segments run up to the start of the first scan (`SOS`), whose data follows its own header. */
    private fun isJpegCutOff(file: HeaderBytes): Boolean {
        var offset = 2
        while (offset < file.size) {
            if (file.u8(offset) != 0xFF) return false
            while (file.u8(offset) == 0xFF) offset++
            val marker = file.u8(offset)
            offset++
            if (JpegHeader.isStandalone(marker)) continue
            val length = file.u16be(offset)
            if (length in 0..1) return false
            offset += length
            if (length < 0 || marker == 0xDA) return length < 0 || offset >= file.size
        }
        return true
    }

    /** The blocks run up to the first picture, past the extensions before it; only one that ends inside those is cut off. */
    private fun isGifCutOff(file: HeaderBytes): Boolean {
        fun colorTableSize(flags: Int) = if (flags and 0x80 != 0) 3 shl ((flags and 7) + 1) else 0
        if (file.size < GIF_HEADER_SIZE) return true
        var offset = GIF_HEADER_SIZE + colorTableSize(file.u8(10))
        while (offset < file.size) {
            when (file.u8(offset)) {
                0x21 -> {
                    offset += 2
                    while (file.u8(offset) > 0) offset += 1 + file.u8(offset)
                    offset++
                }
                // The picture's place and size, its own colors, the code size, and then its data.
                0x2C -> return offset + 9 >= file.size || offset + 11 + colorTableSize(file.u8(offset + 9)) >= file.size
                else -> return false
            }
        }
        return true
    }

    /** The signature, the screen's size, and three bytes on its colors. */
    private const val GIF_HEADER_SIZE = 13
}
