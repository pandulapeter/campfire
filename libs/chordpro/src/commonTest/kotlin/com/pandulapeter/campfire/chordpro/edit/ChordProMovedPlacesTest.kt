/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Where what was put on the lines of a song stands once the song was changed by somebody else. */
class ChordProMovedPlacesTest {

    private val song = """
        {title: Song}

        {sov}
        [G]Morning light is [C]on the river
        [G]Carry me along the [D]shore
        {eov}

        {soc}
        [C]Sing it out, sing it [G]loud
        {eoc}

        {sov}
        [G]Evening comes and finds me waiting
        [G]Nobody is at the [D]door
        {eov}

        {sot}
        e|--0--3--|
        B|--1--0--|
        {eot}
    """.trimIndent()

    private val stroke = LyricMark(tool = LyricMark.Tool.PEN, color = LyricMark.Color.RED, position = 0, path = listOf(0, 0, 9, 9))

    private fun lineOf(text: String, words: String) = text.lines().indexOfFirst { words in it.replace(Regex("\\[[^]]*]"), "") }

    /** Checks that the line of [song] holding [words] is the one of [current] holding [wordsNow], or nowhere for null. */
    private fun assertMoved(current: String, words: String, wordsNow: String? = words) {
        val expected = wordsNow?.let { lineOf(current, it) }
        assertTrue(expected != -1, "No \"$wordsNow\" in:\n$current")
        assertEquals(expected, ChordProMovedPlaces(song, current).lineOf(lineOf(song, words)), "$words in:\n$current")
    }

    private fun markIn(text: String, current: String, line: Int, mark: LyricMark) = ChordProMovedPlaces(text, current).markOf(line, mark)

    @Test
    fun `a line is found once its chords changed and lines were added above it or its section moved`() {
        assertMoved(ChordProTransposer.transposeText(song, 3), "Carry me")
        assertMoved(song.replace("{sov}\n[G]Morning", "{comment: Slowly}\n{sov}\nA new first line\n[G]Morning"), "Carry me")
        val parts = song.split("\n\n")
        val reordered = (parts.take(1) + parts[3] + parts[2] + parts[1] + parts.drop(4)).joinToString("\n\n")
        listOf("Morning", "Carry me", "Sing it", "Evening", "Nobody").forEach { assertMoved(reordered, it) }
    }

    @Test
    fun `a line is found once its words were corrected or some of them replaced`() {
        assertMoved(song.replace("Carry me along", "Cary me allong"), "Carry me", "Cary me")
        assertMoved(song.replace("is at the [D]door", "was ever at my [D]door"), "Nobody")
        // With lines taken out and put in beside it, and as the first and the last of the song.
        assertMoved(song.replace("[G]Evening comes and finds me waiting", "Somebody is calling out my name\n[G]Evenings come and find me waiting"), "Evening", "Evenings")
        assertEquals(0, ChordProMovedPlaces("Hello darkness\nold friend", "Hello, darkness!\nold friends").lineOf(0))
        assertEquals(1, ChordProMovedPlaces("Hello darkness\nold friend", "Hello, darkness!\nold friends").lineOf(1))
    }

    @Test
    fun `what is written into a song is never put on a line found by words that changed`() {
        val line = lineOf(song, "Carry me")
        val current = song.replace("Carry me along", "Cary me along")
        assertMoved(current, "Carry me", "Cary me")
        assertEquals(current, ChordProLyricMarks.withMarksMoved(song, current, setOf(line)) { _, _, _ -> listOf(stroke) })
    }

    @Test
    fun `a reworded line is found in a section that moved`() {
        val parts = song.split("\n\n")
        val moved = (parts.take(1) + parts[3].replace("waiting", "waitin'") + parts[1].replace("Morning light", "Mornin' light") + parts[2] + parts.drop(4)).joinToString("\n\n")
        assertMoved(moved, "Evening")
        assertMoved(moved, "Morning", "Mornin'")
        assertMoved(moved, "Nobody")
    }

