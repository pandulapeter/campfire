/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.syntax

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ChordProConditionalsTest {

    private val guitar = listOf("guitar")
    private val ukulele = listOf("ukulele")

    @Test
    fun `a directive is kept without its selector for the instrument it names and left out for any other`() {
        val text = "{capo-guitar: 5}\n{capo-ukulele: 0}\n{comment: both}"
        assertEquals("{capo: 5}\n#\n{comment: both}", ChordProConditionals.resolved(text, guitar))
        assertEquals("#\n{capo: 0}\n{comment: both}", ChordProConditionals.resolved(text, ukulele))
        assertEquals("#\n#\n{comment: both}", ChordProConditionals.resolved(text, emptyList()))
    }

    @Test
    fun `a song reads its capo and comments for the reader’s instrument`() {
        val text = "{title: Test}\n{capo-guitar: 5}\n{capo-ukulele: 0}\n{comment-guitar: guitar}\n{comment-ukulele: uke}\n{comment: both}\n[C]Words"
        val song = ChordProParser.parse(ChordProConditionals.resolved(text, guitar))
        assertEquals(5, song.metadata.capo)
        assertEquals(listOf("guitar", "both"), song.blocks.filterIsInstance<ChordProBlock.Comment>().map { it.text })
    }

    @Test
    fun `a negated selector holds for everybody but the players it names`() {
        val text = "{comment-guitar!: not for guitar}"
        assertEquals("#", ChordProConditionals.resolved(text, guitar))
        assertEquals("{comment: not for guitar}", ChordProConditionals.resolved(text, ukulele))
        assertEquals("{comment: not for guitar}", ChordProConditionals.resolved(text, emptyList()))
    }

    @Test
    fun `any of the names of the reader’s instrument matches`() {
        assertEquals("{comment: x}", ChordProConditionals.resolved("{comment-guitar: x}", listOf("guitar-twelve-string", "guitar")))
    }

    @Test
    fun `a section whose start fails is left out through its end with every line kept in place`() {
        val text = "{start_of_verse-guitar: Intro}\n[C] [F]\n{end_of_verse}\n{start_of_verse: Verse 1}\n[C]Words\n{end_of_verse}"
        assertEquals("#\n#\n#\n{start_of_verse: Verse 1}\n[C]Words\n{end_of_verse}", ChordProConditionals.resolved(text, ukulele))
        assertEquals("{start_of_verse: Intro}\n[C] [F]\n{end_of_verse}\n{start_of_verse: Verse 1}\n[C]Words\n{end_of_verse}", ChordProConditionals.resolved(text, guitar))
    }

    @Test
    fun `a section left out takes the tabs and tunes written inside it`() {
        val text = "{soc-guitar}\n{start_of_tab}\ne|-0-|\n{end_of_tab}\n{start_of_abc}\nX:1\n{ c }\n{end_of_abc}\nWords\n{eoc}\nAfter"
        assertEquals(List(10) { "#" }.joinToString("\n") + "\nAfter", ChordProConditionals.resolved(text, ukulele))
        assertEquals("{soc}", ChordProConditionals.resolved(text, guitar).lines().first())
    }

    @Test
    fun `a section left out with no end of its own ends before the next section`() {
        val text = "{start_of_chorus-guitar!}\nOne\n{start_of_verse}\nTwo\n{end_of_verse}"
        assertEquals("#\n#\n{start_of_verse}\nTwo\n{end_of_verse}", ChordProConditionals.resolved(text, guitar))
    }

    @Test
    fun `a grid is left out as a section is`() {
        val text = "{start_of_grid-ukulele}\n| C . | F . |\n{end_of_grid}\nWords"
        assertEquals("#\n#\n#\nWords", ChordProConditionals.resolved(text, guitar))
    }

    @Test
    fun `tabs and delegated environments and definitions keep their selectors`() {
        val text = "{define-ukulele: C frets 0 0 0 3}\n{start_of_tab-ukulele}\nA|-3-|\n{end_of_tab}\n{start_of_abc-piano}\nX:1\n{end_of_abc}"
        assertSame(text, ChordProConditionals.resolved(text, guitar))
    }

    @Test
    fun `a directive inside a delegated environment and a custom one are left alone`() {
        val text = "{start_of_abc}\n{comment-guitar: x}\n{end_of_abc}\n{x_campfire_style-guitar: Rock}\n{start_of_pre-chorus}"
        assertSame(text, ChordProConditionals.resolved(text, ukulele))
    }

    @Test
    fun `a text without selectors is returned as it is and its line endings are kept`() {
        val plain = "{title: A-B}\r\n[C]Well-known words\r\n"
        assertFalse(ChordProConditionals.mayHold(plain))
        assertSame(plain, ChordProConditionals.resolved(plain, guitar))
        assertEquals("{title: A}\r\n#\r\n", ChordProConditionals.resolved("{title-guitar: A}\r\n{title-ukulele: B}\r\n", guitar))
    }

    @Test
    fun `a continued directive is left out with every line it is written on`() {
        assertEquals("#\n#\nWords", ChordProConditionals.resolved("{comment-guitar: one \\\ntwo}\nWords", ukulele))
    }

    @Test
    fun `the selector on a line is read with its negation`() {
        assertEquals("guitar", ChordProConditionals.selectorOn("  {Comment-Guitar: x}"))
        assertEquals("guitar!", ChordProConditionals.selectorOn("{start_of_verse-guitar!}"))
        assertEquals("ukulele", ChordProConditionals.selectorOn("{start_of_tab-ukulele}"))
        assertNull(ChordProConditionals.selectorOn("{start_of_pre-chorus}"))
        assertNull(ChordProConditionals.selectorOn("{comment: a-b}"))
        assertNull(ChordProConditionals.selectorOn("Well-known words"))
    }

    @Test
    fun `a selector is written on a directive keeping the rest of its line`() {
        assertEquals("  {Comment-ukulele:  x }", ChordProConditionals.withSelector("  {Comment:  x }", "ukulele"))
        assertEquals("{comment-ukulele: x}", ChordProConditionals.withSelector("{comment-guitar!: x}", "ukulele"))
        assertEquals("{comment: x}", ChordProConditionals.withSelector("{comment-guitar: x}", null))
        assertEquals("{start_of_chorus-guitar: Chorus}", ChordProConditionals.withSelector("{soc: Chorus}", "guitar"))
        assertEquals("{soc: Chorus}", ChordProConditionals.withSelector("{soc: Chorus}", null))
        assertEquals("{start_of_tab-bass}", ChordProConditionals.withSelector("{start_of_tab-guitar}", "bass"))
    }

    @Test
    fun `only a directive that reads a selector takes one`() {
        assertTrue(ChordProConditionals.canTakeSelector("{start_of_verse}"))
        assertTrue(ChordProConditionals.canTakeSelector("{capo: 2}"))
        assertFalse(ChordProConditionals.canTakeSelector("{end_of_verse}"))
        assertFalse(ChordProConditionals.canTakeSelector("{start_of_solo}"))
        assertFalse(ChordProConditionals.canTakeSelector("{x_campfire_style: Rock}"))
        assertFalse(ChordProConditionals.canTakeSelector("[C]Words"))
        assertEquals("{end_of_verse}", ChordProConditionals.withSelector("{end_of_verse}", "guitar"))
    }

    @Test
    fun `what an edit adds is written for the players asked on its first line that takes a selector`() {
        val before = "{title: Song}\n\n{start_of_verse}\nWords\n{end_of_verse}\n"
        val verse = "{title: Song}\n\n{start_of_verse}\nWords\n{end_of_verse}\n\n{start_of_verse}\n{end_of_verse}\n"
        assertEquals(
            "{title: Song}\n\n{start_of_verse}\nWords\n{end_of_verse}\n\n{start_of_verse-ukulele}\n{end_of_verse}\n",
            ChordProConditionals.withSelectorOnAdded(before, verse, "ukulele"),
        )
        val comment = before.replace("Words\n", "Words\n{comment: Softly}\n")
        assertEquals(before.replace("Words\n", "Words\n{comment-guitar: Softly}\n"), ChordProConditionals.withSelectorOnAdded(before, comment, "guitar"))
        val grid = "{title: Song}\n\n{start_of_chorus}\n{end_of_chorus}\n\n{start_of_grid: Intro}\n| C |\n{end_of_grid}\n"
        assertEquals(grid.replace("{start_of_grid:", "{start_of_grid-bass:"), ChordProConditionals.withSelectorOnAdded("{title: Song}\n\n{start_of_chorus}\n", grid, "bass"))
    }

    @Test
    fun `nothing is written for any instrument or where nothing added takes a selector`() {
        val before = "{start_of_verse}\nWords\n{end_of_verse}"
        val after = "{start_of_verse}\nWords\nMore words\n{end_of_verse}"
        assertSame(after, ChordProConditionals.withSelectorOnAdded(before, after, "guitar"))
        val solo = "$before\n\n{start_of_solo}\n{end_of_solo}"
        assertSame(solo, ChordProConditionals.withSelectorOnAdded(before, solo, "guitar"))
        val verse = "$before\n\n{start_of_verse}\n{end_of_verse}"
        assertSame(verse, ChordProConditionals.withSelectorOnAdded(before, verse, null))
    }

    @Test
    fun `a selector is read and written on one line of a text keeping its line endings`() {
        val text = "{title: Song}\r\n{comment-guitar!: Hi}\r\n"
        assertEquals("guitar!", ChordProConditionals.selectorOnLine(text, 1))
        assertNull(ChordProConditionals.selectorOnLine(text, 0))
        assertNull(ChordProConditionals.selectorOnLine(text, 9))
        assertEquals("{title: Song}\r\n{comment-ukulele: Hi}\r\n", ChordProConditionals.withSelectorOnLine(text, 1, "ukulele"))
        assertEquals("{title: Song}\r\n{comment: Hi}\r\n", ChordProConditionals.withSelectorOnLine(text, 1, null))
        assertSame(text, ChordProConditionals.withSelectorOnLine(text, 9, "ukulele"))
    }

    @Test
    fun `a condition is read as the directive it is written on`() {
        assertEquals("comment", ChordProConditionals.conditionalBaseOf("comment-guitar"))
        assertEquals("comment", ChordProConditionals.conditionalBaseOf("comment-guitar!"))
        assertEquals("start_of_verse", ChordProConditionals.conditionalBaseOf("start_of_verse-guitar"))
        assertNull(ChordProConditionals.conditionalBaseOf("comment"))
        assertNull(ChordProConditionals.conditionalBaseOf("start_of_tab-guitar"))
        assertNull(ChordProConditionals.conditionalBaseOf("define-guitar"))
        assertNull(ChordProConditionals.conditionalBaseOf("start_of_pre-chorus"))
    }
}
