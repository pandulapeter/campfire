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
import com.pandulapeter.campfire.chordpro.backing.BackingPattern
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.BackingTrack
import com.pandulapeter.campfire.chordpro.grid.ChordProBackingLength
import com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals
import com.pandulapeter.campfire.data.model.style.StyleOrigin
import com.pandulapeter.campfire.metronome.api.model.BeatLevel
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds

class SongGridBackingTest {

    private val folk = BackingStyle(
        name = "Folk",
        tracks = listOf(BackingTrack(name = null, instrument = "bass", pattern = BackingPattern.Steps(listOf(listOf(BackingStep.Hold))))),
    )
    private val builtIns = listOf("folk" to folk)

    private fun text(vararg lines: String) = lines.joinToString("\n", postfix = "\n")

    private fun backingOf(text: String, builtIns: List<Pair<String, BackingStyle>>? = this.builtIns) =
        songGridBackingOf(ChordProParser.parse(text), text, builtIns, tabs = null)

    @Test
    fun `a song whose grids sound no chord has no backing`() {
        assertNull(backingOf(text("{title: Song}", "", "[G]Words")))
        assertNull(backingOf(text("{title: Song}", "", "{start_of_grid}", "| . | . |", "{end_of_grid}")))
    }

    @Test
    fun `each grid plays its own style - else the song’s - else the automatic one`() {
        val song = text(
            "{title: Song}", "{x_campfire_style: folk}", "",
            "{start_of_grid: Verse}", "| G . . . |", "{end_of_grid}", "",
            "{start_of_grid: label=\"Chorus\"}", "{x_campfire_style: folk}", "| C . . . |", "{end_of_grid}",
        )
        val styles = backingOf(song)!!.styles
        assertEquals(SongGridStyle(name = "Folk", isOwn = false, style = folk.normalized(), origin = StyleOrigin.BuiltIn("folk")), styles[0])
        assertEquals(SongGridStyle(name = "Folk", isOwn = true, style = folk.normalized(), origin = StyleOrigin.BuiltIn("folk")), styles[1])
        val plain = backingOf(text("{title: Song}", "", "{start_of_grid}", "| G . . . |", "{end_of_grid}"))!!
        assertEquals(SongGridStyle(name = null, isOwn = false, style = null, origin = null), plain.styles[0])
    }

    @Test
    fun `a built in is named by its id until the built ins are read`() {
        val song = text("{title: Song}", "", "{start_of_grid}", "{x_campfire_style: folk}", "| G . . . |", "{end_of_grid}")
        assertEquals("folk", backingOf(song, builtIns = null)!!.styles[0]?.name)
    }

    @Test
    fun `what a song plays is built once and resolves its styles anew as the built ins are read`() {
        val text = text(
            "{title: Song}", "{x_campfire_style: folk}", "",
            "{x_campfire_start_of_style: label=\"Own\"}", "{x_campfire_track: kick: x}", "{x_campfire_end_of_style}", "",
            "{start_of_grid: Verse}", "| G . . . |", "{end_of_grid}", "",
            "{start_of_grid: label=\"Chorus\"}", "{x_campfire_style: Own}", "| C . . . |", "{end_of_grid}", "",
            "{start_of_verse}", "{x_campfire_over: Verse}", "[G]Words", "{end_of_verse}",
        )
        val plays = songBackingPlaysOf(ChordProParser.parse(text), text, tabs = null)!!
        listOf(null, emptyList(), builtIns).forEach { read ->
            val backing = songGridBackingOf(plays, read)
            assertEquals(backingOf(text, read)?.copy(sungLines = backing.sungLines), backing, read.toString())
        }
        assertEquals("Own", songGridBackingOf(plays, builtIns).styles[1]?.name)
        assertEquals("folk", songGridBackingOf(plays, builtIns = null).styles[0]?.name)
    }

    @Test
    fun `the loop’s bars are found among the drawn ones - round from the first`() {
        val song = text(
            "{title: Song}", "",
            "{start_of_grid}", "| G . . . | D . . . |", "| C . . . |", "{end_of_grid}", "",
            "{start_of_grid}", "| Em . . . |", "{end_of_grid}",
        )
        val backing = backingOf(song)!!
        assertEquals(SongHeardBar(environment = 0, line = 0, bar = 1, index = 1), backing.heardAt(1))
        assertEquals(SongHeardBar(environment = 0, line = 1, bar = 0, index = 2), backing.heardAt(2))
        assertEquals(SongHeardBar(environment = 1, line = 0, bar = 0), backing.heardAt(3))
        assertEquals(SongHeardBar(environment = 0, line = 0, bar = 0), backing.heardAt(4))
        assertEquals(0, backing.firstBarOf(listOf(0)))
        assertEquals(3, backing.firstBarOf(listOf(1)))
        assertEquals(3, backing.firstBarOf(listOf(2, 1)))
        assertEquals(null, backing.firstBarOf(listOf(5)))
    }

