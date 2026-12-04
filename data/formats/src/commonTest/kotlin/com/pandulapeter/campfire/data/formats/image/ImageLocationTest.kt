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
import com.pandulapeter.campfire.data.formats.image.TestImages.exif
import com.pandulapeter.campfire.data.formats.image.TestImages.segment
import com.pandulapeter.campfire.data.formats.zip.Crc32
import com.pandulapeter.campfire.data.formats.zip.Mutator
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class ImageLocationTest {

    @Test
    fun `a JPEG loses its place and keeps its orientation and every other byte`() {
        for (isLittleEndian in listOf(true, false)) {
            val tiff = exifWithPlace(orientation = 6, isLittleEndian = isLittleEndian)
            val photo = jpeg(ascii("Exif") + bytes(0, 0) + tiff)
            val cut = ImageLocation.cutFrom(photo)
            assertContentEquals(jpeg(ascii("Exif") + bytes(0, 0) + tiff.withoutPlace()), cut, "Little endian: $isLittleEndian")
            assertEquals(ImageInfo(ImageFormat.JPEG, 3024, 4032), ImageInfo.of(cut))
            assertSame(cut, ImageLocation.cutFrom(cut))
        }
    }

    @Test
    fun `a WebP loses its place with or without the prefix`() {
        val tiff = exifWithPlace(orientation = 1, isLittleEndian = false)
        for (prefix in listOf(ByteArray(0), ascii("Exif") + bytes(0, 0))) {
            assertContentEquals(webp("EXIF", prefix + tiff.withoutPlace()), ImageLocation.cutFrom(webp("EXIF", prefix + tiff)))
        }
    }

    @Test
    fun `a PNG loses its place and has the right checksum`() {
        val tiff = exifWithPlace(orientation = 1, isLittleEndian = true)
        assertContentEquals(png("eXIf", tiff.withoutPlace()), ImageLocation.cutFrom(png("eXIf", tiff)))
    }

    @Test
    fun `the place in XMP is blanked as attributes and as elements`() {
        val packet = "<rdf:Description tiff:Make=\"Phone\" exif:GPSLatitude=\"47,29.9N\" exif:GPSLongitude = '19,2.4E' xmp:Rating=\"5\">" +
            "<exif:GPSAltitude>120/1</exif:GPSAltitude><exif:GPSMapDatum/><dc:title>exif:GPS</dc:title></rdf:Description>"
        val expected = packet.replace(Regex("exif:GPSL\\w+ ?= ?(\"[^\"]*\"|'[^']*')|<exif:GPSAlt.*Datum/>")) { " ".repeat(it.value.length) }
        assertFalse("47,29" in expected || "19,2" in expected || "120/1" in expected)
        val jpegPrefix = "http://ns.adobe.com/xap/1.0/\u0000"
        val pngPrefix = "XML:com.adobe.xmp\u0000\u0000\u0000\u0000\u0000"
        assertContentEquals(jpeg(ascii(jpegPrefix + expected)), ImageLocation.cutFrom(jpeg(ascii(jpegPrefix + packet))))
        assertContentEquals(png("iTXt", ascii(pngPrefix + expected)), ImageLocation.cutFrom(png("iTXt", ascii(pngPrefix + packet))))
        assertContentEquals(webp("XMP ", ascii(expected)), ImageLocation.cutFrom(webp("XMP ", ascii(packet))))
    }

    @Test
    fun `a picture without a place and a file that is no picture stay as they are`() {
        val files = listOf(
            TestImages.png(640, 480).bytes,
            TestImages.gif(640, 480).bytes,
            TestImages.webpLossy(640, 480).bytes,
            TestImages.jpeg(640, 480).bytes,
            TestImages.jpeg(640, 480, segments = exif(orientation = 8, isLittleEndian = true)).bytes,
            ascii("{title: A song about exif:GPSLatitude=\"1\"}"),
            ByteArray(0),
        )
        files.forEach { assertSame(it, ImageLocation.cutFrom(it)) }
    }

    @Test
    fun `a cut off picture keeps its length and its picture data`() {
        val photo = jpeg(ascii("Exif") + bytes(0, 0) + exifWithPlace(orientation = 6, isLittleEndian = true))
        for (length in photo.indices) assertEquals(length, ImageLocation.cutFrom(photo.copyOf(length)).size)
    }

    @Test
    fun `a place claimed to lie over the orientation leaves it alone`() {
        val tiff = exifWithPlace(orientation = 6, isLittleEndian = true)
        // The pointer to the place, then the place's own values, sent into the main directory.
        for (pointer in listOf(GPS_POINTER, GPS_DIRECTORY + 2 + 12 + 8)) {
            val hostile = tiff.copyOf().also { it[pointer] = 8 }
            val cut = ImageLocation.cutFrom(jpeg(ascii("Exif") + bytes(0, 0) + hostile))
            assertEquals(ImageInfo(ImageFormat.JPEG, 3024, 4032), ImageInfo.of(cut))
        }
    }

    @Test
    fun `damaged metadata never throws and never reaches the picture data`() {
        val random = Random(8)
        val metadata = ascii("Exif") + bytes(0, 0) + exifWithPlace(orientation = 6, isLittleEndian = false)
        repeat(5_000) {
            val damaged = metadata.copyOf().also { bytes -> repeat(3) { bytes[random.nextInt(6, bytes.size)] = random.nextInt().toByte() } }
            val photo = jpeg(damaged)
            val cut = ImageLocation.cutFrom(photo)
            assertEquals(photo.size, cut.size)
            val dataStart = 2 + 4 + metadata.size
            assertTrue(photo.drop(dataStart) == cut.drop(dataStart))
        }
        val photos = listOf(jpeg(metadata), png("eXIf", metadata), webp("EXIF", metadata))
        photos.forEach { photo -> repeat(2_000) { ImageLocation.cutFrom(Mutator(seed = 8).mutate(photo)) } }
    }

    /** EXIF data as a phone writes it: the make, the orientation, and the place, whose latitude stands before the make. */
    private fun exifWithPlace(orientation: Int, isLittleEndian: Boolean): ByteArray {
        fun u16(value: Int) = bytes(value shr 8, value).also { if (isLittleEndian) it.reverse() }
        fun u32(value: Int) = bytes(value ushr 24, value shr 16, value shr 8, value).also { if (isLittleEndian) it.reverse() }
        val main = u16(3) + u16(0x010F) + u16(2) + u32(6) + u32(GPS_END) + u16(0x0112) + u16(3) + u32(1) + u16(orientation) + u16(0) +
            u16(0x8825) + u16(4) + u32(1) + u32(GPS_DIRECTORY) + u32(0)
        val place = u16(2) + u16(1) + u16(2) + u32(2) + ascii("N") + bytes(0, 0, 0) + u16(2) + u16(5) + u32(3) + u32(GPS_DIRECTORY + 30) + u32(0)
        return ascii(if (isLittleEndian) "II" else "MM") + u16(42) + u32(8) + main + place + ByteArray(24) { 7 } + ascii("Phone") + bytes(0)
    }

    private fun ByteArray.withoutPlace() = copyOf().also { it.fill(0, GPS_DIRECTORY, GPS_END) }

    private fun jpeg(metadata: ByteArray) = TestImages.jpeg(4032, 3024, segments = segment(0xE1, metadata)).bytes

    private fun png(type: String, data: ByteArray): ByteArray {
        val png = TestImages.png(640, 480).bytes
        val chunk = ascii(type) + data
        return png.copyOf(PNG_HEADER_SIZE) + u32be(data.size) + chunk + u32be(Crc32.of(chunk).toInt()) + png.copyOfRange(PNG_HEADER_SIZE, png.size)
    }

    private fun webp(type: String, data: ByteArray) =
        TestImages.webpExtended(640, 480).bytes + ascii(type) + u32be(data.size).reversedArray() + data + ByteArray(data.size % 2)

    private fun u32be(value: Int) = bytes(value ushr 24, value shr 16, value shr 8, value)

    private companion object {
        const val GPS_POINTER = 8 + 2 + 2 * 12 + 8
        const val GPS_DIRECTORY = 8 + 2 + 3 * 12 + 4
        const val GPS_END = GPS_DIRECTORY + 30 + 24
        const val PNG_HEADER_SIZE = 33
    }
}
