/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.assertTakesTimeInProportion
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.SectionType
import com.pandulapeter.campfire.chordpro.model.SungOver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChordProSungSectionsTest {

    private val intro = "{start_of_grid: Intro}\n| C | G |\n{end_of_grid}"

    @Test
    fun `the lyric sections are listed in the order they are sung`() {
        val text = "$intro\n\n[C]One [G]two\n\n{start_of_chorus: Refrain}\n{x_campfire_over: Intro}\nNo chords\n{end_of_chorus}\n\n" +
            "{start_of_grid: Outro}\n| F |\n{end_of_grid}\n\n{chorus}"
        val sections = ChordProSungSections.sectionsOf(text)
        assertEquals(listOf(1, 2, 2), sections.map { it.section })
        assertEquals(listOf(false, false, true), sections.map { it.isRecall })
        assertEquals(listOf(SectionType.Paragraph, SectionType.Chorus, SectionType.Chorus), sections.map { it.type })
        assertEquals(listOf(null, "Refrain", "Refrain"), sections.map { it.label })
        assertEquals(listOf(listOf(listOf("C", "G")), emptyList(), emptyList()), sections.map { it.lines })
        assertEquals(listOf(null, SungOver("Intro", null, 0), SungOver("Intro", null, 0)), sections.map { it.sungOver })
        assertEquals(listOf(null, 0, 0), sections.map { it.grid })
        assertEquals(listOf(listOf(MatchingGrid(0, 1)), emptyList(), emptyList()), sections.map { it.matchingGrids })
        assertEquals(listOf(1, 1, 2), sections.map { it.gridsBefore })
        val blocks = ChordProParser.parse(text).blocks
        assertEquals(listOf(null, "Refrain"), sections.take(2).map { (blocks[it.block] as ChordProBlock.Section).label })
        assertTrue(blocks[sections[2].block] is ChordProBlock.ChorusRecall)
    }

    @Test
    fun `a recall is the chorus the parser recalls even where a later one begins alike`() {
        val alike = "{start_of_chorus}\nLa la\n{end_of_chorus}\n{chorus}\n{start_of_chorus}\nLa la\n{end_of_chorus}\n{chorus}\n"
        val sections = ChordProSungSections.sectionsOf(alike)
        assertEquals(listOf(0, 0, 1, 1), sections.map { it.section })
        assertEquals(listOf(false, true, false, true), sections.map { it.isRecall })

        val inside = "{soc}\n[A]first\n{sot}\ne|-0-|\n{eot}\n{eoc}\n{soc}\n[A]first\n{sot}\ne|-0-|\n{chorus}\ne|-2-|\n{eot}\n{eoc}"
        val recall = ChordProSungSections.sectionsOf(inside).single { it.isRecall }
        assertEquals(ChordProSungSections.sectionsOf(inside).first().section, recall.section)
    }

    @Test
    fun `a song of many recalled choruses is read in time in proportion to its length`() = assertTakesTimeInProportion(
        wholeSize = 6_400,
        inputOf = { size -> "{title: S}\n" + "{start_of_chorus}\nLa la la la\nLa la la la\n{end_of_chorus}\n{chorus}\n".repeat(size) },
        read = { ChordProSungSections.sectionsOf(it) },
    )

    @Test
    fun `the real song’s verses match its intro`() {
        val sections = ChordProSungSections.sectionsOf(OhioSong.text)
        assertEquals(listOf(listOf(MatchingGrid(0, 1)), listOf(MatchingGrid(0, 1))), sections.map { it.matchingGrids })
        assertEquals(listOf(0, 0), sections.map { it.grid })
    }

    @Test
    fun `a directive is written as an environment’s first line or heading a paragraph`() {
        val text = "$intro\n\n{start_of_verse}\n[C]One\n{end_of_verse}\n\n[C]Two"
        val verse = ChordProSungSections.withSungOver(text, section = 1, name = "Intro", styleName = null, times = null)
        assertEquals("$intro\n\n{start_of_verse}\n{x_campfire_over: Intro}\n[C]One\n{end_of_verse}\n\n[C]Two", verse)
        val paragraph = ChordProSungSections.withSungOver(verse, section = 2, name = "Intro", styleName = "Folk", times = null)
        assertEquals("$intro\n\n{start_of_verse}\n{x_campfire_over: Intro}\n[C]One\n{end_of_verse}\n\n{x_campfire_over: Intro}\n{x_campfire_style: Folk}\n[C]Two", paragraph)
        assertEquals(listOf(0, 1), ChordProSungSections.sectionsOf(paragraph).map { it.sungOver?.ordinal })
    }

    @Test
    fun `a directive is replaced where it stands and taken out with any second one`() {
        val text = "{start_of_verse}\n[C]One\n{x_campfire_over: label=\"A\" part=\"x\"}\n{x_campfire_over: B}\n{end_of_verse}"
        assertEquals(
            "{start_of_verse}\n[C]One\n{x_campfire_over: label=\"C\" part=\"x\"}\n{end_of_verse}",
            ChordProSungSections.withSungOver(text, section = 0, name = "C", styleName = null, times = null),
        )
        assertEquals("{start_of_verse}\n[C]One\n{end_of_verse}", ChordProSungSections.withSungOver(text, section = 0, name = null, styleName = null, times = null))
        assertEquals("[C]One", ChordProSungSections.withSungOver("{x_campfire_over: A}\n[C]One", section = 0, name = " ", styleName = null, times = null))
    }

    @Test
    fun `a sung section’s style is written as the line after its directive - found by its ordinal`() {
        val text = "$intro\n\n{x_campfire_over: Intro}\n[C]One\n\n{x_campfire_over: Intro}\n[C]Two"
        val styled = ChordProSungSections.withSungStyle(text, ordinal = 1, styleName = "folk")
        assertEquals("$intro\n\n{x_campfire_over: Intro}\n[C]One\n\n{x_campfire_over: Intro}\n{x_campfire_style: folk}\n[C]Two", styled)
        assertEquals(text, ChordProSungSections.withSungStyle(styled, ordinal = 1, styleName = null))
        assertEquals(text, ChordProSungSections.withSungStyle(text, ordinal = 5, styleName = "folk"))
        assertEquals(listOf("folk"), ChordProSungSections.stylesOf(styled))
    }

    @Test
    fun `renaming a grid renames the directives that name it`() {
        val text = "{start_of_intro}\n{start_of_grid}\n| C |\n{end_of_grid}\n{end_of_intro}\n\n{x_campfire_over: intro}\n[C]One\n\n" +
            "{x_campfire_over: label=\"Intro\"}\n{x_campfire_style: folk}\n[C]Two\n\n{x_campfire_over: Other}\n[C]Three"
        val renamed = ChordProGridSections.withLabel(text, environment = 0, label = "Opening")
        assertEquals(
            "{start_of_intro}\n{start_of_grid: Opening}\n| C |\n{end_of_grid}\n{end_of_intro}\n\n{x_campfire_over: Opening}\n[C]One\n\n" +
                "{x_campfire_over: Opening}\n{x_campfire_style: folk}\n[C]Two\n\n{x_campfire_over: Other}\n[C]Three",
            renamed,
        )
        assertEquals(renamed.replace("Opening", "intro").replace("{start_of_grid: intro}", "{start_of_grid}"), ChordProGridSections.withLabel(renamed, 0, null))
    }

    @Test
    fun `removing a grid removes the directives that name it`() {
        val text = "$intro\n\n{start_of_grid: Outro}\n| F |\n{end_of_grid}\n\n{x_campfire_over: Intro}\n[C]One\n\n{x_campfire_over: Outro}\n[C]Two"
        assertEquals("{start_of_grid: Outro}\n| F |\n{end_of_grid}\n\n[C]One\n\n{x_campfire_over: Outro}\n[C]Two", ChordProGridSections.withSectionRemoved(text, 0))
    }

    @Test
    fun `a style renamed or removed reaches the directives naming it`() {
        val style = ChordProBacking.linesOf(BackingStyle(name = "Mine", tracks = emptyList())).joinToString("\n")
        val text = "$style\n$intro\n\n{x_campfire_over: Intro}\n{x_campfire_style: Mine}\n[C]One"
        val renamed = ChordProBacking.withStyleRenamed(text, "Mine", "Yours")
        assertEquals(listOf("Yours"), ChordProSungSections.stylesOf(renamed))
        assertEquals(emptyList(), ChordProSungSections.stylesOf(ChordProBacking.withoutStyle(text, "Mine")))
        assertEquals("$intro\n\n{x_campfire_over: Intro}\n[C]One", ChordProBacking.withoutStyle(text, "Mine"))
    }

    @Test
    fun `a hidden grid is read and written as a line of its own every edit keeps`() {
        val hidden = ChordProGridSections.withHidden(intro, environment = 0, isHidden = true)
        assertEquals("{start_of_grid: Intro}\n{x_campfire_hidden}\n| C | G |\n{end_of_grid}", hidden)
        assertEquals(listOf(true), ChordProGridSections.sectionsOf(hidden).map { it.isHidden })
        assertEquals(hidden, ChordProGridSections.withHidden(hidden, 0, isHidden = true))
        val styled = ChordProGridSections.withSectionStyle(ChordProGridSections.withLabel(hidden, 0, "Verse"), 0, "folk")
        assertEquals(listOf(true), ChordProGridSections.sectionsOf(styled).map { it.isHidden })
        assertEquals("{start_of_grid: Verse}\n{x_campfire_style: folk}\n{x_campfire_hidden}\n| C | G |\n{end_of_grid}", styled)
        assertEquals(
            "{start_of_grid: Verse}\n{x_campfire_style: folk}\n{x_campfire_hidden}\n| C | G |\n{end_of_grid}",
            ChordProGridSections.withHidden(ChordProGridSections.withSectionStyle(intro.replace("Intro", "Verse"), 0, "folk"), 0, isHidden = true),
        )
        assertEquals(listOf(true, true), ChordProGridSections.sectionsOf(ChordProGridSections.withSectionDuplicated(styled, 0)).map { it.isHidden })
        assertEquals(intro, ChordProGridSections.withHidden(hidden, 0, isHidden = false))
        val repeated = ChordProGridSections.withBarAppended(ChordProGridSections.withPasses(styled, 0, 3), 0, listOf(listOf("D")))
        assertEquals(listOf("{start_of_grid: Verse}", "{x_campfire_style: folk}", "{x_campfire_hidden}"), repeated.lines().take(3))
        assertEquals(listOf(true to "folk"), ChordProGridSections.sectionsOf(repeated).map { it.isHidden to it.styleName })
    }

    @Test
    fun `presence alone hides a grid - and an attribute on its start line never does`() {
        listOf("{x_campfire_hidden}", "{x_campfire_hidden: false}", "{x_campfire_hidden: true}").forEach { line ->
            assertEquals(listOf(true), ChordProGridSections.sectionsOf("{start_of_grid: A}\n| C |\n$line\n{end_of_grid}").map { it.isHidden }, line)
        }
        assertEquals(listOf(false), ChordProGridSections.sectionsOf("{start_of_grid: label=\"A\" x_campfire_hidden=\"true\"}\n| C |\n{end_of_grid}").map { it.isHidden })
        assertEquals(listOf(false), ChordProGridSections.sectionsOf("{start_of_grid: A}\n# {x_campfire_hidden}\n| C |\n{end_of_grid}").map { it.isHidden })
    }

    @Test
    fun `a grid matches a section played the fewest times its chords need`() {
        val sections = ChordProSungSections.sectionsOf(BadMoonSong.text)
        assertEquals(listOf(listOf(MatchingGrid(0, 4)), listOf(MatchingGrid(1, 1))), sections.map { it.matchingGrids })
        assertEquals(listOf(4, null), sections.map { it.sungOver?.times })
        assertEquals(listOf(4, 1), sections.map { it.times })
    }

    @Test
    fun `times is written where it is given and every edit keeps it`() {
        val text = "$intro\n\n{x_campfire_over: Intro}\n[C]One"
        val four = ChordProSungSections.withSungTimes(text, ordinal = 0, times = 4)
        assertEquals("$intro\n\n{x_campfire_over: label=\"Intro\" times=\"4\"}\n[C]One", four)
        assertEquals(text, ChordProSungSections.withSungTimes(four, ordinal = 0, times = null))
        assertEquals("$intro\n\n{x_campfire_over: label=\"Intro\" times=\"1\"}\n[C]One", ChordProSungSections.withSungTimes(four, ordinal = 0, times = 1))
        assertEquals(four, ChordProSungSections.withSungTimes(four, ordinal = 3, times = 2))
        val styled = ChordProSungSections.withSungStyle(four, ordinal = 0, styleName = "folk")
        assertEquals("$intro\n\n{x_campfire_over: label=\"Intro\" times=\"4\"}\n{x_campfire_style: folk}\n[C]One", styled)
        assertEquals(styled.replace("Intro", "Opening"), ChordProGridSections.withLabel(styled, environment = 0, label = "Opening"))
        assertEquals(
            "$intro\n\n{x_campfire_over: label=\"Intro\" times=\"16\"}\n[C]One",
            ChordProSungSections.withSungOver(text, section = 1, name = "Intro", styleName = null, times = 40),
        )
    }

    @Test
    fun `a section writing no times plays as many passes as its chords take and an explicit times wins`() {
        val riff = "{start_of_grid: Riff}\n|: G | C :|\n{end_of_grid}"
        val text = "$riff\n\n{x_campfire_over: Riff}\n[G]One [C]two [G]three [C]four\n\n{x_campfire_over: label=\"Riff\" times=\"3\"}\n[G]Five [C]six"
        assertEquals(listOf(2, 3), ChordProSungSections.sectionsOf(text).map { it.times })
        assertEquals(listOf(4, 4, 6), ChordProPlays.playsOf(ChordProParser.parse(text), player = null).map { it.bars.size })
        val unmatched = "$riff\n\n{x_campfire_over: Riff}\n[D]Seven"
        assertEquals(listOf(1), ChordProSungSections.sectionsOf(unmatched).map { it.times })
        assertEquals(listOf(4, 2), ChordProPlays.playsOf(ChordProParser.parse(unmatched), player = null).map { it.bars.size })
    }

    @Test
    fun `a section bound by its label lists its hidden grid and gets a directive only once something is picked for it or its grid relabelled`() {
        val text = "{start_of_grid: label=\"Chorus\"}\n{x_campfire_hidden}\n| G | C |\n{end_of_grid}\n\n{start_of_chorus}\n[G]One [C]two\n{end_of_chorus}"
        val section = ChordProSungSections.sectionsOf(text).single()
        assertEquals(0, section.grid)
        assertEquals(true, section.sungOver?.isImplicit)
        assertEquals(emptyList(), ChordProSungSuggestions.suggestionsOf(text))
        val relabelled = ChordProGridSections.withLabel(text, environment = 0, label = "Refrain")
        assertEquals(text.replace("Chorus", "Refrain").replace("{start_of_chorus}\n", "{start_of_chorus}\n{x_campfire_over: Refrain}\n"), relabelled)
        assertEquals(0, ChordProSungSections.sectionsOf(relabelled).single().grid)
        assertEquals(
            text.replace("{start_of_chorus}\n", "{start_of_chorus}\n{x_campfire_over: label=\"Chorus\" times=\"2\"}\n"),
            ChordProSungSections.withSungTimes(text, ordinal = 0, times = 2),
        )
    }

    private val hiddenBridge = "{start_of_grid: Bridge}\n{x_campfire_hidden}\n| G | C |\n{end_of_grid}\n\n"

    private fun gridsOf(text: String) = ChordProSungSections.sectionsOf(text).map { it.grid }

    private fun verseRenamed(text: String, label: String?) = ChordProSongBlocks.withBlockRenamed(text, block = 1, environment = "verse", label = label)

    /** What [rename] makes of [text] with each longer start of [name] given in turn, every section playing what it did. */
    private fun typed(text: String, name: String, rename: (String, String) -> String) = name.indices.fold(text) { written, last ->
        rename(written, name.take(last + 1)).also { assertEquals(gridsOf(text), gridsOf(it)) }
    }

    @Test
    fun `a name typed letter by letter past a hidden grid’s label leaves what it leaves written at once`() {
        listOf("{start_of_verse}\n[G]One [C]two\n{end_of_verse}", "[G]One [C]two").forEach { section ->
            val text = hiddenBridge + section
            val atOnce = verseRenamed(text, "Bridge 2")
            assertEquals("$hiddenBridge{start_of_verse: Bridge 2}\n[G]One [C]two\n{end_of_verse}", atOnce)
            assertEquals(atOnce, typed(text, "Bridge 2", ::verseRenamed))
        }
    }

    @Test
    fun `a none a name needed is taken out once the name binds nothing`() {
        val text = "$hiddenBridge{start_of_verse}\n[G]One [C]two\n{end_of_verse}"
        val bound = verseRenamed(text, "Bridge")
        assertEquals("$hiddenBridge{start_of_verse: Bridge}\n{x_campfire_over: none}\n[G]One [C]two\n{end_of_verse}", bound)
        val free = verseRenamed(bound, "Bridge 2")
        assertEquals("$hiddenBridge{start_of_verse: Bridge 2}\n[G]One [C]two\n{end_of_verse}", free)
        assertEquals(listOf(listOf(null), listOf(null), listOf(null)), listOf(text, bound, free).map(::gridsOf))
    }

    @Test
    fun `a none no name needed is kept by a rename`() {
        val text = "$hiddenBridge{start_of_verse: First}\n{x_campfire_over: none}\n[G]One [C]two\n{end_of_verse}"
        assertEquals(text.replace("First", "Second"), verseRenamed(text, "Second"))
    }

    @Test
    fun `a none beside a style line is kept by a rename`() {
        val text = "$hiddenBridge{start_of_verse: Bridge}\n{x_campfire_over: none}\n{x_campfire_style: folk}\n[G]One [C]two\n{end_of_verse}"
        assertEquals(text.replace("verse: Bridge", "verse: Second"), verseRenamed(text, "Second"))
    }

    @Test
    fun `a hidden grid relabelled letter by letter past a section’s kind leaves what it leaves written at once`() {
        val text = "$hiddenBridge{start_of_verse}\n[G]One [C]two\n{end_of_verse}"
        fun relabelled(text: String, label: String) = ChordProGridSections.withLabel(text, environment = 0, label = label)
        assertEquals(text.replace("Bridge", "Verse 2"), relabelled(text, "Verse 2"))
        assertEquals(relabelled(text, "Verse 2"), typed(text, "Verse 2", ::relabelled))
    }
}
