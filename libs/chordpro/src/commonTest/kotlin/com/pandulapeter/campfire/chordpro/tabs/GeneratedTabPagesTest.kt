/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.tabs

import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.model.GridToken
import com.pandulapeter.campfire.testing.HardName
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * A tab cut into pages anywhere, each page asking for the chords of its own systems. What a page must say is worked out here
 * from the music the text was written from: every system of it, with the chords written over it, each once.
 *
 * A page does not say the chord sounding where it starts, and has no row for a system with no names: whether nothing is
 * written over a system or something that is not read as chords cannot be told apart, and a wrong chord is worse than none.
 */
class GeneratedTabPagesTest {

    /** A way real files are written that a rule for the tidy ones gets wrong: each is generated alone, then all together. */
    private enum class Kind { TIDY, UNNAMED_SYSTEMS, UNREADABLE_NAMES, NAMES_OFF_THEIR_FRET, MUTED_STRUMS, NO_BAR_LINES, REPEATS }

    @Test
    fun `each page of a tab names the chords written over its systems and no other`() = forEachKind { kinds, random ->
        val systems = random.systems(kinds)
        val first = random.nextInt(systems.size)
        val page = first..random.nextInt(first, systems.size)
        val starts = systems.runningFold(0) { start, system -> start + system.lines.size }
        val lines = systems.flatMap { it.lines }
        val actual = ChordProTabChords.rowsOf(lines, ChordNotation.STANDARD, shownLines = page.map { starts[it] + random.nextInt(systems[it].lines.size) }.toSet()).map { it.words() }
        val expected = expectedRows(systems.slice(page))
        if (expected == actual) null else "Systems $page of\n${lines.joinToString("\n")}\nare $actual rather than $expected"
    }

    private fun forEachKind(failureOf: (Set<Kind>, Random) -> String?) {
        val failures = (Kind.entries.map { setOf(it) } + listOf(Kind.entries.toSet())).mapNotNull { generated ->
            SEEDS.firstNotNullOfOrNull { seed ->
                val random = Random(seed)
                (1..RUNS).firstNotNullOfOrNull { failureOf(generated, random) }?.let { "$generated, seed $seed: $it" }
            }
        }
        assertTrue(failures.isEmpty(), failures.joinToString("\n\n"))
    }

    /** One moment of a bar: the [chord] written over it, [shift] columns right of it, and whether it is a fret or an x. */
    private class Strike(val chord: String?, val shift: Int, val isMuted: Boolean)

    private class TabBar(val strikes: List<Strike>, val opens: Boolean, val closes: Boolean)

    private class TabSystem(val bars: List<TabBar>, val isBarred: Boolean, private val unreadable: String?) {
        val chords = bars.flatMap { it.strikes }.mapNotNull { it.chord }
        val lines = buildLines()

        private fun buildLines(): List<String> {
            val names = StringBuilder()
            val frets = StringBuilder("e|")
            bars.forEachIndexed { index, bar ->
                if (bar.opens) frets.append(':')
                frets.append('-')
                bar.strikes.forEach { strike ->
                    strike.chord?.let { names.append(it.padStart(frets.length + strike.shift + it.length - names.length)) }
                    frets.append((if (strike.isMuted) "x" else "3").padEnd(STRIKE_WIDTH, '-'))
                }
                if (bar.closes) frets.append(':')
                if (isBarred || index < bars.lastIndex) frets.append('|')
            }
            val staff = frets.toString()
            return listOfNotNull(unreadable ?: names.toString().takeIf { chords.isNotEmpty() }, staff, "B" + staff.drop(1).map { if (it == '3' || it == 'x') '-' else it }.joinToString(""))
        }
    }

    private fun Random.systems(kinds: Set<Kind>): List<TabSystem> = List(nextInt(1, 6)) {
            val unreadable = if (Kind.UNREADABLE_NAMES in kinds && nextBoolean()) UNREADABLE.random(this) else null
            val isNamed = unreadable == null && (Kind.UNNAMED_SYSTEMS !in kinds || nextBoolean())
            val isBarred = Kind.NO_BAR_LINES !in kinds || nextBoolean()
            val sizes = List(if (isBarred) nextInt(1, 4) else 1) { nextInt(1, 4) }
            // A system said to be named has a name somewhere.
            val named = nextInt(sizes.size).let { it to nextInt(sizes[it]) }
            val bars = sizes.mapIndexed { bar, size ->
                TabBar(
                    strikes = List(size) { strike ->
                        Strike(
                            chord = if (isNamed && (nextInt(3) == 0 || named == bar to strike)) CHORDS.random(this) else null,
                            shift = if (Kind.NAMES_OFF_THEIR_FRET in kinds) nextInt(-1, 2) else 0,
                            isMuted = Kind.MUTED_STRUMS in kinds && nextBoolean(),
                        )
                    },
                    opens = isBarred && Kind.REPEATS in kinds && nextInt(3) == 0,
                    closes = isBarred && Kind.REPEATS in kinds && nextInt(3) == 0,
                )
            }
            TabSystem(bars, isBarred, unreadable)
        }

    private fun expectedRows(systems: List<TabSystem>): List<List<String>> {
        var isHeld = false
        return systems.filter { it.chords.isNotEmpty() }.map { system ->
            // The names alone where there are no bars, one written twice being two.
            if (!system.isBarred) return@map system.chords.also { isHeld = true }
            system.bars.flatMapIndexed { bar, written ->
                val chords = written.strikes.mapNotNull { it.chord }.withoutRepeats()
                val said = chords.ifEmpty { listOf(if (isHeld) "%" else ".") }
                isHeld = isHeld || chords.isNotEmpty()
                listOf(barLine(closes = bar > 0 && system.bars[bar - 1].closes, opens = written.opens)) + said
            } + barLine(closes = system.bars.last().closes, opens = false)
        }
    }

    private fun barLine(closes: Boolean, opens: Boolean) = (if (closes) ":" else "") + "|" + (if (opens) ":" else "")

    private fun List<GridToken>.words() = map { token ->
        when (token) {
            is GridToken.Bar -> token.text
            is GridToken.Chord -> token.name
            GridToken.Beat -> "."
            is GridToken.Repeat -> token.text
            is GridToken.Strum -> token.text
            is GridToken.Text -> token.text
        }
    }

    private companion object {
        val SEEDS = 1..20
        const val RUNS = 100
        const val STRIKE_WIDTH = 6
        val CHORDS = listOf("Am", "G", "C", "D7", "F#m")
        val UNREADABLE = listOf("  N.C.", "  Am let ring", "  C5   slide", "  |Am       |G", "  Am, G", "  B") +
            listOf(HardName.HEBREW, HardName.THAI, HardName.EMOJI_JOINED, HardName.CASE_CHANGES_LENGTH, HardName.LONG_WORD).map { "  " + it.text }

        /** A chord restated before another in its bar is one. */
        fun List<String>.withoutRepeats() = filterIndexed { index, name -> index == 0 || this[index - 1] != name }
    }
}
