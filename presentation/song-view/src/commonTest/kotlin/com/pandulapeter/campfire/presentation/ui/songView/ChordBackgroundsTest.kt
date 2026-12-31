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

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Density
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChordBackgroundsTest {

    @Test
    fun `a name is black on a light background and white on a dark one`() {
        listOf(Color.White, Color.Yellow, Color(0xFFFF8A1E)).forEach { assertEquals(Color.Black, chordNameColorOn(it)) }
        listOf(Color.Black, Color.Blue, Color(0xFFA04F00)).forEach { assertEquals(Color.White, chordNameColorOn(it)) }
    }

    @Test
    fun `a name reads on every color a song can write`() {
        val steps = 0..255 step 51
        steps.forEach { red ->
            steps.forEach { green ->
                steps.forEach { blue ->
                    val fill = Color(red, green, blue)
                    val contrast = contrastBetween(chordNameColorOn(fill), fill)
                    assertTrue(contrast >= 4.5f, "The name has a contrast of $contrast on $red, $green, $blue.")
                }
            }
        }
    }

    @Test
    fun `a background stands as far from its name on every side and leaves the name where it was`() {
        val bounds = chordBackgroundBounds(left = 40f, width = 30f, baseline = 25f, fontSize = 20f)
        val capitals = 20f * TabEngraving.CAP_HEIGHT_PER_EM
        assertEquals(Rect(left = 36f, top = 25f - capitals - 4f, right = 74f, bottom = 29f), bounds)
    }

    @Test
    fun `chords without words between them stand as far apart for their size in large letters`() = with(Density(2f)) {
        val gaps = listOf(32f, 64f, 80f).map { it to chordGapOf(fontSize = it, hasBackgrounds = false) }
        gaps.forEach { (fontSize, gap) -> assertEquals(gaps.first().second / gaps.first().first, gap / fontSize) }
        assertTrue(chordGapOf(fontSize = 20f, hasBackgrounds = false) > 5f)
    }

    @Test
    fun `the backgrounds of two chords as near as they get do not touch`() = with(Density(2f)) {
        val gap = chordGapOf(fontSize = 32f, hasBackgrounds = true)
        val first = chordBackgroundBounds(left = 0f, width = 30f, baseline = 25f, fontSize = 32f)
        val second = chordBackgroundBounds(left = 30f + gap, width = 30f, baseline = 25f, fontSize = 32f)
        assertTrue(second.left > first.right)
        assertTrue(gap > chordGapOf(fontSize = 32f, hasBackgrounds = false))
    }

    @Test
    fun `a chord has a background while an annotation and the mark of a row have none`() {
        assertTrue(hasChordBackground(chord("Am")))
        assertTrue(hasChordBackground(chord("N.C.")))
        assertFalse(hasChordBackground(chord("Slowly", isAnnotation = true)))
        assertFalse(hasChordBackground(chord("x4", isAnnotation = true, isMark = true)))
    }

    @Test
    fun `words played dim their own chord’s background and not the start of the next one’s`() {
        val box = Rect(left = 100f, top = 0f, right = 200f, bottom = 40f)
        assertEquals(Rect(96f, 0f, 196f, 40f), box.withChordOverhang(4f, isRightToLeft = false, isBeforeChord = true))
        assertEquals(Rect(96f, 0f, 204f, 40f), box.withChordOverhang(4f, isRightToLeft = false, isBeforeChord = false))
        assertEquals(Rect(104f, 0f, 204f, 40f), box.withChordOverhang(4f, isRightToLeft = true, isBeforeChord = true))
    }

    private fun contrastBetween(first: Color, second: Color): Float {
        val (darker, lighter) = listOf(first.luminance(), second.luminance()).sorted()
        return (lighter + 0.05f) / (darker + 0.05f)
    }

    private fun chord(name: String, isAnnotation: Boolean = false, isMark: Boolean = false) =
        ChordProLine.Lyrics.Chord(position = 0, name = name, isAnnotation = isAnnotation, isMark = isMark)
}