    @Test
    fun `a line of chords alone is found whatever became of its chords and the blank lines around it`() {
        val before = "First line\n\n[Am][G]\n\nSecond line\n[C] [D]"
        listOf("[Bm][A]", "[Am] [G] [C]", "[Am][G]").forEach { intro ->
            val places = ChordProMovedPlaces(before, "First line\n\n\n$intro\n\nSecond line\n[C]  [D] [G]")
            assertEquals(listOf<Int?>(0, 3, 5, 6), listOf(0, 2, 4, 5).map(places::lineOf), intro)
        }
    }

    @Test
    fun `a row of chords below one taken out keeps what is its own`() {
        assertEquals(listOf(null, 0, 1), listOf(0, 1, 2).map(ChordProMovedPlaces("[Am] [G]\n[F] [C]\nHello there", "[F] [C]\nHello there")::lineOf))
        // Moved up a tone, the first row is what the second one was.
        assertEquals(listOf<Int?>(0, 1, 2), listOf(0, 1, 2).map(ChordProMovedPlaces("[C]\n[D]\nHello", "[D]\n[E]\nHello")::lineOf))
    }

    @Test
    fun `a refrain corrected everywhere stays with its verse as one more is added or one taken out`() {
        val before = "Oh yeah\nFirst verse\nOh yeah\nSecond verse\nOh yeah"
        fun placesIn(current: String) = ChordProMovedPlaces(before, current).let { places -> before.lines().indices.map(places::lineOf) }
        assertEquals(listOf<Int?>(1, 2, 3, 4, 5), placesIn("Hello\n" + before.replace("Oh yeah", "Oh, yeah!")))
        assertEquals(listOf(null, 0, 1, 2, 3), placesIn(before.replace("Oh yeah", "Oh, yeah!").substringAfter('\n')))
    }

    @Test
    fun `a line corrected is found under however many new ones and a split one is where most of it is`() {
        val added = List(40) { "Number $it is new" }.joinToString("\n")
        assertEquals(41, ChordProMovedPlaces("First\nCarry me along\nLast", "First\n$added\nCary me along\nLast").lineOf(1))
        assertEquals(1, ChordProMovedPlaces("Carry me along the winding shore", "Carry me\nalong the winding shore").lineOf(0))
    }

    @Test
    fun `rows of chords stay between their lines in a song moved to another key with one row more or less`() = repeat(1_000) { seed ->
        val random = Random(seed)
        val rows = listOf("[Am] [G]", "[F] [C]", "[C]", "[D]", "[G] [D] [Em]")
        // The rows before, between, and after lines that stay as they are.
        val before = List(5) { List(random.nextInt(3)) { rows.random(random) } }
        val changed = before.indices.random(random)
        val after = before.mapIndexed { part, partRows -> if (part != changed) partRows else if (random.nextBoolean()) partRows + rows.random(random) else partRows.drop(1) }
        fun linesOf(parts: List<List<String>>) = parts.flatMapIndexed { part, partRows -> partRows.map { part to it } + (part to "Words of part $part") }
        val current = ChordProTransposer.transposeText(linesOf(after).joinToString("\n") { it.second }, random.nextInt(12))
        val places = ChordProMovedPlaces(linesOf(before).joinToString("\n") { it.second }, current)
        linesOf(before).forEachIndexed { line, (part, _) ->
            if (part == changed) return@forEachIndexed
            val expected = line - linesOf(before).indexOfFirst { it.first == part } + linesOf(after).indexOfFirst { it.first == part }
            assertEquals(expected, places.lineOf(line), "Seed $seed, line $line:\n${linesOf(before)}\n$current")
        }
    }

