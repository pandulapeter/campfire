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

import com.pandulapeter.campfire.chordpro.model.ChordProLine.Lyrics.Formatting
import kotlin.test.Test
import kotlin.test.assertEquals

class PrintLyricPiecesTest {

    @Test
    fun `a chord after raised text hangs where the smaller text ends`() {
        val text = "(twice) Hello"
        val pieces = styledPieces(listOf(Formatting(start = 0, end = 7, style = Formatting.Style.SUPERSCRIPT)), 0, text, PrintStyle(size = 10f))
        val layout = arithmeticLyricLayout(pieces, text.length, offsets = listOf(8), isRightToLeft = false, measure = { part, style -> part.length * style.size })

        assertEquals(7 * 7f + 10f, layout.anchors.single().x, absoluteTolerance = 0.01f)
    }
}
