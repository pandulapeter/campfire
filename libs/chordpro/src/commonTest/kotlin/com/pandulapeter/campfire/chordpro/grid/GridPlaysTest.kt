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
import com.pandulapeter.campfire.chordpro.assertTakesLessThan
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The grids a section matches and comes close to, read with each play of each grid read once for every section
 * ([GridPlays]), held to the same answers as each pair tried on its own, over the songs of these tests and generated ones
 * whose sections are their grids' passes sung with pickups, turnarounds, and chords changed, dropped, or added.
 */
class GridPlaysTest {

    @Test
    fun `each play read once for every section gives the answers each pair tried on its own does`() {
        val texts = listOf(BadMoonSong.text, OhioSong.text, ShookSong.text) + (1..SONGS).map { generated(Random(it)) }
        var matched = 0
        var similar = 0
        texts.forEach { text ->
            val song = ChordProNotation.normalized(ChordProParser.readAsWritten(text).song, ChordNotation.STANDARD)
            val grids = GridFinder(song).grids
            val plays = grids.map(::GridPlays)
            song.blocks.filterIsInstance<ChordProBlock.Section>().map { it.lines }.filter { lines -> lines.any { it is ChordProLine.Lyrics } }.forEach { lines ->
                val written = ChordProSungBars.Written(lines)
                val read = plays.map { it.matchingTimes(written) to it.matchingRuns(written) }
                assertEquals(grids.map { timesOnItsOwn(it, lines) to runsOnItsOwn(it, lines) }, read, text)
                matched += read.count { it.first != null || it.second != null }
                val chordLines = ChordProChartFromChords.chordLinesOf(lines)
                val close = SimilarGrids.of(plays, chordLines, matching = emptySet())
                assertEquals(similarOnItsOwn(grids, chordLines), close, text)
                similar += close.size
            }
        }
        // The corpus is only a proof where it holds both kinds of answer.
        assertTrue(matched > SONGS && similar > SONGS, "$matched matches and $similar similar grids")
    }

    @Test
    fun `reading a long song’s sections with no backing takes a few times as long as reading them unmatched`() {
        val text = (0 until 160).joinToString("\n\n") { part ->
            val chords = List(3) { CHORDS[(part * (it * 3 + 1) + it) % CHORDS.size] }
            "{start_of_grid: label=\"Part $part\"}\n| ${chords[0]} | ${chords[1]} |\n| ${chords[2]} | ${chords[0]} |\n{end_of_grid}\n\n" +
                "[${chords[0]}]One [${chords[1]}]two,\n[${chords[2]}]three [${chords[0]}]four"
        }
        // The two readings run different code, so timing the baseline warms only what they share: on the JVM the first runs of
        // the matching are interpreted and take many times its compiled ones, more of them than a busy runner fits into the
        // second the comparison gives the input, so the matching is run before it is timed.
        repeat(20) { ChordProSungSections.sectionsOf(text, SectionMatches.SUGGESTIONS) }
        assertTakesLessThan(times = 24, baseline = SectionMatches.NONE, input = SectionMatches.SUGGESTIONS) { ChordProSungSections.sectionsOf(text, it) }
    }

    @Test
    fun `a grid’s bars are read once for every verse sung over it`() {
        val grid = "{start_of_grid: Riff}\n" + List(120) { "| C | G | Am | F |" }.joinToString("\n") + "\n{end_of_grid}\n\n"
        val song = { verses: Int -> ChordProParser.parse(grid + "{start_of_verse}\n{x_campfire_over: Riff}\n[D]one [E]two\n{end_of_verse}\n\n".repeat(verses)) }
        assertTakesLessThan(times = 24, baseline = song(1), input = song(64)) { ChordProPlays.playsOf(it, player = null) }
    }

    private fun timesOnItsOwn(grid: PlayableGrid, lines: List<ChordProLine>) =
        (1..MatchingGrid.MAX_TIMES).firstOrNull { ChordProSungBars.matches(lines, grid.passesPlayed(it)) }

