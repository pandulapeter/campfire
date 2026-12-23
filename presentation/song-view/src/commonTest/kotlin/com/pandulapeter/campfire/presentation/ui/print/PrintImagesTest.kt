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

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.pictures.ChordProSvgPictures
import com.pandulapeter.campfire.data.model.preferences.PrintSettings
import com.pandulapeter.campfire.presentation.ui.pictures.SongImageSize
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.songLayout.BREAK_OPPORTUNITY
import com.pandulapeter.campfire.presentation.ui.songLayout.PADDING_MARK
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class PrintImagesTest {
    private val labels = PrintLabels(
        "Key", "Transposition", "Capo", "Tempo", "$TEMPO_VALUE BPM", "Time", "Missing",
        DefaultSectionLabels(verse = "Verse", chorus = "Chorus", bridge = "Bridge", tab = "Tab", grid = "Grid", intro = "Intro", preChorus = "Pre-chorus", solo = "Solo", outro = "Outro", abc = "ABC notation", lilyPond = "LilyPond", svg = "SVG"),
        imageNotFound = "Image not found: $LABELLED_VALUE",
    )

    private fun measure(text: String, style: PrintStyle) = text.count { it != PADDING_MARK && it != BREAK_OPPORTUNITY } * style.size * 0.6f

    private suspend fun layout(text: String, imageSizes: Map<String, SongImageSize>, settings: PrintSettings = PrintSettings()) = layoutPrintDocument(
        source = PrintSource("Pictures", songs = listOf(PrintSong("pictures.cho", "Pictures", "Artist", song = ChordProSvgPictures.placed(ChordProParser.parse(text), notice = "SVG not shown"), text = text))),
        settings = settings,
        labels = labels,
        measureText = ::measure,
        imageSizes = imageSizes,
    )

    @Test fun `a photo prints fitted to its column and to a page never cut - between the lines around it`() = runTest {
        val settings = PrintSettings()
        val document = layout("{title: Pictures}\nAbove\n\n{image: src=tall.jpg}\n\nUnder", mapOf("tall.jpg" to SongImageSize.Known(1200, 3000)), settings)
        val (pageIndex, image) = document.pages.withIndex().firstNotNullOf { (index, page) -> page.images.singleOrNull()?.let { index to it } }
        val margin = settings.marginMm * 72f / 25.4f
        assertTrue(image.x >= margin && image.x + image.width <= document.width - margin, "The picture is $image, outside the column.")
        assertTrue(image.y >= margin && image.y + image.height <= document.height - margin, "The picture is $image, cut by the page.")
        assertEquals(1200f / 3000f, image.width / image.height, 0.01f)
        val above = document.pages.withIndex().first { (_, page) -> page.texts.any { it.text == "Above" } }
        val under = document.pages.withIndex().first { (_, page) -> page.texts.any { it.text == "Under" } }
        assertTrue(above.index < pageIndex || above.value.texts.first { it.text == "Above" }.y < image.y)
        assertTrue(under.index > pageIndex || under.value.texts.first { it.text == "Under" }.y > image.y + image.height)
    }

    @Test fun `a tall picture a song starts with prints under its heading on the same page`() = runTest {
        (1..2).forEach { columns ->
            val settings = PrintSettings(columns = columns, showPageNumbers = false)
            val document = layout("{title: Pictures}\n{image: src=tall.jpg}\n\n{image: src=tall.jpg}", mapOf("tall.jpg" to SongImageSize.Known(1200, 9000)), settings)
            val first = document.pages.first()
            val image = first.images.first()
            val title = first.texts.first { it.text == "Pictures" }

            assertTrue(title.x < document.width / columns && image.x < document.width / columns, "The picture is $image, away from its heading.")
            assertTrue(image.y > first.texts.maxOf { it.y }, "The picture is $image, over its heading.")
            assertEquals(1200f / 9000f, image.width / image.height, 0.01f)
            // One further down the song still has a column of its own.
            assertTrue(document.pages.flatMap { it.images }.last().height > image.height)
        }
    }

    @Test fun `a missing picture prints its sentence which stays out of the text layer`() = runTest {
        val document = layout("{title: Pictures}\n{image: src=gone.jpg}", emptyMap())
        val sentence = document.pages.flatMap { it.texts }.single { it.text == "Image not found: gone.jpg" }
        assertFalse(sentence.isSelectable)
        assertTrue(document.pages.all { it.images.isEmpty() })
    }

    @Test fun `a sign over a word prints over it and moves none of the words`() = runTest {
        val plain = layout("{title: Pictures}\nNine [A]months or [G]better still", emptyMap()).pages.single()
        val page = layout("{title: Pictures}\nNine [A]months or [G]better <img id=sign scale=0.5 w=0 dy=14/>still\n\n$SIGN", emptyMap()).pages.single()

        val sign = page.images.single()
        assertEquals(plain.texts, page.texts)
        assertEquals(20f, sign.drawing?.width)
        val words = page.texts.single { "months" in it.text }
        assertEquals(words.x + measure(words.text.substringBefore("still"), words.style), sign.x, 0.01f)
        assertTrue(sign.y + sign.height < words.y + words.style.size / 2, "The sign is $sign, in the words at ${words.y}.")
    }

    @Test fun `a picture among the words takes its room and its line is as tall as it is`() = runTest {
        val sizes = mapOf("a.png" to SongImageSize.Known(24, 48))
        val texts = listOf("one <img src=a.png/>two", "[G]one <img src=a.png/>[C]two", "{start_of_chorus}\none [G]<img src=a.png/>two\n{end_of_chorus}")
        texts.forEach { text ->
            val page = layout("{title: Pictures}\nabove\n$text\nunder", sizes).pages.single()
            val image = page.images.single()
            val words = page.texts.single { "two" in it.text }
            assertTrue(image.y >= page.texts.single { it.text == "above" }.y + words.style.size, "$image $text")
            assertTrue(image.y + image.height < page.texts.single { it.text == "under" }.y, "$image $text")
            assertTrue(image.x >= words.x + measure("one ", words.style) && image.x + image.width <= words.x + measure(words.text.substringBefore("two"), words.style), "$image $text")
            page.texts.filter { it.text == "G" || it.text == "C" }.forEach { assertTrue(it.y + it.style.size <= image.y + 1, "$image is under ${it.text} at ${it.y} $text") }
        }
    }

    @Test fun `a line of only a picture is printed without the chords`() = runTest {
        listOf("<img src=a.png/>", "[G]<img src=a.png/>").forEach { line ->
            val document = layout("{title: Pictures}\nabove\n$line\nunder", mapOf("a.png" to SongImageSize.Known(24, 24)), PrintSettings(showChords = false))
            assertEquals(1, document.pages.single().images.size, line)
        }
    }

    @Test fun `pictures within a line stay in their column side by side or under each other`() = runTest {
        val settings = PrintSettings(columns = 4, fontSize = 20)
        listOf("<img src=a.png/><img src=a.png/>two", "[G]one<img src=a.png/>[C]<img src=a.png/>two", "one[G]<img src=a.png/>two<img src=a.png/>").forEach { line ->
            val document = layout("{title: Pictures}\n$line", mapOf("a.png" to SongImageSize.Known(400, 100)), settings)
            val margin = settings.marginMm * 72f / 25.4f
            val images = document.pages.first().images
            assertEquals(2, images.size)
            images.forEach { assertTrue(it.x >= margin - 0.01f && it.x + it.width <= margin + (document.width - 2 * margin) / 4, "$it is wider than its column in $line") }
            assertTrue(images[1].y >= images[0].y + images[0].height, "$images stand on one another in $line")
        }
    }

    @Test fun `a picture the library lacks leaves the words as they are`() = runTest {
        assertEquals(layout("{title: Pictures}\none two", emptyMap()), layout("{title: Pictures}\none <img src=gone.png/><img id=gone/>two", emptyMap()))
    }

    @Test fun `the padding of a room is told from the spaces after it`() {
        val mark = PADDING_MARK
        assertEquals(listOf(1, 2, 8), "$mark\u00A0\u00A0$mark$mark\u00A0x$mark\u00A0".paddingRuns().indicesOfTrue())
        assertEquals(listOf(1, 5), "$mark\u00A0$mark$mark$mark\u00A0".paddingRuns().indicesOfTrue())
    }

    private fun BooleanArray.indicesOfTrue() = indices.filter { this[it] }

    @Test fun `a song with no picture prints no picture`() = runTest {
        assertTrue(layout("{title: Pictures}\nWords", emptyMap()).pages.all { it.images.isEmpty() })
    }

    private companion object {
        const val SIGN = "{start_of_svg: id=sign}\n<svg width=\"20\" height=\"10\">\n<path d=\"M0 0h20v10z\"/>\n</svg>\n{end_of_svg}"
    }
}
