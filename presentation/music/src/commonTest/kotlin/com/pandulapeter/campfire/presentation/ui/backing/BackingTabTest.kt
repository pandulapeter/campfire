/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.chordpro.model.TabTuning
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabPlayback
import com.pandulapeter.campfire.data.model.preferences.BackingChannel
import com.pandulapeter.campfire.data.model.preferences.BackingMixer
import com.pandulapeter.campfire.metronome.api.model.AccompanimentHit
import com.pandulapeter.campfire.metronome.api.model.InstrumentVoice
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BackingTabTest {

    private suspend fun loopOf(
        text: String,
        pitch: BackingPitch = BackingPitch(0, 0),
        selectors: List<String> = listOf("guitar"),
        onlyTab: Int? = null,
    ) = backingLoopOf(BackingSource(text = text, pitch = pitch, tabs = player(selectors), onlyTab = onlyTab), emptyMap(), referencePitch = 440)!!

    private fun BackingLoop.tabHits(): List<AccompanimentHit> = accompaniment.tracks[tabTrack!!].hits

    /** Whether [hits] start at [ticks], each no earlier and no later than humanizing moves a hit at 120 a minute or slower (10 ms). */
    private fun assertStartAt(ticks: List<Int>, hits: List<AccompanimentHit>) {
        assertEquals(ticks.size, hits.size)
        ticks.zip(hits).forEach { (tick, hit) -> assertTrue(hit.tick - tick in 0..HUMANIZED_TICKS, "$tick heard at ${hit.tick}") }
    }

    @Test
    fun `Amazing Grace’s first bar is six eighths of 3·4 at the pitches the tab writes`() = runTest {
        val loop = loopOf(played(AMAZING_GRACE))
        val firstBar = loop.tabHits().filter { it.tick < 1_440 }
        assertStartAt(listOf(0, 240, 480, 720, 960, 1_200), firstBar)
        assertEquals(listOf(43, 55, 59, 67, 59, 55), firstBar.map { it.hit.notes.single() })
        assertEquals(setOf(InstrumentVoice.GUITAR), firstBar.map { it.hit.voice }.toSet())
        assertEquals(6, loop.accompaniment.bars)
    }

    @Test
    fun `a note rings to the next note on its string and else to the bar’s end`() {
        val bar = tabOf(AMAZING_GRACE).bars.first()
        val sounds = tabSoundsOf(bar, swing = null)
        assertEquals(listOf(0.0 to 1.0, 1 / 6.0 to 5 / 6.0, 2 / 6.0 to 4 / 6.0, 3 / 6.0 to 1.0, 4 / 6.0 to 1.0, 5 / 6.0 to 1.0), sounds.map { it.start to it.end })
    }

    @Test
    fun `a tab in another meter is a span of its own between two sections`() = runTest {
        val text = "{time: 4/4}\n{start_of_grid}\n| C . . . |\n{end_of_grid}\n\n{time: 6/8}\n{start_of_tab}\n{x_campfire_tab: play=\"true\"}\n" +
            "$SIX_EIGHTHS\n{end_of_tab}\n\n{time: 4/4}\n{start_of_grid}\n| G . . . |\n{end_of_grid}"
        val loop = loopOf(text)
        assertEquals(listOf(TimeSignature(4, 4), TimeSignature(6, 8), TimeSignature(4, 4)), loop.accompaniment.spans.map { it.timeSignature })
        assertEquals(listOf(0, 1, 2), loop.accompaniment.spans.map { it.firstBar })
        assertEquals(listOf(false to 0, true to 0, false to 1), loop.spans.map { it.isTab to it.environment })
        assertStartAt(listOf(1_920, 2_400, 2_880, 3_360, 3_840, 4_320), loop.tabHits())
    }

    @Test
    fun `a capo and a transposition move a tab as they move the chords`() = runTest {
        val loop = loopOf(played(AMAZING_GRACE), pitch = BackingPitch(shapeTransposition = 2, capo = 1))
        assertEquals(listOf(46, 58, 62, 70, 62, 58), loop.tabHits().take(6).map { it.hit.notes.single() })
    }

    @Test
    fun `a mandolin tab is heard on the mandolin each note on its pair`() = runTest {
        val loop = loopOf(played(MANDOLIN), selectors = listOf("mandolin"))
        val hits = loop.tabHits()
        assertEquals(30, hits.size)
        assertTrue(hits.all { it.hit.voice == InstrumentVoice.MANDOLIN && it.hit.partners == it.hit.notes })
        assertEquals(55 + 2, hits.first().hit.notes.single())
    }

    @Test
    fun `a tab naming no style plays no band`() = runTest {
        val loop = loopOf("{x_campfire_style: rock}\n" + played(AMAZING_GRACE))
        assertEquals(0, loop.styles.sumOf { it.trackCount })
        assertEquals(listOf(null), loop.instruments)
        assertEquals(0, loop.tabTrack)
    }

    @Test
    fun `a tab with a style and no chord names plays its drums alone`() = runTest {
        val text = "{time: 3/4}\n" + STYLE + "{start_of_tab}\n{x_campfire_tab: play=\"true\"}\n{x_campfire_style: Band}\n$SIX_EIGHTHS\n{end_of_tab}"
        val loop = loopOf(text)
        assertEquals(listOf(BackingInstrument.KICK, BackingInstrument.GUITAR, null), loop.instruments)
        assertTrue(loop.accompaniment.tracks[0].hits.isNotEmpty())
        assertTrue(loop.accompaniment.tracks[1].hits.isEmpty())
        assertEquals(6, loop.tabHits().size)
    }

    @Test
    fun `a style under a tab swings its off-beat moments and none leaves them straight`() = runTest {
        val swung = STYLE.replace("label=\"Band\"", "label=\"Band\" swing=\"1\"")
        val withStyle = loopOf(swung + played(AMAZING_GRACE).replace("play=\"true\"}\n", "play=\"true\"}\n{x_campfire_style: Band}\n"))
        assertStartAt(listOf(0, 320, 480, 800, 960, 1_280), withStyle.tabHits().take(6))
        assertStartAt(listOf(0, 240, 480, 720, 960, 1_200), loopOf(swung + played(AMAZING_GRACE)).tabHits().take(6))
    }

    @Test
    fun `the Tabs row of the mixer sets the tab’s track alone`() = runTest {
        val loop = loopOf(STYLE + played(AMAZING_GRACE).replace("play=\"true\"}\n", "play=\"true\"}\n{x_campfire_style: Band}\n"))
        val mixer = BackingMixer(channels = mapOf("tab" to BackingChannel(volume = 0.5f), "drums" to BackingChannel(volume = 0.8f)))
        assertEquals(listOf(0.8f, 1f, 0.5f), loop.mixedBy(mixer).tracks.map { it.level })
        assertEquals("tab", BackingMixKind.TAB.id)
    }

    @Test
    fun `an unreadable bar sounds nothing and keeps its length and its chords`() = runTest {
        val loop = loopOf(played(LONG_ROAD_NORTH_INTRO))
        assertEquals(4, loop.accompaniment.bars)
        assertTrue(loop.tabHits().isEmpty())
    }

    @Test
    fun `a tab alone loops its own bars whether or not the song plays it`() = runTest {
        val text = "{start_of_grid}\n| C . . . |\n{end_of_grid}\n\n$AMAZING_GRACE"
        val loop = loopOf(text, onlyTab = 0)
        assertEquals(6, loop.accompaniment.bars)
        assertEquals(listOf(BackingLoopSpan(environment = 0, firstBar = 0, bars = 6, styleIndex = 0, isTab = true)), loop.spans)
        assertNull(backingLoopOf(BackingSource(text = text, onlyTab = 0), emptyMap(), referencePitch = 440))
    }

    @Test
    fun `a tab the file does not play is not heard in the song`() = runTest {
        val loop = loopOf("{start_of_grid}\n| C . . . |\n{end_of_grid}\n\n$AMAZING_GRACE")
        assertNull(loop.tabTrack)
        assertEquals(1, loop.accompaniment.bars)
    }

    @Test
    fun `the same input gives the same hits`() = runTest {
        assertEquals(loopOf(played(AMAZING_GRACE)).accompaniment, loopOf(played(AMAZING_GRACE)).accompaniment)
    }

    @Test
    fun `the page names a tab’s bars apart from a grid’s of the same number`() {
        val text = "{start_of_grid}\n| C . . . |\n{end_of_grid}\n\n" + played(AMAZING_GRACE)
        val heard = songBackingPlaysOf(ChordProParser.parse(text), text, player(listOf("guitar")))!!.heard
        assertEquals(listOf(false to 0) + List(6) { true to it }, heard.map { it.isTab to it.index })
        assertEquals(listOf(0), heard.filter { it.isGridAtPlace }.map { it.environment })
    }

    @Test
    fun `a verse sung over a riff plays the riff’s notes under it twice and lights each chord as it is sung`() = runTest {
        val loop = loopOf(RIFF_SONG)
        assertEquals(4, loop.accompaniment.bars)
        val roots = loop.tabHits().groupBy { it.tick / 1_920 }.mapValues { (_, hits) -> hits.map { it.hit.notes.single() }.toSet() }
        assertEquals(mapOf(0 to setOf(40), 1 to setOf(45), 2 to setOf(40), 3 to setOf(45)), roots)
        val plays = songBackingPlaysOf(ChordProParser.parse(RIFF_SONG), RIFF_SONG, player(listOf("guitar")))!!
        assertEquals(List(4) { true to 0 }, plays.heard.map { it.isTab to it.sung })
        assertEquals(listOf(0, 1, 2, 3), plays.heard.map { plays.sungLines.heardAt(it, 0.5)?.chord })
    }

    @Test
    fun `a tab looping alone lights none of the words a section sung after its place opens with`() {
        val text = played(RIFF_SONG.replace("[E5]Down the road", "Oh, [E5]down the road"))
        val grids = songGridBackingOf(ChordProParser.parse(text), text, builtIns = null, tabs = player(listOf("guitar")))!!
        val lastBar = grids.heardOfTab(0).last()
        assertEquals(0, grids.sungHeardAt(lastBar, fraction = 0.9, tabAlone = null)?.sung, "The lead-in is not heard over the tab’s end in the song.")
        assertNull(grids.sungHeardAt(lastBar, fraction = 0.9, tabAlone = 0))
    }

    private fun tabOf(text: String) = ChordProTabPlayback.tabsOf(ChordProParser.parse(text), player(listOf("guitar"))).single()

    /** [tab] played at its place in the song. */
    private fun played(tab: String) = tab.replace(Regex("(\\{start_of_tab[^}]*\\}\n)"), "$1{x_campfire_tab: play=\"true\"}\n")

    private fun player(selectors: List<String>) = TabPlayer(
        selectors = selectors,
        tuning = null,
        hidesTabs = false,
        assumedTuning = { notes, selector ->
            TUNINGS.firstOrNull { it.instrument == selector && it.strings.size == notes.size } ?: TUNINGS.firstOrNull { it.strings.size == notes.size }
        },
        stringName = { it.toString() },
        notation = ChordNotation.STANDARD,
    )

    private companion object {
        /** A stand-in riff of two bars, its chords named over the staff, and a verse sung over it twice. */
        val RIFF_SONG = """
            {start_of_tab: Riff}
              E5       A5
            e|--------|--------|
            B|--------|--------|
            G|--------|--------|
            D|--------|--------|
            A|--------|-0-0-0-0|
            E|-0-0-0-0|--------|
            {end_of_tab}

            {start_of_verse}
            {x_campfire_over: Riff}
            [E5]Down the road [A5]I go, [E5]never coming [A5]home
            {end_of_verse}
        """.trimIndent()

        /** At 120 a minute, the 10 ms a hit is moved later at most, in ticks. */
        const val HUMANIZED_TICKS = 10

        val TUNINGS = listOf(
            TabTuning("guitar", listOf(40, 45, 50, 55, 59, 64)),
            TabTuning("mandolin", listOf(55, 62, 69, 76)),
        )

        /** A style of a kick on every beat and a guitar strumming, in 3/4 and 6/8 both being six eighths. */
        val STYLE = "{x_campfire_start_of_style: label=\"Band\" time=\"3/4\"}\n{x_campfire_track: kick: x . x . x .}\n" +
            "{x_campfire_track: guitar: x . x . x .}\n{x_campfire_end_of_style}\n\n"

        /** A bar of six even notes on the open top string of a six-string staff, which says the guitar. */
        val SIX_EIGHTHS = (listOf("e|-0-0-0-0-0-0-|") + listOf("B", "G", "D", "A", "E").map { "$it|-------------|" }).joinToString("\n")

        const val AMAZING_GRACE = """{tempo: 80}
{time: 3/4}

{start_of_tab: Picking pattern}
  G             G7            C
e|-------3-----|-------1-----|-------0-----|
B|-----0---0---|-----0---0---|-----1---1---|
G|---0-------0-|---0-------0-|---0-------0-|
D|-------------|-------------|-------------|
A|-------------|-------------|-3-----------|
E|-3-----------|-3-----------|-------------|

  Em            D             G
e|-------0-----|-------2-----|-------3-----|
B|-----0---0---|-----3---3---|-----0---0---|
G|---0-------0-|---2-------2-|---0-------0-|
D|-------------|-0-----------|-------------|
A|-------------|-------------|-------------|
E|-0-----------|-------------|-3-----------|
{end_of_tab}"""

        const val MANDOLIN = """{tempo: 236}
{time: 6/8}

{start_of_tab-mandolin: Picking pattern}
  Am            C             D             F             E7
E|-------0-----|-------0-----|-------2-----|-------1-----|-------0-----|
A|-----3---3---|-----3---3---|-----0---0---|-----0---0---|-----2---2---|
D|---2-------2-|---2-------2-|---0-------0-|---3-------3-|---0-------0-|
G|-2-----------|-0-----------|-2-----------|-5-----------|-1-----------|
{end_of_tab}"""

        const val LONG_ROAD_NORTH_INTRO = """{tempo: 112}
{time: 4/4}

{start_of_tab: Intro riff}
  G                   C                   D                   G
e|-------3-------3---|-------0-------0---|-------2-------2---|-------3-------3---|
B|-----0---0-------0-|-----1---1-------1-|-----3---3-------3-|-----0---0-------0-|
G|---0-------0-------|---0-------0-------|---2-------2-------|---0-------0-------|
D|-------------------|-2-----------------|-0-----------------|-------------------|
A|-------------------|-3-----------------|-------------------|-------------------|
E|-3-----------------|-------------------|-------------------|-3-----------------|
{end_of_tab}"""
    }
}
