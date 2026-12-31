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
import com.pandulapeter.campfire.chordpro.chords.ChordProChords
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProSong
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
    fun `a German file is read in its notation whatever part of it its H stands in`() {
        fun section(start: String, vararg lines: String) = listOf("{start_of_$start}", *lines, "{end_of_${start.substringBefore('-')}}").joinToString("\n") + "\n"
        val shared = "{key: B}\n" + section("verse", "[B]One [F7]two [b]three") + section("grid", "| B . | F . |")
        val leftOut = listOf(
            section("verse-guitar", "[H]One [E]two"),
            section("verse-ukulele!", "[E/H]One"),
            section("grid-guitar", "| H . | E . |"),
            section("tab-guitar", "    H       E", "e|--2-----0--|", "B|--4h5---0--|"),
        )
        val kept = listOf(
            section("verse-guitar", "[E]One") + section("verse", "[H]Two"),
            section("verse-guitar", "[H]One") + section("verse", "[H]Two"),
        )
        (leftOut + kept).forEach { other ->
            listOf(shared + other, other + shared).forEach { text ->
                val song = ChordProParser.parse(ChordProConditionals.resolved(text, ukulele))
                assertEquals("Bb", song.metadata.key, text)
                assertEquals(setOf("Bb", "F7", "Bbm", "F") + if (other in kept) setOf("B") else emptySet(), ChordProChords.namesIn(song).toSet(), text)
            }
        }
    }

    @Test
    fun `a German file is read in its notation once where a key and a comment are written for one instrument`() {
        val text = "{key-guitar: H}\n{key-ukulele: B}\n{comment-guitar: End on [B]}\n[H]One [E]two [B]three\n{start_of_verse-ukulele}\n[H7]Four\n{end_of_verse}"
        val guitar = ChordProParser.parse(ChordProConditionals.resolved(text, listOf("guitar")))
        assertEquals("B", guitar.metadata.key)
        assertEquals(setOf("B", "E", "Bb"), ChordProChords.namesIn(guitar).toSet())
        assertEquals("{comment: End on [Bb]}", ChordProConditionals.resolved(text, listOf("guitar")).lines()[2])
        assertEquals("Bb", ChordProParser.parse(ChordProConditionals.resolved(text, ukulele)).metadata.key)
    }

    @Test
    fun `a file with no German chord keeps its B whatever is left out`() {
        val text = "[B]One [E]two\n{start_of_tab-guitar}\ne|--2h3--|\nB|--4----|\n{end_of_tab}\n{start_of_verse-guitar}\n[Chorus]Oh [B]three\n{end_of_verse}"
        assertEquals("[B]One [E]two\n#\n#\n#\n#\n#\n#\n#", ChordProConditionals.resolved(text, ukulele))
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
    fun `a tab left out with no end line ends before the grid after it`() {
        val text = "{start_of_tab-ukulele}\nA|-3-|\nE|-0-|\n{start_of_grid}\n| C . . . |\n{end_of_grid}"
        val resolved = ChordProConditionals.resolved(text, guitar)
        assertEquals("#\n#\n#\n{start_of_grid}\n| C . . . |\n{end_of_grid}", resolved)
        assertEquals(text.lines().size, resolved.lines().size)
    }

    @Test
    fun `a tune left out with no end line ends at a start the parser reads but not at one it does not`() {
        val withColon = "{start_of_abc-piano}\nX:1\n{start_of_grid: Solo}\n| C . . . |\n{end_of_grid}"
        assertEquals("#\n#\n{start_of_grid: Solo}\n| C . . . |\n{end_of_grid}", ChordProConditionals.resolved(withColon, guitar))
        val withoutColon = "{start_of_abc-piano}\nX:1\n{start_of_grid}\n| C . . . |\n{end_of_grid}"
        assertEquals("#\n#\n#\n#\n#", ChordProConditionals.resolved(withoutColon, guitar))
    }

    @Test
    fun `a tab left out with no end line ends at the end of the verse around it`() {
        val text = "{start_of_verse}\n{start_of_tab-ukulele}\nA|-3-|\n{end_of_verse}\nWords"
        assertEquals("{start_of_verse}\n#\n#\n#\nWords", ChordProConditionals.resolved(text, guitar))
    }

    @Test
    fun `of two tab versions with no end line between them each player sees their own`() {
        val text = "{start_of_tab-guitar}\ne|-0-|\n{start_of_tab-ukulele}\nA|-3-|\n{end_of_tab}"
        assertEquals(listOf("A|-3-|"), readFor(text, ukulele).tabLines())
        assertEquals(listOf("e|-0-|"), readFor(text, guitar).tabLines())
    }

    @Test
    fun `a verse left out with no end line still holds the grid inside it`() {
        val text = "{start_of_verse-ukulele}\n[C]Words\n{start_of_grid}\n| C . . . |\n{end_of_grid}\n{start_of_chorus}\nMore\n{end_of_chorus}"
        assertEquals("#\n#\n#\n#\n#\n{start_of_chorus}\nMore\n{end_of_chorus}", ChordProConditionals.resolved(text, guitar))
    }

    @Test
    fun `a grid is left out as a section is`() {
        val text = "{start_of_grid-ukulele}\n| C . | F . |\n{end_of_grid}\nWords"
        assertEquals("#\n#\n#\nWords", ChordProConditionals.resolved(text, guitar))
    }

    @Test
    fun `a tab or a tune for the reader keeps its selector and a definition keeps one for anybody`() {
        val text = "{define-ukulele: C frets 0 0 0 3}\n{start_of_tab-ukulele}\nA|-3-|\n{end_of_tab}\n{start_of_abc-piano}\nX:1\n{end_of_abc}"
        assertSame(text, ChordProConditionals.resolved(text, listOf("ukulele", "piano")))
        assertEquals("{define-ukulele: C frets 0 0 0 3}\n#\n#\n#\n#\n#\n#", ChordProConditionals.resolved(text, guitar))
    }

    @Test
    fun `the issue’s intro is a tab for the ukulele and chords for the guitar and neither for anybody else`() {
        val text = "{start_of_tab-ukulele: Intro}\nA|--3--|\n{end_of_tab}\n\n{start_of_verse-guitar: Intro}\n[C]  [F] [G] [C]\n{end_of_verse}"
        val asGuitarist = readFor(text, guitar)
        val asUkulelePlayer = readFor(text, ukulele)
        val asNobody = readFor(text, emptyList())

        assertEquals(emptyList(), asGuitarist.tabLines())
        assertEquals(listOf("Intro"), asGuitarist.sections().map { it.label })
        assertEquals(listOf("A|--3--|"), asUkulelePlayer.tabLines())
        assertEquals(listOf("ukulele"), asUkulelePlayer.tabSelectors())
        assertTrue(asUkulelePlayer.sections().none { section -> section.lines.any { it is ChordProLine.Lyrics } })
        assertEquals(emptyList(), asNobody.sections())
    }

    @Test
    fun `of the tabs written side by side the reader sees every one written for them and no other`() {
        val text = "{start_of_tab-guitar: Riff}\n{comment: Let it ring}\ne|--0--|\n{end_of_tab}\n\n{start_of_tab-ukulele: Riff}\nA|--3--|\n{end_of_tab}"
        val asUkulelePlayer = readFor(text, ukulele)

        assertEquals(listOf("A|--3--|"), asUkulelePlayer.tabLines())
        assertTrue(asUkulelePlayer.blocks.none { it is ChordProBlock.Comment })
        assertEquals(listOf("e|--0--|"), readFor(text, listOf("guitar_twelve_string", "guitar")).tabLines())
        assertEquals(emptyList(), readFor(text, listOf("mandolin")).tabLines())
    }

    @Test
    fun `a section keeps its heading where the tab it opened with is somebody else’s`() {
        val text = "{start_of_verse: Solo}\n{start_of_tab-guitar}\ne|--0--|\n{end_of_tab}\n{comment: For the ukulele}\n{start_of_tab-ukulele}\nA|--3--|\n{end_of_tab}\n{end_of_verse}"
        val asUkulelePlayer = readFor(text, ukulele)

        assertEquals("For the ukulele", asUkulelePlayer.blocks.filterIsInstance<ChordProBlock.Comment>().single().text)
        assertEquals(listOf("Solo"), asUkulelePlayer.sections().filterNot { it.isContinuation }.map { it.label })
        assertEquals(listOf("A|--3--|"), asUkulelePlayer.tabLines())
    }

    @Test
    fun `a tune for another instrument is left out and one for nobody in particular is kept`() {
        val text = "{start_of_abc-piano}\nX:1\n{comment: Left hand}\nCDEF|\n{end_of_abc}\n\n{start_of_abc-bass}\nX:1\nC,,4|\n{end_of_abc}\n\n{start_of_abc}\nX:2\n{end_of_abc}"

        assertEquals(listOf("X:1", "CDEF|", "X:2"), readFor(text, listOf("keyboard", "piano")).verbatimLines())
        assertEquals(listOf("X:1", "C,,4|", "X:2"), readFor(text, listOf("bass")).verbatimLines())
        assertEquals(listOf("X:2"), readFor(text, guitar).verbatimLines())
    }

    @Test
    fun `a tab or a tune with a negated selector is left out for the players it names alone`() {
        val tune = "{start_of_verse}\n[C]La la\n{start_of_abc-guitar!}\nX:1\nCDEF|\n{end_of_abc}\n{end_of_verse}"
        val tab = "{start_of_tab-guitar!}\nA|--3--|\n{end_of_tab}"

        assertEquals(emptyList(), readFor(tune, guitar).verbatimLines())
        assertEquals(listOf("X:1", "CDEF|"), readFor(tune, listOf("violin")).verbatimLines())
        assertEquals(emptyList(), readFor(tab, guitar).tabLines())
        assertEquals(listOf("A|--3--|"), readFor(tab, ukulele).tabLines())
    }

    @Test
    fun `a definition reaches the players of the instrument it names and a negated one everybody else`() {
        val text = "{define-ukulele: C frets 0 0 0 3}\n{chord-ukulele: F frets 2 0 1 0}\n{define-ukulele!: G frets 3 2 0 0 0 3}\n{define-guitar!: D frets 2 2 2 0}\n[C]Words"
        fun definitionsFor(selectors: List<String>) = readFor(text, selectors).metadata.definitions.map { it.name to it.instrument.id }

        assertEquals(listOf("C" to "ukulele", "F" to "ukulele", "D" to "ukulele"), definitionsFor(ukulele))
        assertEquals(listOf("C" to "ukulele", "F" to "ukulele", "G" to "guitar"), definitionsFor(listOf("guitar-7", "guitar")))
    }

    @Test
    fun `a selector holds for the readers it names and a negated one for everybody else`() {
        assertTrue(ChordProConditionals.holds(null, emptyList()))
        assertTrue(ChordProConditionals.holds("guitar", listOf("guitar-7", "guitar")))
        assertFalse(ChordProConditionals.holds("guitar", ukulele))
        assertFalse(ChordProConditionals.holds("guitar!", guitar))
        assertTrue(ChordProConditionals.holds("guitar!", emptyList()))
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
        assertEquals("start_of_tab", ChordProConditionals.conditionalBaseOf("start_of_tab-guitar"))
        assertEquals("define", ChordProConditionals.conditionalBaseOf("define-guitar!"))
        assertNull(ChordProConditionals.conditionalBaseOf("define-guitar"))
        assertNull(ChordProConditionals.conditionalBaseOf("start_of_pre-chorus"))
    }

    @Test
    fun `the selectors a song’s conditions name are read without their negation`() {
        val text = "{capo-guitar: 5}\n{comment-piano!: x}\n{start_of_tab-ukulele}\ne|--|\n{end_of_tab}\n{define-banjo: A 0 0 0 0}"
        assertEquals(setOf("guitar", "piano", "ukulele"), ChordProConditionals.selectorsIn(text))
        assertEquals(emptySet(), ChordProConditionals.selectorsIn("{title: A}\n[C]La"))
    }

    @Test
    fun `tabs and comments for some instruments leave every reader the song’s metadata and grids`() {
        val tabs = "{title: A}\n{key: Am}\n{tempo: 90}\n{start_of_tab-guitar: Picking}\n{x_campfire_style: none}\n{comment_box: Pick}\n" +
            "e|--0--|\n{end_of_tab}\n{start_of_tab-ukulele}\na|--0--|\n{end_of_tab}\n{comment-piano!: Ring}\n" +
            "{start_of_grid}\n| Am . . . |\n{end_of_grid}\n{start_of_verse-bass}\n[Am]La\n{end_of_verse}"
        assertFalse(ChordProConditionals.mayChangeMetadataOrGrids(tabs))
        assertFalse(ChordProConditionals.mayChangeMetadataOrGrids("{title: A}\n{capo: 2}"))
    }

    @Test
    fun `a condition that may change the metadata or a grid or what is read as the header is told`() {
        listOf(
            "{capo-guitar: 5}",
            "{meta-guitar: key D}",
            "{start_of_tab-guitar}\n{tempo: 60}\n{end_of_tab}",
            "{start_of_grid-guitar}\n| C . |\n{end_of_grid}",
            "{start_of_grid}\n| C . |\n{comment-guitar: Softly}\n{end_of_grid}",
            "{start_of_grid}\n{start_of_tab-guitar}\ne|--|\n{end_of_tab}\n| C . |",
            "{start_of_tab-guitar}\ne|--|\n{end_of_tab}\n{tempo: 100}",
        ).forEach { body -> assertTrue(ChordProConditionals.mayChangeMetadataOrGrids("{title: A}\n$body"), body) }
    }

    private fun readFor(text: String, selectors: List<String>) = ChordProParser.parse(ChordProConditionals.resolved(text, selectors))

    private fun ChordProSong.sections() = blocks.filterIsInstance<ChordProBlock.Section>()

    private fun ChordProSong.tabLines() = sections().flatMap { it.lines }.filterIsInstance<ChordProLine.Tab>().map { it.text }

    private fun ChordProSong.tabSelectors() = sections().flatMap { it.lines }.filterIsInstance<ChordProLine.Tab>().map { it.selector }.distinct()

    private fun ChordProSong.verbatimLines() = sections().flatMap { it.lines }.filterIsInstance<ChordProLine.Verbatim>().map { it.text }
}
