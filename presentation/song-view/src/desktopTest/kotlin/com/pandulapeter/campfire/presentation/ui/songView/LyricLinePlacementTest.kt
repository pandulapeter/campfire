/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.InlinePicture
import com.pandulapeter.campfire.presentation.ui.registerComposeUiRuntime
import com.pandulapeter.campfire.presentation.ui.songLayout.withPictureRooms
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Where a line drawn with its chords among its words is pressed, as Compose lays it out. */
internal class LyricLinePlacementTest {

    init {
        registerComposeUiRuntime()
    }

    private val density = Density(1f)
    private val measurer = TextMeasurer(createFontFamilyResolver(), LocaleList("en"), density, LayoutDirection.Ltr)

    @Test
    fun `an annotation broken over two rows leaves the words beside it on both to be typed into`() {
        val line = ChordProLine.Lyrics(
            text = "Paper boat on the river",
            chords = listOf(ChordProLine.Lyrics.Chord(position = 11, name = "slow down here", isAnnotation = true)),
        )
        val inline = line.inlineChordText(background = Color.White, isRightToLeft = false, hasBackgrounds = false) { Color.Red }
        val layout = measurer.measure(inline.text, TextStyle(fontSize = 20.sp), constraints = Constraints(maxWidth = 200), density = density)
        val placement = LyricLinePlacement()
        placement.drawnInline(inline, line.withPictureRooms(em = 20f, paddingWidth = 4f))
        placement.placedInline(layout)
        val annotation = inline.chordRanges.single()
        val rows = layout.getLineForOffset(annotation.first)..layout.getLineForOffset(annotation.last)
        assertTrue(rows.first < rows.last, "The annotation stands on one row.")
        layout.layoutInput.text.indices.filter { !layout.layoutInput.text[it].isWhitespace() }.forEach { offset ->
            val center = layout.getBoundingBox(offset).center
            assertEquals(if (offset in annotation) 0 else null, placement.chordAt(center, slop = 0f), "At $offset")
            assertEquals(offset !in annotation, placement.isOverWords(Offset(center.x, center.y), slop = 0f), "At $offset")
        }
    }

    @Test
    fun `the words around a picture are pressed where they are drawn and the picture at its place`() {
        val line = ChordProLine.Lyrics(
            text = "Paper boat on the river",
            chords = listOf(6, 14).map { ChordProLine.Lyrics.Chord(position = it, name = "Am", isAnnotation = false) },
            pictures = listOf(InlinePicture(position = 11, src = "a", size = InlinePicture.Size(width = 24f, height = 12f))),
        )
        val rooms = line.withPictureRooms(em = 20f, paddingWidth = 4f)
        val inline = rooms.line.inlineChordText(background = Color.White, isRightToLeft = false, hasBackgrounds = false) { Color.Red }
        val layout = measurer.measure(inline.text, TextStyle(fontSize = 20.sp), density = density)
        val placement = LyricLinePlacement()
        placement.drawnInline(inline, rooms)
        placement.placedInline(layout)
        val drawn = layout.layoutInput.text.text
        val places = listOf("aper" to 1, "oat" to 7, "n [" to 12, "he r" to 15, "iver" to 19).associate { (words, position) -> drawn.indexOf(words) to position }
        places.forEach { (offset, position) ->
            assertEquals(position, placement.positionAt(Offset(layout.getHorizontalPosition(offset, usePrimaryDirection = true) + 1f, 1f)), "At $offset")
            assertEquals(layout.getHorizontalPosition(offset, usePrimaryDirection = true), placement.anchorOf(position)?.x, "Of $position")
        }
        val roomEnd = layout.getHorizontalPosition(drawn.indexOf("on ["), usePrimaryDirection = true)
        assertEquals(11, placement.positionAt(Offset(roomEnd - 10f, 1f)))
        assertEquals(null, placement.chordAt(Offset(roomEnd - 10f, 5f), slop = 0f))
    }

    @Test
    fun `the words after a picture start past it at every density and text size`() {
        val line = ChordProLine.Lyrics(text = "Sun is  rising", chords = emptyList(), pictures = listOf(InlinePicture(position = 7, src = "a", size = InlinePicture.Size(width = 160f, height = 20f))))
        listOf(1f, 1.25f, 2f, 2.625f).forEach { density ->
            listOf(14, 16, 18, 24).forEach { size ->
                val style = TextStyle(fontSize = size.sp)
                val em = size * density
                val textMeasurer = TextMeasurer(createFontFamilyResolver(), LocaleList("en"), Density(density), LayoutDirection.Ltr)
                val rooms = line.withPictureRooms(em = em, paddingWidth = SongTextMeasurements(textMeasurer, style, style, style).paddingWidth)
                val layout = textMeasurer.measure(rooms.line.text, style)
                val start = layout.getHorizontalPosition(rooms.line.pictures.single().position, usePrimaryDirection = true)
                val next = layout.getHorizontalPosition(rooms.line.text.indexOf("rising"), usePrimaryDirection = true)
                assertTrue(next >= start + rooms.boxes.single().width, "At $density and $size: the word starts at $next, ${rooms.boxes.single().width} wide from $start.")
            }
        }
    }
}