    @Test
    fun `the play button waits for the first beat - then counts in - then plays`() {
        fun beat(index: Int, bar: Int?) = MetronomeBeat(beatIndex = index, barIndex = 0, level = BeatLevel.NORMAL, isSubdivision = false, accompanimentBar = bar)
        assertEquals(BackingPlayState.Stopped, backingPlayStateOf(isPlaying = false, heardBeat = beat(0, 0)))
        assertEquals(BackingPlayState.Starting, backingPlayStateOf(isPlaying = true, heardBeat = null))
        assertEquals(BackingPlayState.CountIn(3), backingPlayStateOf(isPlaying = true, heardBeat = beat(2, null)))
        assertEquals(BackingPlayState.Playing, backingPlayStateOf(isPlaying = true, heardBeat = beat(0, 0)))
    }

    @Test
    fun `a sung section plays its grid at its place and lights only there`() {
        val song = text(
            "{title: Song}", "{x_campfire_style: folk}", "",
            "{start_of_grid: label=\"Intro\"}", "{x_campfire_hidden}", "| G . . . | D . . . |", "{end_of_grid}", "",
            "{start_of_grid: Outro}", "| C . . . |", "{end_of_grid}", "",
            "{x_campfire_over: Intro}", "[G]One", "",
            "{x_campfire_over: label=\"Intro\"}", "{x_campfire_style: folk}", "[G]Two",
        )
        val backing = backingOf(song)!!
        assertEquals(SongHeardBar(environment = 1, line = 0, bar = 0), backing.heardAt(0))
        assertEquals(SongHeardBar(environment = 0, line = 0, bar = 1, sung = 0, index = 1), backing.heardAt(2))
        assertEquals(SongHeardBar(environment = 0, line = 0, bar = 0, sung = 1), backing.heardAt(3))
        assertEquals(null, backing.firstBarOf(listOf(0)))
        assertEquals(0, backing.firstBarOf(listOf(1)))
        assertEquals(1, backing.firstBarOfSung(0))
        assertEquals(3, backing.firstBarOfSung(1))
        assertEquals(null, backing.firstBarOfSung(2))
        assertEquals(SongGridStyle(name = "Folk", isOwn = false, style = folk.normalized(), origin = StyleOrigin.BuiltIn("folk")), backing.styleOfSung(0))
        assertEquals(SongGridStyle(name = "Folk", isOwn = true, style = folk.normalized(), origin = StyleOrigin.BuiltIn("folk")), backing.styleOfSung(1))
    }

    @Test
    fun `a backing is whole only where it plays every section of the song`() {
        val whole = text(
            "{title: Song}", "",
            "{start_of_grid: Verse}", "| G . . . |", "{end_of_grid}", "",
            "{start_of_verse}", "{x_campfire_over: Verse}", "[G]Words", "{end_of_verse}",
        )
        assertEquals(true, songBackingPlaysOf(ChordProParser.parse(whole), whole, tabs = null)?.isWhole)
        val spoken = whole + "\n\n{start_of_bridge}\nSpoken words\n{end_of_bridge}\n"
        assertEquals(false, songBackingPlaysOf(ChordProParser.parse(spoken), spoken, tabs = null)?.isWhole)
    }

    @Test
    fun `a lyric section written for another instrument neither keeps a backing from being whole nor a song from having a length`() {
        val written = text(
            "{title: Song}", "",
            "{start_of_grid: Verse}", "| G . . . | D . . . |", "{end_of_grid}", "",
            "{start_of_verse}", "{x_campfire_over: Verse}", "[G]Words", "{end_of_verse}", "",
            "{start_of_bridge-ukulele}", "Words for the ukulele", "{end_of_bridge}",
        )
        fun isWholeFor(vararg selectors: String): Boolean? {
            val read = ChordProConditionals.resolved(written, selectors.toList())
            return songBackingPlaysOf(ChordProParser.parse(read), read, tabs = null)?.isWhole
        }
        fun lengthFor(vararg selectors: String) =
            ChordProBackingLength.of(ChordProParser.parse(ChordProConditionals.resolved(written, selectors.toList())), selectors.toList())
        assertEquals(true, isWholeFor("guitar"))
        assertEquals(8.seconds, lengthFor("guitar"))
        assertEquals(false, isWholeFor("ukulele"))
        assertNull(lengthFor("ukulele"))
    }

    @Test
    fun `a section sung over a grid four times counts its bars across the passes and follows a line a pass`() {
        val backing = backingOf(text(*BadMoonSong.lines))!!
        fun heardAt(loopBar: Int) = backing.sungLines.heardAt(backing.heardAt(loopBar)!!, fraction = 0.5)
        assertEquals(4, backing.firstBarOfSung(0))
        assertEquals(20, backing.firstBarOfSung(1))
        assertEquals(SongHeardBar(environment = 0, line = 1, bar = 0, sung = 0, index = 14), backing.heardAt(18))
        assertEquals((0 until 16).map { it / 4 }, (4 until 20).map { heardAt(it)?.line })
        assertEquals(
            listOf(0 to 0, 0 to 0, 1 to 0, 1 to 0, 2 to 0, 2 to 1, 2 to 2, 2 to 2),
            (20 until 28).map { heardAt(it)?.let { heard -> heard.line to heard.chord } },
        )
    }
}