    @Test
    fun `every line of a section is found wherever it moved with its rows of chords and its punctuation changed`() = repeat(1_000) { seed ->
        val random = Random(seed)
        // A row of chords of its own in each, or two alike would be as good as each other.
        val sections = List(random.nextInt(2, 6)) { part ->
            listOf("First words of part$part", "[Am] [G] [C$part]", "Then others in part$part").filterIndexed { line, _ -> line == 0 || random.nextInt(4) > 0 }
        }
        val isRepunctuated = random.nextBoolean()
        val order = sections.indices.shuffled(random)
        fun textOf(parts: List<List<String>>) = parts.joinToString("\n\n") { lines -> "{sov}\n${lines.joinToString("\n")}\n{eov}" }
        fun lineNow(line: String) = if (isRepunctuated && !line.endsWith(']')) "$line!" else line
        val before = textOf(sections)
        val current = textOf(order.map { sections[it].map(::lineNow) })
        val places = ChordProMovedPlaces(before, current)
        sections.flatten().forEach { line ->
            assertEquals(current.lines().indexOf(lineNow(line)), places.lineOf(before.lines().indexOf(line)), "Seed $seed, $line:\n$before\n---\n$current")
        }
    }

    @Test
    fun `a solo of chords alone is found where it was moved to`() {
        val before = "{sov}\nFirst words here\n{eov}\n{start_of_solo}\n[Am] [G]\n{end_of_solo}\n{soc}\nThird thing\n{eoc}"
        assertEquals(7, ChordProMovedPlaces(before, "{sov}\nFirst words here\n{eov}\n{soc}\nThird thing\n{eoc}\n{start_of_solo}\n[Am] [G]\n{end_of_solo}").lineOf(4))
    }

    @Test
    fun `a stroke stays on its syllable as the words are divided otherwise`() {
        val before = "Hal - le - lu - jah"
        assertEquals(listOf(0, 3, 7), listOf("Hal", "le", "jah").map { markIn(before, "Hallelujah", line = 0, mark = stroke.copy(position = before.indexOf(it))).position })
        assertEquals(5, markIn("every day", "everyday", line = 0, mark = stroke.copy(position = "every ".length)).position)
    }

    @Test
    fun `a line written over several is one line and a stroke on any part of it follows its words`() {
        val before = "Hello my \\\ndear old friend\nAfter"
        val current = "New\nHello my \\\nvery dear old friend\nAfter"
        assertEquals(1, ChordProMovedPlaces(before, current).lineOf(0))
        assertEquals("Hello my very ".length, markIn(before, current, line = 0, mark = stroke.copy(position = "Hello my ".length)).position)
    }

    @Test
    fun `every line of a long song is found once its punctuation and its case changed throughout`() {
        val lines = List(200) { "Word$it goes along the winding river number $it" }
        val places = ChordProMovedPlaces(lines.joinToString("\n"), lines.joinToString("\n") { it.replace(" along", ", Along") + "!" })
        assertEquals(lines.indices.toList<Int?>(), lines.indices.map(places::lineOf))
        // No line has the letters it had.
        val respelled = ChordProMovedPlaces(lines.joinToString("\n"), lines.joinToString("\n") { it.replace("winding river", "wïnding rivér") })
        assertEquals(lines.indices.toList<Int?>(), lines.indices.map(respelled::lineOf))
        assertEquals("Word7 goes, ".length, places.markOf(7, stroke.copy(position = "Word7 goes ".length)).position)
    }

    @Test
    fun `equal lines corrected alike each stay in their own place`() {
        val before = "Oh\nHaleluja\nHaleluja\nHaleluja\nAmen"
        val places = ChordProMovedPlaces(before, before.replace("Haleluja", "Hallelujah"))
        assertEquals(listOf<Int?>(0, 1, 2, 3, 4), (0..4).map(places::lineOf))
    }

    @Test
    fun `a line taken out has no place and has it back once the line is`() {
        val without = song.replace("[G]Carry me along the [D]shore\n", "")
        assertMoved(without, "Carry me", null)
        assertMoved(without, "Morning")
        assertMoved(song.replace("[G]Carry me along the [D]shore", "[G]Somewhere birds begin to [D]call"), "Carry me", null)
        // One word in common with a long line does not make a short one the same.
        assertMoved(song.replace("[G]Carry me along the [D]shore", "[G]Carry"), "Carry me", null)
        assertEquals(lineOf(song, "Carry me"), ChordProMovedPlaces(song, song).lineOf(lineOf(song, "Carry me")))
    }

