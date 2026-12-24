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

import com.pandulapeter.campfire.data.formats.image.TestImages.ascii
import com.pandulapeter.campfire.data.formats.image.TestImages.bytes
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class ImageDataTest {

    private val whole = mapOf(
        "PNG" to TestImages.png(640, 480).let { png ->
            val end = png.bytes.size - PNG_END_SIZE
            val data = bytes(0, 0, 0, 8) + ascii("IDAT") + ByteArray(8) + ByteArray(4)
            TestImage(bytes = png.bytes.copyOf(end) + data + png.bytes.copyOfRange(end, png.bytes.size), headerEnd = png.headerEnd)
        },
        "WebP" to TestImages.webpLossy(640, 480),
        "JPEG" to TestImages.jpeg(640, 480, segments = TestImages.segment(0xE0, ByteArray(40))),
        "GIF" to TestImage(
            bytes = ascii("GIF89a") + bytes(64, 1, 200, 0, 0x80, 0, 0) + ByteArray(6) + bytes(0x21, 0xF9, 4, 0, 0, 0, 0, 0) +
                bytes(0x2C, 0, 0, 0, 0, 64, 1, 200, 0, 0, 2, 2, 0x4C, 0x01, 0, 0x3B),
            headerEnd = 10,
        ),
    )

    @Test
    fun `a whole picture is not cut off nor is one with something written after it`() = whole.forEach { (format, image) ->
        assertFalse(ImageData.isCutOff(image.bytes), format)
        assertFalse(ImageData.isCutOff(image.bytes + ByteArray(20)), "$format with more after it")
    }

    @Test
    fun `a picture that ends right after its header is cut off`() = whole.forEach { (format, image) ->
        assertEquals(true, ImageData.isCutOff(image.bytes.copyOf(image.headerEnd)), format)
    }

    @Test
    fun `a PNG or WebP is cut off wherever its data ends`() {
        val png = whole.getValue("PNG").bytes
        for (size in 8 until png.size - PNG_END_SIZE) assertEquals(true, ImageData.isCutOff(png.copyOf(size)), "PNG of $size bytes")
        val webp = whole.getValue("WebP").bytes
        for (size in 12 until webp.size) assertEquals(true, ImageData.isCutOff(webp.copyOf(size)), "WebP of $size bytes")
    }

    @Test
    fun `a picture missing only its end mark is not cut off`() {
        assertFalse(ImageData.isCutOff(whole.getValue("PNG").bytes.dropLast(PNG_END_SIZE).toByteArray()))
        assertFalse(ImageData.isCutOff(whole.getValue("JPEG").bytes.dropLast(2).toByteArray()))
        assertFalse(ImageData.isCutOff(whole.getValue("GIF").bytes.dropLast(1).toByteArray()))
    }

    @Test
    fun `what is no picture is not cut off and nothing throws`() {
        assertFalse(ImageData.isCutOff("{title: House}".encodeToByteArray()))
        assertFalse(ImageData.isCutOff(ByteArray(0)))
        val random = Random(7)
        whole.values.forEach { image ->
            repeat(2_000) {
                val changed = image.bytes.copyOf()
                repeat(3) { changed[random.nextInt(changed.size)] = random.nextInt().toByte() }
                ImageData.isCutOff(changed)
            }
        }
    }

    private companion object {

        /** The `IEND` chunk's: a length, the name, and a checksum. */
        const val PNG_END_SIZE = 12
    }
}
