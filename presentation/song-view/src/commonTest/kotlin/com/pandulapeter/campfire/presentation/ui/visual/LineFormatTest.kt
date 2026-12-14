/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import com.pandulapeter.campfire.chordpro.grid.SongBlockContent.Change
import com.pandulapeter.campfire.chordpro.model.ChordProLine.Lyrics.Formatting
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LineFormatTest {

    private val bold = LineFormat.Styled(Formatting.Style.BOLD)

    @Test
    fun `bold over a selection sets just the words selected and takes them off again`() {
        val text = "{title: Song}\n[G]Paper boat on the [C]river\n"
        val (bolded, line) = withLineFormatted(text, line = 1, bold, start = 6, end = 10)!!
        assertEquals("{title: Song}\n[G]Paper <b>boat</b> on the [C]river\n", bolded)
        assertEquals(1, line)
        assertEquals(text, withLineFormatted(bolded, line = 1, bold, start = 6, end = 10)?.first)
    }

    @Test
    fun `with nothing selected the whole line is set with its first chord outside the tags`() {
        val (italic, _) = withLineFormatted("[G]Paper boat [C]river\n", line = 0, LineFormat.Styled(Formatting.Style.ITALIC), start = 3, end = 3)!!
        assertEquals("[G]<i>Paper boat [C]river</i>\n", italic)
    }

    @Test
    fun `a line continued over several is written on one by its first format`() {
        val (underlined, _) = withLineFormatted("Paper \\\nboat\n", line = 0, LineFormat.Styled(Formatting.Style.UNDERLINE), start = 0, end = 0)!!
        assertEquals("<u>Paper boat</u>\n", underlined)
    }

    @Test
    fun `a colour wraps the line and moves it one line down`() {
        val (colored, line) = withLineFormatted("A\nB\n", line = 1, LineFormat.Colored(Change.Setting.TEXT_COLOR, "red"), start = 0, end = 0)!!
        assertEquals("A\n{textcolour: red}\nB\n{textcolour}\n", colored)
        assertEquals(2, line)
    }

    @Test
    fun `a line of no words takes no style`() {
        assertNull(withLineFormatted("[G] [C]\n", line = 0, bold, start = 0, end = 0))
    }
}