    @Test
    fun `a line is where it is whatever else was put on the song and a line of nothing to draw on is nowhere`() {
        val places = ChordProMovedPlaces(song, song)
        listOf("{title", "{sov}", "{eot}", "e|--0").forEach { assertEquals(null, places.lineOf(song.lines().indexOfFirst { line -> line.startsWith(it) }), it) }
        assertEquals(null, places.lineOf(1))
        assertEquals(null, places.lineOf(1_000))
        // The strokes of either text are no lines a place is found by, nor is their own line anything to put something on.
        val drawn = ChordProLyricMarks.withMarks(song, mapOf(lineOf(song, "Morning") to listOf(stroke), lineOf(song, "Carry me") to listOf(stroke)))
        listOf("Morning", "Carry me", "Nobody").forEach { assertMoved(drawn, it) }
        assertEquals(lineOf(song, "Carry me"), ChordProMovedPlaces(drawn, song).lineOf(lineOf(drawn, "Carry me")))
        assertEquals(null, ChordProMovedPlaces(drawn, song).lineOf(lineOf(drawn, "Morning") - 1))
    }

    @Test
    fun `a stroke on a word that was replaced or respelled stays between the words around it`() {
        fun now(before: String, after: String, at: String) = markIn(before, after, line = 0, mark = stroke.copy(position = before.indexOf(at))).position
        assertEquals("Hello, ".length, now("Hello darkness my friend", "Hello, darkness, my friend!", "darkness"))
        assertEquals("Nobody ".length, now("Nobody is at the door", "Nobody was at the door", "is"))
        assertEquals("Oh Hallel".length, now("Haleluja all day", "Oh Hallelujah all day", "uja"))
        assertEquals("Carry me ".length, now("Carry me along the long shore", "Carry me the long shore", "along"))
    }

    @Test
    fun `a stroke stays on its letters as its line is reworded and goes down to the line it did`() {
        val text = "{sov}\nOne two three\nFour five six\nSeven eight nine\n{eov}"
        val onThree = stroke.copy(position = 8, reach = LyricMark.Reach(position = 13, distance = 300))
        val current = text.replace("One two three", "One and two three")
        assertEquals(onThree.copy(position = 12, reach = LyricMark.Reach(position = 17, distance = 300)), markIn(text, current, line = 1, mark = onThree))
        val down = stroke.copy(fall = LyricMark.Fall(lines = 2, distance = 800))
        val spread = text.replace("Four five six", "Four five six\nAn added line").replace("Seven eight", "Seven, eight")
        assertEquals(down.copy(fall = LyricMark.Fall(lines = 3, distance = 800)), markIn(text, spread, line = 1, mark = down))
        assertEquals(down, markIn(text, text, line = 1, mark = down))
        val toNine = down.copy(fall = LyricMark.Fall(lines = 2, distance = 800, position = 12))
        // The line it goes down to was reworded, and is not the last of its section.
        val toFour = down.copy(fall = LyricMark.Fall(lines = 1, distance = 400))
        assertEquals(toFour.copy(fall = LyricMark.Fall(lines = 2, distance = 400)), markIn(text, text.replace("Four five six", "An added line\nFour and five six"), line = 1, mark = toFour))
        assertEquals(toNine.copy(fall = LyricMark.Fall(lines = 2, distance = 800, position = 16)), markIn(text, text.replace("Seven eight", "Oh, Seven eight"), line = 1, mark = toNine))
    }

    @Test
    fun `a tab moved to another key keeps what was put on it and a stroke its note`() {
        val start = song.lines().indexOf("{sot}")
        val transposed = ChordProTransposer.transposeText("{comment: Capo}\n$song", 2)
        val places = ChordProMovedPlaces(song, transposed)
        assertEquals(start + 1, places.lineOf(start))
        val onSecond = stroke.copy(position = 1, anchor = LyricMark.Anchor.NOTE)
        assertEquals(onSecond, places.markOf(start, onSecond))
        val longer = song.replace("e|--0--3--|\nB|--1--0--|", "e|--7--0--3--|\nB|--8--1--0--|")
        assertEquals(onSecond.copy(position = 2), markIn(song, longer, start, onSecond))
    }

