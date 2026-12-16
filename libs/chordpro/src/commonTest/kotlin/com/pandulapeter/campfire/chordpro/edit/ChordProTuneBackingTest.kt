/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.chordpro.edit.ChordProHighlighter.TokenType
import com.pandulapeter.campfire.chordpro.grid.ChordProTunes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChordProTuneBackingTest {

    private val text = "{title: Tunes}\r\n{start_of_abc: Jig}\r\n{x_campfire_style: Folk}\r\nX:1\r\nK:G\r\nG4|\r\n{end_of_abc}\r\n" +
        "{start_of_abc}\r\nX:1\r\nK:D\r\nD4|\r\n{end_of_abc}\r\n"

    private fun tune(line: String) = "{start_of_abc}\n$line\nX:1\nK:C\nC|\n{end_of_abc}"

    private fun instrumentOn(line: String) = ChordProTunes.instrumentsOf(tune(line)).single()

    @Test
    fun `a tune naming no instrument or one that plays no melody is heard on the vibraphone`() {
        assertEquals(List(2) { BackingInstrument.VIBRAPHONE }, ChordProTunes.instrumentsOf(text))
        listOf("{x_campfire_tune: instrument=\"theremin\"}", "{x_campfire_tune: instrument=\"kick\"}", "{x_campfire_tune: instrument=\"\"}", "{x_campfire_tune: voice=\"2\"}")
            .forEach { assertEquals(BackingInstrument.VIBRAPHONE, instrumentOn(it), it) }
    }

    @Test
    fun `a tune’s instrument is read in any case and as the whole value`() {
        listOf("{x_campfire_tune: instrument=\"organ\"}", "{X_Campfire_Tune: Instrument=\"Organ\"}", "{x_campfire_tune: instrument=organ}", "{x_campfire_tune: organ}", "{x_campfire_tune: voice=\"2\" instrument=\"organ\"}")
            .forEach { assertEquals(BackingInstrument.ORGAN, instrumentOn(it), it) }
    }

    @Test
    fun `an instrument line outside a tune says nothing`() {
        assertEquals(BackingInstrument.VIBRAPHONE, ChordProTunes.instrumentsOf("{x_campfire_tune: instrument=\"organ\"}\n" + tune("%")).single())
    }

    @Test
    fun `a tune’s instrument is written after its style line or first in its block`() {
        val written = ChordProTuneBacking.withTuneInstrument(ChordProTuneBacking.withTuneInstrument(text, 0, BackingInstrument.MANDOLIN), 1, BackingInstrument.ORGAN)
        assertEquals(
            text.replace("{x_campfire_style: Folk}\r\n", "{x_campfire_style: Folk}\r\n{x_campfire_tune: instrument=\"mandolin\"}\r\n")
                .replace("{start_of_abc}\r\n", "{start_of_abc}\r\n{x_campfire_tune: instrument=\"organ\"}\r\n"),
            written,
        )
        assertEquals(listOf(BackingInstrument.MANDOLIN, BackingInstrument.ORGAN), ChordProTunes.instrumentsOf(written))
        assertEquals(written, ChordProTuneBacking.withTuneInstrument(written, 1, BackingInstrument.ORGAN))
        assertEquals(text, ChordProTuneBacking.withTuneInstrument(ChordProTuneBacking.withTuneInstrument(written, 0, BackingInstrument.VIBRAPHONE), 1, BackingInstrument.VIBRAPHONE))
        assertEquals(text, ChordProTuneBacking.withTuneInstrument(text, 2, BackingInstrument.ORGAN))
    }

    @Test
    fun `a later version’s attributes are kept by an edit`() {
        val later = tune("  {x_campfire_tune: instrument=\"theremin\" voice=\"2\"}")
        assertEquals(tune("  {x_campfire_tune: instrument=\"banjo\" voice=\"2\"}"), ChordProTuneBacking.withTuneInstrument(later, 0, BackingInstrument.BANJO))
        assertEquals(tune("  {x_campfire_tune: voice=\"2\"}"), ChordProTuneBacking.withTuneInstrument(later, 0, BackingInstrument.VIBRAPHONE))
    }

    @Test
    fun `a tune’s instrument line is no line of the tune and no metadata of the song`() {
        val song = ChordProParser.parse(tune("{x_campfire_tune: instrument=\"organ\"}"))
        assertEquals("X:1\nK:C\nC|", ChordProTunes.tunesOf(song).single().text)
        assertTrue(song.metadata.custom.isEmpty())
    }

    @Test
    fun `an instrument that plays no melody is a problem at its name`() {
        fun problems(line: String) = tune(line).let { song -> ChordProProblems.of(song).map { it.kind to song.substring(it.range) } }
        assertEquals(listOf(ChordProProblem.Kind.UNKNOWN_TUNE_INSTRUMENT to "theremin"), problems("{x_campfire_tune: instrument=\"theremin\"}"))
        assertEquals(listOf(ChordProProblem.Kind.UNKNOWN_TUNE_INSTRUMENT to "snare"), problems("{x_campfire_tune: snare}"))
        assertEquals(emptyList(), problems("{x_campfire_tune: instrument=\"Marimba\"}"))
    }

    @Test
    fun `an instrument line is marked outside a tune alone`() {
        val line = "{x_campfire_tune: instrument=\"organ\"}"
        fun invalid(song: String) = ChordProHighlighter.tokenize(song).filter { it.type == TokenType.INVALID }.map { song.substring(it.start, it.end) }
        assertEquals(emptyList(), invalid(tune(line)))
        assertEquals(listOf(line), invalid(line))
        assertEquals(listOf(line), invalid("{start_of_tab}\n$line\ne|-0-|\n{end_of_tab}"))
    }
}
