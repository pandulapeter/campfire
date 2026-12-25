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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.registerComposeUiRuntime
import kotlin.test.Test
import kotlin.test.assertEquals

/** Draws the chords of lines that mix directions over the real bidirectional layout. */
internal class ChordRowOfMixedLineTest {

    init {
        registerComposeUiRuntime()
    }

    private val measurer = TextMeasurer(createFontFamilyResolver(), LocaleList("en"), Density(1f), LayoutDirection.Ltr)

    /** Checks that a chord on each of [words] of [text] hangs from the word's first letter, on the side it is read from. */
    private fun assertChordsStandOnTheirWords(text: String, words: List<String>, direction: TextDirection) {
        val layout = measurer.measure(text, TextStyle(fontSize = 32.sp, textDirection = direction), softWrap = false)
        val line = ChordProLine.Lyrics(text, words.map { ChordProLine.Lyrics.Chord(position = text.indexOf(it), name = "C", isAnnotation = false) })
        val names = words.map { measurer.measure("C", TextStyle(fontSize = 12.sp)) }
        val paint = ChordPaint(chordColor = Color.Black, annotationColor = Color.Black, litColor = Color.Black, written = emptyMap(), hasBackgrounds = false)
        var bounds = emptyList<Rect>()
        val size = Size(layout.size.width.toFloat(), layout.size.height.toFloat())
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(ImageBitmap(layout.size.width, layout.size.height)), size) {
            bounds = drawChords(layout, line, names, liftedChord = null, paint = paint, litOf = { 0f }, alpha = 1f, changeLinesBottomInset = null)
        }
        words.forEachIndexed { index, word ->
            val letter = layout.getBoundingBox(text.indexOf(word))
            if (word.first() in 'a'..'z') assertEquals(letter.left, bounds[index].left, 1f, word) else assertEquals(letter.right, bounds[index].right, 1f, word)
        }
    }

    @Test
    fun `the chords of latin words in a hebrew line stand on their words`() =
        assertChordsStandOnTheirWords("שלום hello river עולם", listOf("שלום", "hello", "river", "עולם"), TextDirection.Rtl)

    @Test
    fun `the chords of hebrew words in a latin line stand on their words`() =
        assertChordsStandOnTheirWords("hello שלום עולם river", listOf("hello", "שלום", "עולם", "river"), TextDirection.Ltr)
}
