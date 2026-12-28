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

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChordProSungSuggestionsTest {

    private val intro = "{start_of_grid: Intro}\n| G | C |\n{end_of_grid}"

    @Test
    fun `the sections with no backing are offered the first grid they match`() {
        val text = "$intro\n\n[G]One [C]two\n\n[G]Three\n[C]four [G]five [C]six\n\n{start_of_chorus}\n[D]Seven\n{end_of_chorus}\n\n{chorus}"
        val suggestion = ChordProSungSuggestions.suggestionsOf(text).single()
        assertEquals(0, suggestion.environment)
        assertEquals("Intro", suggestion.name)
        assertEquals(listOf(1, 2), suggestion.sections.map { it.section })
        val taken = ChordProSungSuggestions.withSuggestionTaken(text, environment = 0)
        val sections = ChordProSungSections.sectionsOf(taken)
        assertEquals(listOf(0, 0, null, null), sections.map { it.grid })
        assertEquals(listOf(null, null), sections.take(2).map { it.sungOver?.times })
        assertEquals(listOf(1, 2), sections.take(2).map { it.times })
        assertEquals(emptyList(), ChordProSungSuggestions.suggestionsOf(taken))
        assertEquals(taken, ChordProSungSuggestions.withSuggestionTaken(taken, environment = 0))
    }

    @Test
    fun `a grid found by no name of its own is offered to nobody`() {
        val text = "$intro\n\n$intro\n\n{start_of_grid}\n| G | C |\n{end_of_grid}\n\n[G]One [C]two"
        assertEquals(mapOf(0 to "Intro"), ChordProSungSections.gridNamesOf(text))
        assertEquals(listOf(0), ChordProSungSuggestions.suggestionsOf(text).map { it.environment })
        val unnamed = "{start_of_grid}\n| G | C |\n{end_of_grid}\n\n[G]One [C]two"
        assertEquals(emptyList(), ChordProSungSuggestions.suggestionsOf(unnamed))
    }

    @Test
    fun `a grid playing the section through once is offered before one going round`() {
        val text = "$intro\n\n{start_of_grid: Solo}\n| G | C | D | C |\n{end_of_grid}\n\n[G]One [C]two [D]three [C]four\n\n[G]Five [C]six"
        val sections = ChordProSungSections.sectionsOf(text)
        assertEquals(listOf(MatchingGrid(environment = 1, times = 1)), sections[0].matchingGrids)
        assertEquals(listOf(MatchingGrid(environment = 0, times = 1)), sections[1].matchingGrids)
        val long = "$intro\n\n{start_of_grid: Solo}\n| G | C | G | C |\n{end_of_grid}\n\n[G]One [C]two [G]three [C]four"
        assertEquals(listOf(1, 0), ChordProSungSections.sectionsOf(long).single().matchingGrids.map { it.environment })
        assertEquals("Solo", ChordProSungSuggestions.suggestionsOf(long).single().name)
    }

    private fun hiddenGrid(name: String, bars: String) = "{start_of_grid: $name}\n{x_campfire_hidden}\n$bars\n{end_of_grid}"

    private fun part(kind: String, over: String?, lines: Int) =
        "{start_of_$kind}\n" + over?.let { "{x_campfire_over: $it}\n" }.orEmpty() + "[D]Words\n".repeat(lines) + "{end_of_$kind}"

    private val oneChordSong = listOf(
        hiddenGrid("Verse", "| D | D | D | D |\n| D | D | D | D |"),
        part("verse", over = "Verse", lines = 4),
        hiddenGrid("Chorus", "| D | . | D | . |"),
        part("chorus", over = "Chorus", lines = 1),
    ).joinToString("\n\n")

    private fun matchesOfLast(text: String) = ChordProSungSections.sectionsOf(text).last().matchingGrids.map { it.environment }

    @Test
    fun `of two grids matching alike the one nearest the section’s length comes first`() {
        assertEquals(listOf(1, 0), matchesOfLast(oneChordSong + "\n\n" + part("bridge", over = "none", lines = 1)))
        assertEquals(listOf(0, 1), matchesOfLast(oneChordSong + "\n\n" + part("bridge", over = "none", lines = 4)))
        val wordsOnly = "{start_of_bridge}\n[D]One\nTwo\nThree\nFour\n{end_of_bridge}"
        assertEquals(listOf(0, 1), matchesOfLast("$oneChordSong\n\n$wordsOnly"), "lines with no chord of their own")
    }

    @Test
    fun `of two grids matching alike the one named after the section comes first whatever its length`() {
        assertEquals(listOf(1, 0), matchesOfLast(oneChordSong + "\n\n" + part("chorus", over = "none", lines = 4)))
        val labelled = oneChordSong.replace("grid: Chorus", "grid: Pre-chorus") + "\n\n{start_of_bridge: Pre chorus}\n" + "[D]Words\n".repeat(4) + "{end_of_bridge}"
        assertEquals(listOf(1, 0), matchesOfLast(labelled))
    }

    @Test
    fun `the section’s label comes before its kind and a numbered kind counts as the kind`() {
        val grids = listOf(hiddenGrid("Pre-chorus", "| D | D | D | D |"), hiddenGrid("Verse 1", "| D | D | D | D | D | D | D | D |"), part("bridge", over = "Verse 1", lines = 4)).joinToString("\n\n")
        assertEquals(listOf(0, 1), matchesOfLast(grids + "\n\n{start_of_verse: Pre-chorus}\n{x_campfire_over: none}\n" + "[D]Words\n".repeat(4) + "{end_of_verse}"))
        assertEquals(listOf(1, 0), matchesOfLast(grids + "\n\n{start_of_verse: Verse 2}\n[D]Words\n{end_of_verse}"))
    }

    @Test
    fun `length is judged at the song’s own pace and not at all where nothing is sung over a grid`() {
        val grids = hiddenGrid("Long", "| D |" + " D |".repeat(15)) + "\n\n" + hiddenGrid("Short", "| D |" + " D |".repeat(7))
        val verse = "[D]Words\n".repeat(4)
        assertEquals(listOf(0, 1), matchesOfLast("$grids\n\n{x_campfire_over: Long}\n$verse\n{x_campfire_over: Short}\n[D]One\n[D]Two\n\n$verse"))
        assertEquals(listOf(0, 1), matchesOfLast("$grids\n\n$verse"))
    }

    @Test
    fun `a grid no name finds never takes the suggestion of one that has a name`() {
        val sung = hiddenGrid("Riff", "| D | D | D | D | D | D | D | D |") + "\n\n" + part("verse", over = "Riff", lines = 4)
        val paragraph = "[D]One line"
        listOf("{start_of_grid}\n| D | D |\n{end_of_grid}", hiddenGrid("Riff", "| D | D |")).forEach { nameless ->
            assertEquals(0, ChordProSungSuggestions.suggestionsOf("$sung\n\n$nameless\n\n$paragraph").single().environment)
        }
    }

    @Test
    fun `in any song a section matching a grid a name finds is offered one and the one of its label before its equals`() {
        var offered = 0
        var wholeOverPartial = 0
        repeat(400) { seed ->
            val random = Random(seed)
            val names = listOf("Verse", "Chorus", "Chorus 2", "Bridge", "Pre-chorus", "Pre-chorus 2", null)
            val chords = listOf("D", "D", "G")
            val blocks = List(random.nextInt(2, 6)) {
                val bars = List(random.nextInt(1, 9)) { chords.random(random) + if (random.nextInt(4) == 0) " . . ${chords.random(random)}" else "" }.joinToString(" | ", "| ", " |")
                "{start_of_grid${names.random(random)?.let { ": $it" }.orEmpty()}}\n$bars\n{end_of_grid}"
            } + List(random.nextInt(2, 6)) {
                val kind = listOf("verse", "chorus", "bridge").random(random)
                val over = names.random(random)?.takeIf { random.nextBoolean() }?.let { "{x_campfire_over: $it}\n" }.orEmpty()
                val lines = List(random.nextInt(1, 5)) { List(random.nextInt(1, 4)) { "[${chords.random(random)}]words" }.joinToString(" ") }.joinToString("\n")
                "{start_of_$kind${names.random(random)?.let { ": $it" }.orEmpty()}}\n$over$lines\n{end_of_$kind}"
            }
            val text = blocks.shuffled(random).joinToString("\n\n")
            val found = ChordProSungSections.gridNamesOf(text)
            val suggested = ChordProSungSuggestions.suggestionsOf(text).flatMap { suggestion -> suggestion.sections.map { it.section to suggestion.environment } }.toMap()
            ChordProSungSections.sectionsOf(text).filter { it.grid == null }.forEach { section ->
                val matches = section.matchingGrids.filter { it.environment in found }
                assertEquals(matches.isNotEmpty(), section.section in suggested, text)
                val taken = matches.firstOrNull { it.environment == suggested[section.section] } ?: return@forEach
                val equals = matches.filter { it.times == taken.times && it.folds == taken.folds }
                val name = (section.label ?: ChordProPlays.kindNameOf(section.type)).orEmpty().lowercase()
                fun isNamedAlike(match: MatchingGrid) = found.getValue(match.environment).lowercase() == name
                fun isNumberedAlike(match: MatchingGrid) = found.getValue(match.environment).lowercase().removeSuffix(" 2") == name.removeSuffix(" 2")
                assertEquals(equals.any(::isNamedAlike), isNamedAlike(taken), text)
                assertEquals(equals.any(::isNumberedAlike), isNumberedAlike(taken), text)
                if (equals.none(::isNumberedAlike)) assertEquals(equals.any { it.isWhole }, taken.isWhole, text)
                assertTrue(matches.none { it.folds == taken.folds && it.times < taken.times }, text)
                offered++
                if (taken.isWhole && equals.any { !it.isWhole }) wholeOverPartial++
            }
        }
        // The songs are only a proof where they hold both kinds of match.
        assertTrue(offered > 100 && wholeOverPartial > 5, "$offered sections offered a grid, $wholeOverPartial over a partial one")
    }

    @Test
    fun `a label naming another part than the section’s kind is the only name it has`() {
        val grids = listOf(hiddenGrid("Bridge", "| D | D | D | D | D | D | D | D |"), hiddenGrid("Pre-Chorus", "| D | D |"), part("bridge", over = "Bridge", lines = 4)).joinToString("\n\n")
        assertEquals(listOf(1, 0), matchesOfLast(grids + "\n\n{start_of_bridge: Pre-Chorus 2}\n" + "[D]Words\n".repeat(4) + "{end_of_bridge}"))
    }

    @Test
    fun `one section on the wrong grid and a chorus called again do not set the song’s pace`() {
        val grids = hiddenGrid("Long", "| D |" + " D |".repeat(15)) + "\n\n" + hiddenGrid("Short", "| D |" + " D |".repeat(7))
        val sung = "$grids\n\n" + part("verse", over = "Short", lines = 4) + "\n\n"
        val waiting = "\n\n" + part("bridge", over = "none", lines = 4)
        assertEquals(listOf(1, 0), matchesOfLast(sung + part("verse", over = "Long", lines = 1) + waiting))
        assertEquals(listOf(1, 0), matchesOfLast(sung + part("verse", over = "Short", lines = 4) + "\n\n" + part("verse", over = "Long", lines = 1) + waiting))
        val recalled = sung + part("verse", over = "Short", lines = 4) + "\n\n" + part("chorus", over = "Long", lines = 1) + "\n\n{chorus}\n\n{chorus}"
        assertEquals(listOf(1, 0), matchesOfLast(recalled + waiting))
    }

    @Test
    fun `a grid no section is sung over yet is suggested by its name`() {
        val text = listOf(hiddenGrid("Verse", "| D | D | D | D |\n| D | D | D | D |"), "{start_of_grid: Chorus}\n| D | . | D | . |\n{end_of_grid}", part("verse", over = "Verse", lines = 4))
            .joinToString("\n\n")
        assertEquals(listOf(1, 0), matchesOfLast(text + "\n\n" + part("chorus", over = null, lines = 4)))
    }

    @Test
    fun `backing added everywhere plays a part over the song’s own grid before new bars matching as well`() {
        val text = "{start_of_verse}\n[G]a [C]b\n{end_of_verse}\n\n{start_of_grid: Chorus}\n| D | G | C | C |\n{end_of_grid}\n\n{start_of_chorus}\n[D]up [G]a [C]b\n{end_of_chorus}"
        val written = ChordProAddedBacking.withBackingAddedEverywhere(text, labelOf = { "New" }, beatsPerBar = 4) as BackingAddition.Written
        assertEquals("Chorus", ChordProSungSections.sectionsOf(written.text).last().sungOver?.name)
    }

    @Test
    fun `a grid playing the section’s chords whole comes before one nearer its length that leaves some out or adds one`() {
        val pickup = listOf(hiddenGrid("Bridge", "| C | F | G | G |"), hiddenGrid("Riff", "| F | G |"), "{start_of_verse}\n{x_campfire_over: Riff}\n[F]la [G]la\n{end_of_verse}")
        assertEquals(listOf(0, 1), matchesOfLast((pickup + "{start_of_verse: Outro}\n[C]Oh [F]la [G]la\n{end_of_verse}").joinToString("\n\n")))
        val turnaround = listOf(hiddenGrid("Riff", "| C | F . . G |"), hiddenGrid("Bridge", "| C | C | F | F |"), hiddenGrid("Pace", "| A | A |"), "{start_of_verse}\n{x_campfire_over: Pace}\n[A]la\n{end_of_verse}")
        assertEquals(listOf(1, 0), matchesOfLast((turnaround + "{start_of_verse: Outro}\n[C]Oh [F]la\n{end_of_verse}").joinToString("\n\n")))
    }

    @Test
    fun `new bars playing a part’s chords whole come before the song’s own that leave one out`() {
        val text = "{start_of_verse}\n[D]a\n[G]b\n[C]c\n{end_of_verse}\n\n" + hiddenGrid("Riff", "| G | C |") + "\n\n{start_of_chorus}\n[D]up [D]and [G]a [C]b\n{end_of_chorus}"
        val written = ChordProAddedBacking.withBackingAddedEverywhere(text, labelOf = { "New" }, beatsPerBar = 4) as BackingAddition.Written
        assertEquals("New", ChordProSungSections.sectionsOf(written.text).last().sungOver?.name)
    }

    @Test
    fun `a run to be folded is as long as one round of it`() {
        val text = listOf(
            hiddenGrid("Short", "| D | G | D | G |"),
            hiddenGrid("Long", "| D | D | G | G | D | D | G | G |"),
            hiddenGrid("Pace", "| A | A | A | A |"),
            "{start_of_verse}\n{x_campfire_over: Pace}\n[A]la\n{end_of_verse}",
            "{start_of_bridge}\n[D]One [G]two\n{end_of_bridge}",
        ).joinToString("\n\n")
        assertEquals(listOf(1, 0), matchesOfLast(text))
    }

    @Test
    fun `a number written before a name is no part of it`() {
        val grids = listOf(hiddenGrid("1. versszak", "| D | D | D | D | D | D | D | D |"), hiddenGrid("Refrén", "| D | D |"), part("verse", over = "1. versszak", lines = 4)).joinToString("\n\n")
        assertEquals(listOf(0, 1), matchesOfLast(grids + "\n\n{start_of_verse: 2. versszak}\n[D]Words\n{end_of_verse}"))
    }

    @Test
    fun `backing added everywhere takes the bars suggested first`() {
        val text = oneChordSong + "\n\n" + part("bridge", over = null, lines = 1)
        val written = ChordProAddedBacking.withBackingAddedEverywhere(text, labelOf = { "New" }, beatsPerBar = 4) as BackingAddition.Written
        assertEquals(1, ChordProSungSections.sectionsOf(written.text).last().grid)
    }

    @Test
    fun `a reading for the suggestions matches only the sections with no backing and offers what a full one does`() {
        val text = "$intro\n\n{x_campfire_over: Intro}\n[G]One [C]two\n\n[G]Three [C]four\n\n{start_of_grid: Solo}\n| G | D |\n{end_of_grid}\n\n{chorus}"
        val all = ChordProSungSections.sectionsOf(text)
        val read = ChordProSungSections.sectionsOf(text, SectionMatches.SUGGESTIONS)
        assertEquals(listOf(listOf(0), listOf(0)), all.map { lyric -> lyric.matchingGrids.map { it.environment } })
        assertEquals(listOf(emptyList(), listOf(0)), read.map { lyric -> lyric.matchingGrids.map { it.environment } })
        assertEquals(listOf(emptyList(), emptyList()), read.map { it.similarGrids })
        assertEquals(all.map { it.copy(matchingGrids = emptyList(), similarGrids = emptyList()) }, read.map { it.copy(matchingGrids = emptyList(), similarGrids = emptyList()) })
        val names = ChordProSungSections.gridNamesOf(text)
        assertEquals(ChordProSungSuggestions.suggestionsOf(all, names).map { it.environment }, ChordProSungSuggestions.suggestionsOf(read, names).map { it.environment })
        assertEquals(List(2) { emptyList() }, ChordProSungSections.sectionsOf(text, SectionMatches.NONE).map { it.matchingGrids })
    }
}
