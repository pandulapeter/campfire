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

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.grid.GridPlayedChord
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.chordpro.model.TabTuning
import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChordProTabPlaybackTest {

    @Test
    fun `Amazing Grace’s picking pattern reads six eighths a bar from the pad dash`() {
        val tab = tabsOf(RealTabs.AMAZING_GRACE).single()
        assertEquals(6, tab.bars.size)
        assertTrue(tab.bars.all { it.isReadable && it.steps == 6 })
        tab.bars.forEach { bar -> assertEquals(listOf(0, 1, 2, 3, 4, 5), bar.moments.map { it.step }) }
        val first = tab.bars.first()
        assertEquals(2..14, first.columns)
        assertEquals(listOf(3, 5, 7, 9, 11, 13), first.moments.map { it.column })
        assertEquals(listOf(43, 55, 59, 67, 59, 55), first.moments.map { moment -> moment.notes.single().pitch })
        assertEquals(listOf(5, 2, 1, 0, 1, 2), first.moments.map { moment -> moment.notes.single().string })
        assertEquals(listOf("G", "G7", "C", "Em", "D", "G"), tab.bars.map { it.chords.chords.single().name })
        assertEquals(listOf(6.0), tab.bars.first().chords.chords.map { it.cells })
        assertEquals("80" to "3/4", tab.tempo to tab.time)
        assertEquals("guitar", tab.tuning?.instrument)
        assertEquals(listOf(1..6, 1..6, 1..6, 8..13, 8..13, 8..13), tab.bars.map { it.lines })
        assertTrue(tab.isPlayed)
    }

    @Test
    fun `House of the Rising Sun’s five versions read every bar in 6-8`() {
        val tabs = tabsOf(RealTabs.HOUSE_OF_THE_RISING_SUN)
        assertEquals(listOf("guitar", "ukulele", "mandolin", "banjo", "bass"), tabs.map { it.selector })
        assertEquals(listOf("guitar", "ukulele", "mandolin", "banjo", "bass"), tabs.map { it.tuning?.instrument })
        tabs.forEach { tab ->
            assertEquals(5, tab.bars.size)
            assertTrue(tab.bars.all { it.isReadable && it.steps == 6 })
            assertEquals(listOf("Am", "C", "D", "F", "E7"), tab.bars.map { it.chords.chords.single().name })
        }
        assertTrue(tabs.dropLast(1).all { tab -> tab.bars.all { bar -> bar.moments.map { it.step } == listOf(0, 1, 2, 3, 4, 5) } })
        val bass = tabs.last()
        assertEquals(listOf(listOf(0, 3)), bass.bars.map { bar -> bar.moments.map { it.step } }.distinct())
        assertEquals(listOf(33, 28), bass.bars.first().moments.map { it.notes.single().pitch })
        assertEquals(69, tabs[1].bars.first().moments[3].notes.single().pitch)
        assertEquals(62 + 2, tabs[3].bars.first().moments[3].notes.single().pitch)
    }

    @Test
    fun `The Long Road North’s intro reads no bar and its solo only its first system`() {
        val (intro, solo) = tabsOf(RealTabs.THE_LONG_ROAD_NORTH)
        assertEquals(listOf(false, false, false, false), intro.bars.map { it.isReadable })
        assertTrue(intro.bars.all { it.moments.isEmpty() })
        assertFalse(intro.hasReadableBar)
        assertEquals(listOf(true, true, true, true, false, false, false, false), solo.bars.map { it.isReadable })
        assertTrue(solo.bars.take(4).all { it.steps == 8 })
        assertEquals(listOf("G", "C", "D", "G"), intro.bars.map { it.chords.chords.single().name })
    }

    @Test
    fun `a bar two placements read alike is readable and one they read apart is not - keeping its chords`() {
        val alike = tabsOf("{time: 4/4}\n{sot}\ne|0---------------|\n{eot}").single().bars.single()
        assertTrue(alike.isReadable)
        assertEquals(listOf(0), alike.moments.map { it.step })
        val apart = tabsOf("{time: 4/4}\n{sot}\n   D5\ne|-0-0-0-0-|--7--|\n{eot}").single().bars
        assertEquals(listOf(true, false), apart.map { it.isReadable })
        assertEquals(emptyList(), apart.last().moments)
        assertEquals(listOf("D5"), apart.last().chords.chords.map { it.name })
        assertEquals(12..16, apart.last().columns)
    }

    @Test
    fun `no time signature reads the bar in 4-4`() {
        val bar = tabsOf("{sot}\ne|-0-0-0-0-0-0-0-0-|\n{eot}").single().bars.single()
        assertEquals(8, bar.steps)
        assertNull(tabsOf("{sot}\ne|-0-0-0-0-0-0-0-0-|\n{eot}").single().time)
    }

    @Test
    fun `a target after a technique is legato at its own moment - and a muted note - a harmonic - and a ghost note play nothing`() {
        fun notesOf(bar: String) = tabsOf("{time: 4/4}\n{sot}\n${guitarStaff(bar)}\n{eot}").single().bars.single().also { assertTrue(it.isReadable) }
            .moments.map { moment -> moment.notes.map { it.fret to it.isLegato } }
        listOf("5h7", "7p5", "5/7", "7\\5", "5s7", "7b9").forEach { written ->
            assertEquals(listOf(listOf(written.first().digitToInt() to false), listOf(written.last().digitToInt() to true)), notesOf("-$written-------------"), written)
        }
        assertEquals(listOf(listOf(7 to false), listOf(9 to true), listOf(7 to true)), notesOf("-7b9r7-----------"))
        assertEquals(listOf(listOf(5 to false)), notesOf("-5~~x-x-----------"))
        assertEquals(listOf(emptyList(), listOf(5 to false)), notesOf("<12>-5-----------"))
        assertEquals(listOf(emptyList(), listOf(7 to false)), notesOf("(5)--7-----------"))
    }

    @Test
    fun `a two-digit fret is one note at its first column`() {
        val bar = tabsOf("{time: 4/4}\n{sot}\n${guitarStaff("-12--12--------")}\n{eot}").single().bars.single()
        assertEquals(listOf(3, 7), bar.moments.map { it.column })
        assertEquals(listOf(76, 76), bar.moments.map { it.notes.single().pitch })
    }

    @Test
    fun `a number past every neck keeps its moment and sounds nothing`() {
        fun fretsOf(number: String) = tabsOf("{time: 4/4}\n{sot}\n${guitarStaff("-$number--5--".padEnd(25, '-'))}\n{eot}").single().bars.single().moments.map { moment -> moment.notes.map { it.fret } }
        listOf("24", "27", "75", "99").forEach { assertEquals(listOf(listOf(it.toInt()), listOf(5)), fretsOf(it), it) }
        listOf("100", "753", "2147483647", "9999999999", "00000000000000000100").forEach { assertEquals(listOf(emptyList(), listOf(5)), fretsOf(it), it) }
    }

    @Test
    fun `a chord of one and two digit frets is one moment whichever end they are aligned to`() {
        listOf("-10-10--8-10", "-10-10-8--10", "-10-10-08-10").forEach { low ->
            val bar = tabsOf("{time: 4/4}\n" + riffOf(low)).single().bars.single()
            assertEquals(8, bar.steps, low)
            assertEquals(listOf(0, 1, 2, 3, 5, 7), bar.moments.map { it.step }, low)
            assertEquals(listOf(10, 10, 8), bar.moments[2].notes.map { it.fret }, low)
            assertEquals(listOf(3, 4, 5), bar.moments[2].notes.map { it.string }, low)
        }
        val aligned = tabsOf("{time: 4/4}\n" + riffOf("-10-10--8-10")).single().bars.single()
        assertEquals(listOf(9, 10), aligned.moments[2].columns)
        assertEquals(9, aligned.moments[2].column)
    }

    @Test
    fun `fret numbers overlapping in a chain never put two of one string in a moment`() {
        val bar = tabsOf("{time: 4/4}\n{sot}\ne|12-12-----------|\nB|-10-------------|\nG|--10------------|\nD|----------------|\nA|----------------|\nE|----------------|\n{eot}").single().bars.single()
        assertTrue(bar.moments.all { moment -> moment.notes.distinctBy { it.string }.size == moment.notes.size })
    }

    /** The first bar of a riff of fifths, [low] its lowest string's four chords. */
    private fun riffOf(low: String) = listOf("e", "B", "G").joinToString("\n", prefix = "{sot}\n", postfix = "\n") { "$it|${"-".repeat(26)}|" } +
        "D|-12-12-10-12--------------|\nA|-12-12-10-12----12----11--|\nE|$low--------------|\n{eot}"

    @Test
    fun `a system with no bar line is one bar`() {
        val tab = tabsOf("{time: 4/4}\n{sot}\ne-0---0---0---0--\nB-1---1---1---1--\n{eot}").single()
        assertEquals(1, tab.bars.size)
        assertEquals(listOf(0, 1, 2, 3), tab.bars.single().moments.map { it.step })
    }

    @Test
    fun `a bar after two pad dashes starts on its first note where the steps then fill it exactly`() {
        val bar = tabsOf(staffOf("--0-2-3-0-2-3-0-2-")).single().writtenBars.single()
        assertEquals((0..7).toList(), bar.moments.map { it.step * 8 / bar.steps })
        assertTrue(tabsOf("{time: 3/4}\n" + staffOf("--8-----")).single().writtenBars.single().isReadable)
    }

    @Test
    fun `a line of tab with no bar lines and a bar only some strings have a bar line in play nothing`() {
        val unclosed = tabsOf(staffOf("--0-----2-----3-----0-----2-----3--").replace("--|", "--")).single()
        assertEquals(listOf(TabSilence.NO_BAR_LINES), unclosed.writtenBars.single().silences)
        val uneven = "{sot}\nG|-1-2-3-4-|-1-2-3-4-|\nD|----------|--------|\nA|---------|---------|\nE|---------|---------|\n{eot}"
        assertEquals(listOf(TabSilence.UNEVEN_BAR_LINES), tabsOf(uneven).single().writtenBars.single().silences)
    }

    /** A guitar staff whose low string holds [notes] between its bar lines. */
    private fun staffOf(notes: String) = "{sot}\n" + "eBGDA".map { "$it|${"-".repeat(notes.length)}|" }.joinToString("\n") + "\nE|$notes|\n{eot}"

    @Test
    fun `a count after a system plays it so many times and a repeat inside one plays its bars twice`() {
        val counted = tabsOf("{time: 4/4}\n{sot}\ne|-0-0-0-0-|-2-2-2-2-| x3\n{eot}").single()
        assertEquals(2, counted.writtenBars.size)
        assertEquals(listOf(0, 1, 0, 1, 0, 1), counted.bars.map { it.bar })
        val repeated = tabsOf("{time: 4/4}\n{sot}\ne|-0-0-0-0-|:-2-2-2-2-|-3-3-3-3-:|-5-5-5-5-|\n{eot}").single()
        assertEquals(listOf(0, 1, 2, 1, 2, 3), repeated.bars.map { it.bar })
        assertTrue(repeated.bars.all { it.isReadable })
        val fromTheStart = tabsOf("{time: 4/4}\n{sot}\ne|:-0-0-0-0-:|-2-2-2-2-|\n{eot}").single()
        assertEquals(listOf(0, 0, 1), fromTheStart.bars.map { it.bar })
        val unpaired = tabsOf("{time: 4/4}\n{sot}\ne|-0-0-0-0-:|-2-2-2-2-|\n{eot}").single()
        assertEquals(listOf(0, 1), unpaired.bars.map { it.bar })
    }

    @Test
    fun `a chord name takes effect at the first step at or after its column - a repeated one being no change`() {
        val bars = tabsOf("{time: 3/4}\n{sot}\n  G   C     C     G\ne|-0-0-0-0-0-0-|-0-0-0-0-0-0-|\n{eot}").single().bars
        assertEquals(listOf(GridPlayedChord("G", 2.0), GridPlayedChord("C", 4.0)), bars[0].chords.chords)
        assertEquals(listOf(GridPlayedChord("C", 1.0), GridPlayedChord("G", 5.0)), bars[1].chords.chords)
        val nameless = tabsOf("{sot}\ne|-0-0-0-0-0-0-0-0-|\n{eot}").single().bars.single()
        assertEquals(listOf(GridPlayedChord(null, 8.0)), nameless.chords.chords)
    }

    @Test
    fun `an unnamed staff is in the standard tuning the player assumes - and one nothing settles sounds nothing`() {
        val unnamed = tabsOf("{time: 4/4}\n{sot}\n|-0-0-0-0-|\n|-0-0-0-0-|\n|-0-0-0-0-|\n|-0-0-0-0-|\n|-0-0-0-0-|\n|-0-0-0-0-|\n{eot}").single()
        assertEquals(GUITAR, unnamed.tuning)
        assertEquals(listOf(64, 59, 55, 50, 45, 40), unnamed.bars.single().moments.first().notes.map { it.pitch })
        val unsettled = tabsOf("{time: 4/4}\n{sot}\nD|-0-0-0-0-|\n|-0-0-0-0-|\n|-0-0-0-0-|\n|-0-0-0-0-|\n|-0-0-0-0-|\n|-0-0-0-0-|\n{eot}").single()
        assertNull(unsettled.tuning)
        assertTrue(unsettled.bars.single().isReadable)
        assertTrue(unsettled.bars.single().moments.all { it.notes.isEmpty() })
        assertFalse(unsettled.hasReadableBar)
        assertNull(tabsOf("{time: 4/4}\n{sot}\n|-0-0-0-0-|\n|-0-0-0-0-|\n|-0-0-0-0-|\n{eot}").single().tuning)
    }

    @Test
    fun `a selector group gives every version - its play and style lines - and a tab with no staff gives nothing`() {
        val text = "{start_of_tab-guitar: Riff}\n{x_campfire_tab: play=\"false\"}\n{x_campfire_style: folk}\ne|-0-0-0-0-|\n{end_of_tab}\n\n" +
            "{start_of_tab-bass: Riff}\nG|-0-0-0-0-|\nD|---------|\nA|---------|\nE|---------|\n{end_of_tab}\n\n{sot}\nAm  C\nsome words\n{eot}"
        val tabs = tabsOf(text)
        assertEquals(listOf(0 to "guitar", 1 to "bass"), tabs.map { it.environment to it.selector })
        assertEquals(listOf(false to "folk", true to null), tabs.map { it.isPlayed to it.style })
        assertEquals(listOf("Riff", "Riff"), tabs.map { it.label })
        assertEquals(43, tabs.last().bars.single().moments.first().notes.single().pitch)
    }

    @Test
    fun `a tab cut by a blank line or a comment is read as one - a run its own system`() {
        val tab = tabsOf("{time: 4/4}\n{sot}\ne|-0-0-0-0-|\n\ne|-2-2-2-2-|\n{c: again}\ne|-3-3-3-3-|\n{eot}").single()
        assertEquals(listOf(0, 1, 2), tab.bars.map { it.system })
        assertEquals(listOf(0..0, 1..1, 2..2), tab.bars.map { it.lines })
    }

    @Test
    fun `a system of thousands of bars is read in time in proportion to its width`() {
        assertTakesTimeInProportion(
            wholeSize = 16_384,
            inputOf = { bars -> ChordProParser.parse("{time: 4/4}\n{sot}\n" + listOf("e", "B", "G", "D", "A", "E").joinToString("\n") { "$it|" + "1|".repeat(bars) } + "\n{eot}") },
            read = { song -> ChordProTabPlayback.tabsOf(song, PLAYER) },
        )
    }

    /** A guitar's staff of one bar, [bar] on its top string. */
    private fun guitarStaff(bar: String) = "e|$bar|\n" + listOf("B", "G", "D", "A", "E").joinToString("\n") { "$it|${"-".repeat(bar.length)}|" }

    private fun tabsOf(text: String) = ChordProTabPlayback.tabsOf(ChordProParser.parse(text), PLAYER)

    internal companion object {
        val GUITAR = TabTuning("guitar", listOf(40, 45, 50, 55, 59, 64))
        val BASS = TabTuning("bass", listOf(28, 33, 38, 43))
        val UKULELE = TabTuning("ukulele", listOf(67, 60, 64, 69))
        val MANDOLIN = TabTuning("mandolin", listOf(55, 62, 69, 76))
        val BANJO = TabTuning("banjo", listOf(67, 50, 55, 59, 62))
        val STANDARD_TUNINGS = listOf(GUITAR, BASS, UKULELE, MANDOLIN, BANJO)
        val NOTE_NAMES = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

        val PLAYER = TabPlayer(
            selectors = listOf("guitar"),
            tuning = GUITAR,
            hidesTabs = false,
            assumedTuning = { notes, selector ->
                STANDARD_TUNINGS.firstOrNull { it.instrument == selector && it.strings.size == notes.size }
                    ?: STANDARD_TUNINGS.firstOrNull { it.strings.size == notes.size }
            },
            stringName = { note -> NOTE_NAMES[note.mod(12)] },
            notation = ChordNotation.STANDARD,
        )
    }
}
