/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

import kotlin.test.Test
import kotlin.test.assertEquals

class ChordSheetWrittenTest {
    private fun convert(text: String, isPage: Boolean = true) = ChordSheetConverter.convert(ChordSheet.ofPlainText(text), isPage = isPage).single()

    @Test
    fun `a page break in directives does not make a page of chord rows ChordPro`() {
        val page = "$VERSE\n{column_break}\nC      G\nAnd on it goes"
        val converted = convert(page)
        assertEquals("[C]The [G]river runs", converted.lines().first())
        assertEquals(convert(page.replace("{column_break}", "")), converted)
        assertEquals(page, convert(page, isPage = false))
    }

    @Test
    fun `a page of chord rows keeps the header it writes in directives`() {
        val page = "{t: The Mill}\n{artist:}\n{key: Am}\n\n$VERSE"
        assertEquals("{t: The Mill}\n{key: Am}\n\n[C]The [G]river runs\n[Am]Beside [F]the mill\n", convert(page))
        assertEquals(page, convert(page, isPage = false))
    }

    @Test
    fun `a page whose directives or brackets write its song stays as it is`() {
        for (page in listOf(
            "{comment: Slowly}\n$VERSE",
            "{soc}\n$VERSE\n{eoc}",
            "$VERSE\n{key: D}\n$VERSE",
            "{title: The Mill}\n$VERSE\nAnd [C]on it goes",
            "{title: The Mill}\nThe river runs",
        )) assertEquals(page, convert(page), page)
    }

    private companion object {
        const val VERSE = "C   G\nThe river runs\nAm     F\nBeside the mill"
    }
}