    @Test
    fun `every line left alone keeps a place of its own among its words whatever was done around it`() {
        val words = "love light river home again tonight never say a little heart of stone".split(' ')
        repeat(1_500) { seed ->
            val random = Random(seed)
            fun line() = if (random.nextInt(6) == 0) "[Am] [G]" else List(random.nextInt(1, 6)) { words.random(random) }.joinToString(" ")
            val before = List(random.nextInt(1, 12)) { if (random.nextInt(5) == 0) "" else line() }
            val current = before.flatMap { line ->
                when (random.nextInt(10)) {
                    8 -> if (line.endsWith(']')) listOf(line) else listOf(line.replace(" ", ", ").uppercase())
                    9 -> if (line.endsWith(']')) listOf(line) else listOf(line.replaceFirst(" ", " \\\n"))
                    0 -> emptyList()
                    1 -> listOf(line(), line)
                    2 -> when {
                        line.isEmpty() -> listOf(line)
                        line.endsWith(']') -> listOf("$line [C]")
                        else -> listOf(line.dropLast(1))
                    }
                    3 -> listOf("[G]$line")
                    else -> listOf(line)
                }
            }
            val places = ChordProMovedPlaces(before.joinToString("\n"), current.joinToString("\n"))
            // One written over several is at the first of them.
            val starts = current.runningFold(0) { start, line -> start + line.lines().size }
            fun lineOf(line: Int) = places.lineOf(line)?.let(starts::indexOf)
            val found = before.indices.filter { before[it].isNotEmpty() }.mapNotNull { line -> lineOf(line)?.let { line to it } }
            val context = "Seed $seed:\n${before.joinToString("\n")}\n---\n${current.joinToString("\n")}\n---\n$found"
            assertEquals(found.size, found.distinctBy { it.second }.size, context)
            assertTrue(found.all { (_, now) -> current.getOrNull(now).orEmpty().isNotEmpty() }, context)
            found.filter { (line, _) -> '[' !in before[line] }.forEach { (line, now) ->
                repeat(before[line].length + 1) { at ->
                    val moved = places.markOf(line, stroke.copy(position = at)).position
                    assertTrue(moved in 0..current[now].removePrefix("[G]").length, "$at of $line is at $moved\n$context")
                }
            }
            // A line of words there as often as before is never taken for gone, nor for another one.
            before.filter { it.isNotEmpty() && '[' !in it }.distinct().forEach { line ->
                val now = current.map { it.removePrefix("[G]") }
                if (now.count { it == line } < before.count { it == line }) return@forEach
                before.indices.filter { before[it] == line }.forEach { assertEquals(line, now[assertNotNull(lineOf(it), context)], context) }
            }
        }
    }

    @Test
    fun `places in a long song changed throughout are found in time in proportion`() {
        val kinds = listOf<(Int) -> Pair<String, String>>(
            { size -> List(size) { "Line number $it of the song" }.let { lines -> lines.joinToString("\n") to lines.joinToString("\n") { it.replace("song", "songs") } } },
            { size -> List(size) { if (it % 2 == 0) "La la la" else "Other $it" }.let { it.joinToString("\n") to it.reversed().joinToString("\n") } },
            { size -> List(size) { "Word$it here" }.let { lines -> lines.joinToString("\n") to lines.mapIndexed { index, line -> if (index % 2 == 0) line else "$line too" }.joinToString("\n") } },
            { size -> List(size / 4) { "{sot}\ne|--${it % 20}--|\n{eot}\n" }.let { it.joinToString("\n") to it.joinToString("\n").replace("--|", "-5-|") } },
        )
        kinds.forEach { kind ->
            assertTakesTimeInProportion(wholeSize = 12_800, inputOf = kind) { (before, current) -> ChordProMovedPlaces(before, current).lineOf(0) }
        }
    }
}
