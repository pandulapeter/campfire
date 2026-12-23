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
import com.pandulapeter.campfire.presentation.ui.registerComposeUiRuntime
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
        placement.drawnInline(inline)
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
}