    private fun runsOnItsOwn(grid: PlayableGrid, lines: List<ChordProLine>) =
        if (grid.folds < 2) null else (1..MatchingGrid.MAX_TIMES).firstOrNull { ChordProSungBars.matches(lines, grid.runsPlayed(it)) }

    /** [SimilarGrids.of] as it reads every pass of every grid for each section and compares each, however long. */
    private fun similarOnItsOwn(grids: List<PlayableGrid>, lines: List<List<String>>): List<SimilarGrid> {
        val names = lines.flatten().map { it.trim() }
        val sung = names.filterIndexed { index, name -> index == 0 || names[index - 1] != name }
        val allowed = sung.size / 4
        if (allowed == 0) return emptyList()
        return grids.mapNotNull { grid ->
            val pass = SimilarGrids.mergedNamesOf(grid.pass).takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            (1..MatchingGrid.MAX_TIMES)
                .takeWhile { times -> pass.size * times - sung.size <= allowed }
                .map { times -> times to distance(sung, SimilarGrids.mergedNamesOf(grid.passesPlayed(times))) }
                .minByOrNull { it.second }
                ?.takeIf { (_, differences) -> differences in 1..allowed }
                ?.let { (times, differences) -> SimilarGrid(grid.environment, times, differences) }
        }.sortedWith(compareBy({ it.differences }, { it.times }))
    }

    private fun distance(from: List<String>, to: List<String>): Int {
        var previous = IntArray(to.size + 1) { it }
        from.forEachIndexed { i, name ->
            val current = IntArray(to.size + 1)
            current[0] = i + 1
            to.forEachIndexed { j, other -> current[j + 1] = minOf(previous[j + 1] + 1, current[j] + 1, previous[j] + if (name == other) 0 else 1) }
            previous = current
        }
        return previous[to.size]
    }

    /** A song of a few grids, each followed by sections sung over some pass of one of them, as written or changed. */
    private fun generated(random: Random): String {
        val grids = List(random.nextInt(1, 5)) { List(random.nextInt(1, 7)) { bar(random) } }
        return grids.mapIndexed { index, bars ->
            val grid = "{start_of_grid: label=\"G$index\"}\n" + bars.chunked(4).joinToString("\n") { row -> "| " + row.joinToString(" | ") + " |" } + "\n{end_of_grid}"
            val sections = List(random.nextInt(1, 4)) { section(random, grids[random.nextInt(grids.size)]) }
            (listOf(grid) + sections).joinToString("\n\n")
        }.joinToString("\n\n")
    }

    /** A bar of one chord, two, a chord with silence, or a turnaround struck after its downbeat. */
    private fun bar(random: Random) = when (random.nextInt(6)) {
        0 -> "${chord(random)} . ${chord(random)} ."
        1 -> "${chord(random)} . . ${chord(random)}"
        2 -> "${chord(random)} . . . ${chord(random)}"
        3 -> "N.C."
        else -> chord(random)
    }

    /** Lyric lines over the chords of [bars] played one to three times, perhaps with a pickup, a chord changed, or one left out. */
    private fun section(random: Random, bars: List<String>): String {
        val names = List(random.nextInt(1, 4)) { bars.flatMap { bar -> bar.split(" ").filter { it != "." } } }.flatten().toMutableList()
        when (random.nextInt(6)) {
            0 -> names.add(0, chord(random))
            1 -> if (names.size > 1) names.removeAt(names.lastIndex)
            2 -> names[random.nextInt(names.size)] = chord(random)
            3 -> names.add(random.nextInt(names.size + 1), chord(random))
        }
        return names.chunked(random.nextInt(1, 5)).joinToString("\n") { line -> line.joinToString(" ") { "[$it]la" } }
    }

    private fun chord(random: Random) = CHORDS[random.nextInt(CHORDS.size)]

    private companion object {
        const val SONGS = 400
        val CHORDS = listOf("C", "G", "Am", "F", "D", "Em", "N.C.")
    }
}
