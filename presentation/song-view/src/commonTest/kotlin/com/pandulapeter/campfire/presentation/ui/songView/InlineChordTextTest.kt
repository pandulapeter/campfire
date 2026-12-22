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

import androidx.compose.ui.graphics.Color
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.backing.SungWordPlace
import com.pandulapeter.campfire.presentation.ui.backing.SungWords
import kotlin.test.Test
import kotlin.test.assertEquals

class InlineChordTextTest {

    @Test
    fun `the words before the first chord stay before the inline chord when lit`() {
        val inline = inlineTextOf("Oh, [G]give me a [D]home")
        assertEquals("Oh, ", inline.rangeOf(SungWords(from = SungWordPlace.startOf(0), until = SungWordPlace(line = 0, chord = 0, position = 4), color = null)))
        assertEquals("[G]give me a ", inline.rangeOf(SungWords(from = SungWordPlace(line = 0, chord = 0, position = 4), until = SungWordPlace(line = 0, chord = 1, position = 14), color = null)))
    }

    private fun inlineTextOf(text: String) = (ChordProParser.parse(text).blocks.filterIsInstance<ChordProBlock.Section>().single().lines.single() as ChordProLine.Lyrics)
        .withChordsInlineText(
            background = Color.White,
            chordColor = Color.Blue,
            annotationColor = Color.Gray,
            writtenChordColors = emptyMap(),
        )

    private fun InlineChordText.rangeOf(words: SungWords) =
        words.rangeOn(line = 0, length = text.length, positionOf = { place -> positionOf(place.position) })?.let { text.text.substring(it) }
}
