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
import kotlin.test.assertNotNull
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
        val loop = loopOf((AMAZING_GRACE))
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
        val text = "{time: 4/4}\n{start_of_grid}\n| C . . . |\n{end_of_grid}\n\n{time: 6/8}\n{start_of_tab}\n" +
            "$SIX_EIGHTHS\n{end_of_tab}\n\n{time: 4/4}\n{start_of_grid}\n| G . . . |\n{end_of_grid}"
        val loop = loopOf(text)
        assertEquals(listOf(TimeSignature(4, 4), TimeSignature(6, 8), TimeSignature(4, 4)), loop.accompaniment.spans.map { it.timeSignature })
        assertEquals(listOf(0, 1, 2), loop.accompaniment.spans.map { it.firstBar })
        assertEquals(listOf(false to 0, true to 0, false to 1), loop.spans.map { it.isTab to it.environment })
        assertStartAt(listOf(1_920, 2_400, 2_880, 3_360, 3_840, 4_320), loop.tabHits())
    }

    @Test
    fun `a capo and a transposition move a tab as they move the chords`() = runTest {
        val loop = loopOf((AMAZING_GRACE), pitch = BackingPitch(shapeTransposition = 2, capo = 1))
        assertEquals(listOf(46, 58, 62, 70, 62, 58), loop.tabHits().take(6).map { it.hit.notes.single() })
    }

    @Test
    fun `a tab after a key change keeps its bars and its time and sounds in the new key`() = runTest {
        // Every bar gains a digit where 8 becomes 10, one bar of two does, every bar loses one where 10 becomes 8, and an
        // open string would go below the neck, which the page puts an octave up and the band plays where it is written.
        listOf("8" to "8", "8" to "5", "10" to "10", "0" to "3").forEach { (first, second) ->
            val bars = listOf(first, second).joinToString("|") { fret -> "--$fret".padEnd(8, '-') + "--$fret".padEnd(8, '-') }
            val tab = "{start_of_tab: Solo}\n  C\n" + listOf("e|$bars|", "B|", "G|", "D|", "A|", "E|")
                .joinToString("\n") { if (it.length > 2) it else it + "-".repeat(16) + "|" + "-".repeat(16) + "|" } + "\n{end_of_tab}\n"
            val plain = loopOf(GRID + tab + GRID)
            val writtenNotes = listOf(first, first, second, second).map { 64 + it.toInt() }
            assertEquals(writtenNotes, plain.tabHits().map { it.hit.notes.single() })
            listOf(2, -2).forEach { change ->
                listOf(BackingPitch(0, 0), BackingPitch(shapeTransposition = 3, capo = 1)).forEach { pitch ->
                    val text = "$GRID{transpose: $change}\n$tab$GRID"
                    val loop = loopOf(text, pitch = pitch)
                    val heard = songBackingPlaysOf(ChordProParser.parse(text), text, player(listOf("guitar")))!!.heard
                    assertEquals(heard.size, loop.accompaniment.bars, "Frets $first and $second moved by $change")
                    assertEquals(plain.spans, loop.spans)
                    assertEquals(plain.tabHits().map { it.tick }, loop.tabHits().map { it.tick })
                    assertEquals(writtenNotes.map { it + change + pitch.shapeTransposition + pitch.capo }, loop.tabHits().map { it.hit.notes.single() })
                }
            }
        }
    }

    @Test
    fun `the chords over a tab after a key change are the band’s in the new key`() = runTest {
        val tab = "{start_of_tab: Solo}\n  C\ne|--8-----|\nB|--------|\nG|--------|\nD|--------|\nA|--------|\nE|--------|\n{end_of_tab}\n"
        fun songWith(opening: String) = "{time: 3/4}\n{x_campfire_style: Band}\n$STYLE$GRID$opening$tab"
        fun BackingLoop.guitarOverTab() = accompaniment.tracks[1].hits.filter { it.tick >= 2 * 1_440 }.map { it.hit.notes.map { note -> note % 12 }.toSet() }
        assertEquals(loopOf(songWith("").replace("  C\ne|", "  D\ne|")).guitarOverTab(), loopOf(songWith("{transpose: 2}\n")).guitarOverTab())
        assertTrue(loopOf(songWith("{transpose: 2}\n")).guitarOverTab().isNotEmpty())
    }

    @Test
    fun `a verse sung after a key change over a grid before it plays as many bars as the page counts`() = runTest {
        val text = "$GRID{transpose: 2}\n{start_of_verse}\n{x_campfire_over: Verse}\n[C]one [G]two\n[C]three [G]four\n{end_of_verse}\n"
        val heard = songBackingPlaysOf(ChordProParser.parse(text), text, player(listOf("guitar")))!!.heard
        assertEquals(6, heard.size)
        assertEquals(heard.size, loopOf(text).accompaniment.bars)
    }

    @Test
    fun `a mandolin tab is heard on the mandolin each note on its pair`() = runTest {
        val loop = loopOf((MANDOLIN), selectors = listOf("mandolin"))
        val hits = loop.tabHits()
        assertEquals(30, hits.size)
        assertTrue(hits.all { it.hit.voice == InstrumentVoice.MANDOLIN && it.hit.partners == it.hit.notes })
        assertEquals(55 + 2, hits.first().hit.notes.single())
    }

    @Test
    fun `a tab naming no style plays over the song’s band`() = runTest {
        val loop = loopOf("{x_campfire_style: Band}\n" + STYLE + AMAZING_GRACE)
        assertEquals(listOf(BackingInstrument.KICK, BackingInstrument.GUITAR, null), loop.instruments)
        assertTrue(loop.accompaniment.tracks[1].hits.isNotEmpty())
        assertEquals(2, loop.tabTrack)
    }

    @Test
    fun `a tab whose style line names none plays no band under it`() = runTest {
        val loop = loopOf("{x_campfire_style: Band}\n" + STYLE + AMAZING_GRACE.replace("Picking pattern}\n", "Picking pattern}\n{x_campfire_style: none}\n"))
        assertEquals(0, loop.styleAt(0)?.trackCount ?: 0)
        assertTrue(loop.tabHits().isNotEmpty())
    }

    @Test
    fun `a tab with a style and no chord names plays its drums alone`() = runTest {
        val text = "{time: 3/4}\n" + STYLE + "{start_of_tab}\n{x_campfire_style: Band}\n$SIX_EIGHTHS\n{end_of_tab}"
        val loop = loopOf(text)
        assertEquals(listOf(BackingInstrument.KICK, BackingInstrument.GUITAR, null), loop.instruments)
        assertTrue(loop.accompaniment.tracks[0].hits.isNotEmpty())
        assertTrue(loop.accompaniment.tracks[1].hits.isEmpty())
        assertEquals(6, loop.tabHits().size)
    }

    @Test
    fun `a style under a tab swings its off-beat moments and none leaves them straight`() = runTest {
        val swung = STYLE.replace("label=\"Band\"", "label=\"Band\" swing=\"1\"")
        val withStyle = loopOf(swung + styled(AMAZING_GRACE))
        assertStartAt(listOf(0, 320, 480, 800, 960, 1_280), withStyle.tabHits().take(6))
        assertStartAt(listOf(0, 240, 480, 720, 960, 1_200), loopOf(swung + (AMAZING_GRACE)).tabHits().take(6))
    }

    @Test
    fun `the Tabs row of the mixer sets the tab’s track alone`() = runTest {
        val loop = loopOf(STYLE + styled(AMAZING_GRACE))
        val mixer = BackingMixer(channels = mapOf("tab" to BackingChannel(volume = 0.5f), "drums" to BackingChannel(volume = 0.3f)))
        assertEquals(listOf(0.3f, 0.8f, 0.5f), loop.mixedBy(mixer).tracks.map { it.level })
        assertEquals("tab", BackingMixKind.TAB.id)
    }

    @Test
    fun `a tab looped alone is heard at the Tabs row’s volume with that row switched off`() = runTest {
        val loop = loopOf(STYLE + styled(AMAZING_GRACE), onlyTab = 0)
        val tabTrack = assertNotNull(loop.tabTrack)
        val mixer = BackingMixer(channels = mapOf("tab" to BackingChannel(volume = 0.5f, isMuted = true)))
        assertEquals(0.5f, loop.mixedBy(mixer).tracks[tabTrack].level)
        assertEquals(0f, loopOf(STYLE + styled(AMAZING_GRACE)).let { song -> song.mixedBy(mixer).tracks[assertNotNull(song.tabTrack)].level })
    }

    @Test
    fun `an unreadable bar sounds nothing and keeps its length and its chords`() = runTest {
        // A tab with no bar that sounds takes no time in the song, so one bar of four even notes follows the riff.
        val even = "\n  G\n" + (listOf("e|-0-0-0-0-|") + listOf("B", "G", "D", "A", "E").map { "$it|---------|" }).joinToString("\n") + "\n{end_of_tab}"
        val loop = loopOf(LONG_ROAD_NORTH_INTRO.replace("\n{end_of_tab}", "\n$even"))
        assertEquals(5, loop.accompaniment.bars)
        assertEquals(4, loop.tabHits().size)
        assertTrue(loop.tabHits().all { it.tick >= 4 * 1_920 })
        assertNull(backingLoopOf(BackingSource(text = LONG_ROAD_NORTH_INTRO, tabs = player(listOf("guitar"))), emptyMap(), referencePitch = 440))
    }

    @Test
    fun `a tab alone loops its own bars whether or not the song plays it`() = runTest {
        val text = "{start_of_grid}\n| C . . . |\n{end_of_grid}\n\n" + leftOut(AMAZING_GRACE)
        val loop = loopOf(text, onlyTab = 0)
        assertEquals(loop.accompaniment, loopOf(text.replace("{x_campfire_tab: play=\"false\"}\n", ""), onlyTab = 0).accompaniment)
        assertEquals(6, loop.accompaniment.bars)
        assertEquals(listOf(BackingLoopSpan(environment = 0, firstBar = 0, bars = 6, styleIndex = 0, isTab = true)), loop.spans)
        assertNull(backingLoopOf(BackingSource(text = text, onlyTab = 0), emptyMap(), referencePitch = 440))
    }

    @Test
    fun `a tab the file leaves out is not heard in the song`() = runTest {
        val loop = loopOf("{start_of_grid}\n| C . . . |\n{end_of_grid}\n\n" + leftOut(AMAZING_GRACE))
        assertNull(loop.tabTrack)
        assertEquals(1, loop.accompaniment.bars)
    }

    @Test
    fun `the same input gives the same hits`() = runTest {
        assertEquals(loopOf((AMAZING_GRACE)).accompaniment, loopOf((AMAZING_GRACE)).accompaniment)
    }

    @Test
    fun `the page names a tab’s bars apart from a grid’s of the same number`() {
        val text = "{start_of_grid}\n| C . . . |\n{end_of_grid}\n\n" + (AMAZING_GRACE)
        val heard = songBackingPlaysOf(ChordProParser.parse(text), text, player(listOf("guitar")))!!.heard
        assertEquals(listOf(false to 0) + List(6) { true to it }, heard.map { it.isTab to it.index })
        assertEquals(listOf(0), heard.filter { it.isGridAtPlace }.map { it.environment })
    }

    @Test
    fun `a verse sung over a riff plays the riff’s notes under it twice and lights each chord as it is sung`() = runTest {
        // Left out of the song's order, the riff is heard only under the verse.
        val song = leftOut(RIFF_SONG)
        val loop = loopOf(song)
        assertEquals(4, loop.accompaniment.bars)
        val roots = loop.tabHits().groupBy { it.tick / 1_920 }.mapValues { (_, hits) -> hits.map { it.hit.notes.single() }.toSet() }
        assertEquals(mapOf(0 to setOf(40), 1 to setOf(45), 2 to setOf(40), 3 to setOf(45)), roots)
        val plays = songBackingPlaysOf(ChordProParser.parse(song), song, player(listOf("guitar")))!!
        assertEquals(List(4) { true to 0 }, plays.heard.map { it.isTab to it.sung })
        assertEquals(listOf(0, 1, 2, 3), plays.heard.map { plays.sungLines.heardAt(it, 0.5)?.chord })
    }

    @Test
    fun `a tab looping alone lights none of the words a section sung after its place opens with`() {
        val text = RIFF_SONG.replace("[E5]Down the road", "Oh, [E5]down the road")
        val grids = songGridBackingOf(ChordProParser.parse(text), text, builtIns = null, tabs = player(listOf("guitar")))!!
        val lastBar = grids.heardOfTab(0).last()
        assertEquals(0, grids.sungHeardAt(lastBar, fraction = 0.9, tabAlone = null)?.sung, "The lead-in is not heard over the tab’s end in the song.")
        assertNull(grids.sungHeardAt(lastBar, fraction = 0.9, tabAlone = 0))
    }

    @Test
    fun `a sung section played from its start plays first the riff written above its words`() {
        val riff = RIFF_SONG.substringBefore("\n\n")
        val text = "{start_of_grid: Intro}\n{x_campfire_hidden}\n| E5 . . . | A5 . . . |\n{end_of_grid}\n\n" +
            "{start_of_verse}\n{x_campfire_over: Intro}\n$riff\n[E5]Down the road [A5]I go\n{end_of_verse}"
        val grids = songGridBackingOf(ChordProParser.parse(text), text, builtIns = null, tabs = player(listOf("guitar")))!!
        assertEquals(listOf(true to null, true to null, false to 0, false to 0), grids.heard.map { it.isTab to it.sung })
        assertEquals(0, grids.firstBarOfSung(0))
    }

    @Test
    fun `House of the Rising Sun plays the reader’s picking pattern once alone - then the intro - then the verses`() = runTest {
        suspend fun spansOf(instrument: String) = loopOf(RISING_SUN, selectors = listOf(instrument)).spans.map { span ->
            listOf(if (span.isTab) "tab" else "grid", span.environment, span.sung, span.firstBar, span.bars)
        }
        val expected = { tab: Int -> listOf(listOf("tab", tab, null, 0, 2), listOf("grid", 0, null, 2, 2), listOf("grid", 1, 0, 4, 2), listOf("grid", 1, 1, 6, 2)) }
        assertEquals(expected(0), spansOf("guitar"))
        assertEquals(expected(1), spansOf("ukulele"))
        // Every tab of the song is written for some other instrument, so a keyboard is shown none and hears none.
        assertEquals(listOf(listOf("grid", 0, null, 0, 2), listOf("grid", 1, 0, 2, 2), listOf("grid", 1, 1, 4, 2)), spansOf("keyboard"))
        val loop = loopOf(RISING_SUN)
        assertEquals(8, loop.accompaniment.bars)
        assertEquals(0, loop.styleAt(0)?.trackCount ?: 0, "The picking pattern names none, so no band plays under it.")
        assertTrue(loop.styleAt(2)!!.trackCount > 0)
    }

    @Test
    fun `House of the Rising Sun’s backing is whole for each reader - its hidden grids and the other instruments’ tabs asking for nothing`() {
        fun isWhole(text: String, instrument: String) = songBackingPlaysOf(ChordProParser.parse(text), text, player(listOf(instrument)))?.isWhole
        assertEquals(true, isWhole(RISING_SUN, "guitar"))
        assertEquals(true, isWhole(RISING_SUN, "ukulele"))
        assertEquals(true, isWhole(RISING_SUN, "keyboard"))
        val spoken = RISING_SUN + "\n\n{start_of_bridge}\nSpoken words\n{end_of_bridge}\n"
        assertEquals(false, isWhole(spoken, "guitar"))
    }

    @Test
    fun `a riff inside an intro of a song with no grid plays at its place - its last bar silent`() = runTest {
        val song = ChordProParser.parse(NESTED_RIFF)
        val plays = songBackingPlaysOf(song, NESTED_RIFF, player(listOf("guitar")))!!
        assertEquals(List(9) { true to 0 }, plays.heard.map { it.isTab to it.environment })
        val tab = plays.tabs.single()
        assertEquals(listOf(true, true, true, true, true, true, true, true, false), tab.bars.map { it.isReadable })
        val loop = loopOf(NESTED_RIFF)
        assertEquals(9, loop.accompaniment.bars)
        assertTrue(loop.tabHits().none { it.tick >= 8 * 1_920 })
    }

    @Test
    fun `a song whose only tab is left out still has a backing - its chip looping the tab alone`() {
        val text = leftOut(NESTED_RIFF)
        val plays = songBackingPlaysOf(ChordProParser.parse(text), text, player(listOf("guitar")))!!
        assertTrue(plays.heard.isEmpty())
        val grids = songGridBackingOf(plays, builtIns = null)
        assertTrue(grids.styleOfTab(0) != null)
        assertEquals(9, grids.heardOfTab(0).size)
        assertNull(songBackingPlaysOf(ChordProParser.parse(text), text, tabs = null))
    }

    private fun tabOf(text: String) = ChordProTabPlayback.tabsOf(ChordProParser.parse(text), player(listOf("guitar"))).single()

    /** [tab] left out of the song's order. */
    private fun leftOut(tab: String) = tab.replace(Regex("(\\{start_of_tab[^}]*\\}\n)"), "$1{x_campfire_tab: play=\"false\"}\n")

    /** [tab] playing the style Band under it. */
    private fun styled(tab: String) = tab.replace(Regex("(\\{start_of_tab[^}]*\\}\n)"), "$1{x_campfire_style: Band}\n")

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

        /**
         * The shape of a House of the Rising Sun as a player writes it: its picking pattern for the guitar and the ukulele,
         * naming none for its style, before an intro holding a grid, then two verses sung over a hidden grid, in the song's style.
         */
        val RISING_SUN = """
            {time: 6/8}
            {x_campfire_style: Ballad}
            {x_campfire_start_of_style: label="Ballad" time="6/8"}
            {x_campfire_track: kick: x . . . . .}
            {x_campfire_end_of_style}

            {start_of_tab-guitar: Picking pattern}
            {x_campfire_style: none}
              Am            C
            e|-------------|-------------|
            B|-------1-----|-------1-----|
            G|-----2---2---|-----0---0---|
            D|---2-------2-|---2-------2-|
            A|-0-----------|-3-----------|
            E|-------------|-------------|
            {end_of_tab}

            {start_of_tab-ukulele: Picking pattern}
            {x_campfire_style: none}
              Am            C
            A|-------0-----|-------3-----|
            E|-----0---0---|-----0---0---|
            C|---0-------0-|-0-----------|
            G|-2-----------|---0-------0-|
            {end_of_tab}

            {start_of_intro: Intro}
            {start_of_grid}
            | Am . . . . . | C . . . . . |
            {end_of_grid}
            {end_of_intro}

            {start_of_grid: Verse}
            {x_campfire_hidden}
            | Am . . . . . | C . . . . . |
            {end_of_grid}

            {start_of_verse}
            {x_campfire_over: Verse}
            There [Am]is a house in [C]New Orleans
            {end_of_verse}

            {start_of_verse}
            {x_campfire_over: Verse}
            They [Am]call the Rising [C]Sun
            {end_of_verse}
        """.trimIndent()

        /**
         * A riff of the shape a rock song's intro is written in: an unlabelled guitar tab inside an intro, three systems
         * with chords over the staff and hammer-ons, its last bar a chord too short for its columns to say when, and verses
         * with chords over their words but no grid.
         */
        val NESTED_RIFF = """
            {start_of_intro}
            {start_of_tab-guitar}
              E5 E5                               E5 E5
            e|-----------------|-----------------|-----------------|-----------------|
            B|-----------------|-----------------|-----------------|-----------------|
            G|-----------------|---------4---2---|-----------------|---------4---2---|
            D|---------2---2---|-2h4-----------0-|---------2---2---|-2h4-----------0-|
            A|-2-2-5-2---------|-----------------|-2-2-5-2---------|-----------------|
            E|-0---------------|-----------------|-0---------------|-----------------|

              C5                G5
            e|-----------------|-----------------|
            B|-----------------|-----------------|
            G|-----------------|-----------------|
            D|---------5---3---|-----------------|
            A|-3-3-5-3---------|---------5---3---|
            E|-----------------|-3-3-5-3---------|

              C5                A5
            e|-----------------|-----------------|-----|
            B|-----------------|-----------------|-----|
            G|-----------------|-----------------|--2--|
            D|---------5---3---|-----------------|--2--|
            A|-3-3-5-3---------|-2-2-4-2---------|--0--|
            E|-----------------|-----------------|-----|
            {end_of_tab}
            {end_of_intro}

            {start_of_verse}
            [E5]Down the [C5]road I [G5]go
            {end_of_verse}
        """.trimIndent()

        /** At 120 a minute, the 10 ms a hit is moved later at most, in ticks. */
        const val HUMANIZED_TICKS = 10

        val TUNINGS = listOf(
            TabTuning("guitar", listOf(40, 45, 50, 55, 59, 64)),
            TabTuning("mandolin", listOf(55, 62, 69, 76)),
            TabTuning("ukulele", listOf(67, 60, 64, 69)),
        )

        /** A style of a kick on every beat and a guitar strumming, in 3/4 and 6/8 both being six eighths. */
        val STYLE = "{x_campfire_start_of_style: label=\"Band\" time=\"3/4\"}\n{x_campfire_track: kick: x . x . x .}\n" +
            "{x_campfire_track: guitar: x . x . x .}\n{x_campfire_end_of_style}\n\n"

        /** A bar of six even notes on the open top string of a six-string staff, which says the guitar. */
        val SIX_EIGHTHS = (listOf("e|-0-0-0-0-0-0-|") + listOf("B", "G", "D", "A", "E").map { "$it|-------------|" }).joinToString("\n")

        const val GRID = "{start_of_grid: Verse}\n| C . . . | G . . . |\n{end_of_grid}\n"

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
