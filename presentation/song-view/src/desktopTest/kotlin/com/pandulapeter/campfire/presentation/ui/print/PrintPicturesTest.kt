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

import com.pandulapeter.campfire.chordpro.svg.SvgPictureReader
import com.pandulapeter.campfire.presentation.ui.registerComposeUiRuntime
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import coil3.PlatformContext
import com.pandulapeter.campfire.presentation.ui.pictures.SongImageLoader
import com.pandulapeter.campfire.presentation.ui.pictures.SongImageSize
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.util.zip.Inflater
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toPixelMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlin.math.abs
import kotlin.math.roundToInt

/** A PDF page holding a photo, and one holding a missing picture's sentence, rasterized and encoded for real. */
internal class PrintPicturesTest {

    init {
        registerComposeUiRuntime()
    }

    /** A gradient from black to white, left to right, whose shades sixteen grays would band. */
    private val photo = ByteArrayOutputStream().also { output ->
        val image = BufferedImage(256, 64, BufferedImage.TYPE_INT_RGB)
        for (y in 0 until 64) for (x in 0 until 256) image.setRGB(x, y, Color(x, x, x).rgb)
        ImageIO.write(image, "png", output)
    }.toByteArray()

    private class Library(private val pictures: Map<String, ByteArray>) : SongImageLoader {
        private val _sizes = MutableStateFlow(emptyMap<String, SongImageSize>())
        override val cacheKey = "test"
        override val sizes = _sizes
        override suspend fun loadSizes(names: Set<String>) = _sizes.update { sizes ->
            sizes + names.associateWith { name -> pictures[name]?.let { SongImageSize.Known(256, 64) } ?: SongImageSize.Missing }
        }
        override suspend fun loadImage(name: String) = pictures[name]
    }

    @Test fun `a page holding a photo is written in 256 grays with the photo's shades, a page without one in sixteen`() = runBlocking {
        val pictures = PrintPictures(Library(mapOf("photo.png" to photo)), PlatformContext.INSTANCE, this)
        val renderer = PrintRenderer(TextMeasurer(createFontFamilyResolver(), LocaleList("en"), Density(1f), LayoutDirection.Ltr), pictures = pictures)
        val photoPage = PrintPage(texts = emptyList(), images = listOf(PrintImage("photo.png", x = 10f, y = 10f, width = 256f, height = 64f)))
        val textPage = PrintPage(texts = listOf(PrintText("Image not found: gone.jpg", 10f, 10f, PrintStyle(12f), isSelectable = false)))
        val bytes = renderer.pdfBytes(PrintDocument(width = 300f, height = 100f, pages = listOf(photoPage, textPage)), "Pictures")
        val text = String(bytes, Charsets.ISO_8859_1)
        assertEquals(listOf("8", "4"), Regex("""/BitsPerComponent (\d+)""").findAll(text).map { it.groupValues[1] }.toList())
        val photoPixels = inflate(imageStreams(bytes).first())
        // Three pixels a point: the photo's row through its middle, from its left edge to its right.
        val row = (10 + 32) * 3 * 900
        val shades = (30 until 30 + 256 * 3).map { photoPixels[row + it].toInt() and 255 }.toSet()
        assertTrue(shades.size > 100, "The photo printed in only ${shades.size} shades.")
    }

    @Test fun `the preview shows a colour photo in the grays the file holds`() = runBlocking {
        val red = ByteArrayOutputStream().also { output ->
            ImageIO.write(BufferedImage(256, 64, BufferedImage.TYPE_INT_RGB).apply { for (y in 0 until 64) for (x in 0 until 256) setRGB(x, y, Color.RED.rgb) }, "png", output)
        }.toByteArray()
        val pictures = PrintPictures(Library(mapOf("photo.png" to red)), PlatformContext.INSTANCE, CoroutineScope(coroutineContext + Job()))
        val renderer = PrintRenderer(TextMeasurer(createFontFamilyResolver(), LocaleList("en"), Density(1f), LayoutDirection.Ltr), pictures = pictures)
        val page = PrintPage(texts = emptyList(), images = listOf(PrintImage("photo.png", x = 10f, y = 10f, width = 256f, height = 64f)))
        val expected = printGray(Color.RED.rgb)
        // The photo is decoded beside the first draws, a pale box standing in its place until it is.
        withTimeout(10_000) {
            while (true) {
                val shown = previewPixel(renderer, page)
                val channels = listOf(shown.red, shown.green, shown.blue).map { (it * 255).roundToInt() }
                if (channels.all { abs(it - expected) <= 1 }) break
                assertTrue(channels.distinct().size == 1, "The preview showed the photo in colour: $channels.")
                delay(20)
            }
        }
    }

    @Test fun `the preview comes to show every picture of a page holding more than it keeps`() = runBlocking {
        val pictures = PrintPictures(Library(mapOf("photo.png" to photo)), PlatformContext.INSTANCE, CoroutineScope(coroutineContext + Job()))
        val images = List(30) { PrintImage("photo.png", x = 0f, y = 0f, width = 20f + it, height = 10f) }
        withTimeout(10_000) {
            while (images.map { pictures.previewPainterOf(it, pictureCount = images.size) }.any { it == null }) delay(5)
        }
    }

    @Test fun `a page draws a drawing it repeats without end only so many times`() {
        val renderer = PrintRenderer(TextMeasurer(createFontFamilyResolver(), LocaleList("en"), Density(1f), LayoutDirection.Ltr))
        val drawing = SvgPictureReader.read("<svg width=\"9\" height=\"9\">${"<path d=\"M0 0h9v9h-9z\"/>".repeat(1_000)}</svg>")
        fun shadeOfLast(count: Int): Int {
            val elsewhere = PrintImage(name = "", x = 0f, y = 0f, width = 1f, height = 1f, drawing = drawing)
            val last = PrintImage(name = "", x = 128f, y = 32f, width = 20f, height = 20f, drawing = drawing)
            return (previewPixel(renderer, PrintPage(texts = emptyList(), images = List(count - 1) { elsewhere } + last)).red * 255).roundToInt()
        }
        assertEquals(0, shadeOfLast(10))
        assertEquals(230, shadeOfLast(50))
    }

    /** The pixel in the middle of the picture of [page] as the preview draws it. */
    private fun previewPixel(renderer: PrintRenderer, page: PrintPage): androidx.compose.ui.graphics.Color {
        val bitmap = ImageBitmap(300, 100)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap), Size(300f, 100f)) { renderer.draw(this, page, scale = 1f) }
        return bitmap.toPixelMap()[138, 42]
    }

    private fun imageStreams(bytes: ByteArray): List<ByteArray> {
        val text = String(bytes, Charsets.ISO_8859_1)
        return Regex("""/Subtype /Image [^>]*/Length (\d+) >>\nstream\n""").findAll(text).map { match ->
            bytes.copyOfRange(match.range.last + 1, match.range.last + 1 + match.groupValues[1].toInt())
        }.toList()
    }

    private fun inflate(stream: ByteArray): ByteArray {
        val inflater = Inflater()
        inflater.setInput(stream)
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        while (!inflater.finished()) output.write(buffer, 0, inflater.inflate(buffer))
        inflater.end()
        return output.toByteArray()
    }
}
