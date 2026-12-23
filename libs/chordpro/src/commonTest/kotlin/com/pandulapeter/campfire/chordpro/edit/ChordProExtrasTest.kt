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
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ChordProExtrasTest {

    @Test
    fun `each extra is found and taken out on its own`() {
        assertEquals(ChordProExtra.entries.toSet(), ChordProExtras.extrasIn(SONG))
        EXTRA_LINES.forEach { (extra, lines) ->
            val without = ChordProExtras.without(SONG, setOf(extra))
            assertEquals(ChordProExtra.entries.toSet() - extra, ChordProExtras.extrasIn(without))
            assertEquals(SONG.lines() - lines.toSet(), without.lines())
        }
    }

    @Test
    fun `without all of them the song is what every ChordPro program reads`() {
        val without = ChordProExtras.without(SONG, ChordProExtra.entries.toSet())

        assertEquals(
            """
            {title: Song}
            {duration: 3:20}
            {tempo: 90}
            {meta: language en}
            {meta: link https://example.com/song}
            {start_of_verse}
            [Am]Words of it
            {end_of_verse}
            """.trimIndent(),
            without,
        )
        assertTrue(ChordProExtras.extrasIn(without).isEmpty())
    }

    @Test
    fun `a text holding none of what is left out is the text itself`() {
        val text = "\uFEFF{title: A}\r\n\r\n\r\n{meta: language en}\n{start_of_tab}\re|--1--|\r{end_of_tab}\n\n\n"

        assertSame(text, ChordProExtras.without(text, ChordProExtra.entries.toSet()))
        assertSame(SONG, ChordProExtras.without(SONG, emptySet()))
        val tagged = "{tag: a}\nWords"
        assertSame(tagged, ChordProExtras.without(tagged, ChordProExtra.entries.toSet() - ChordProExtra.TAGS))
    }

    @Test
    fun `every line break stays as written`() {
        assertEquals("{title: A}\r\nOne\nTwo\rThree", ChordProExtras.without("{title: A}\r\n{tag: a}\r\nOne\nTwo\r{image: x.png}\rThree", ALL))
        assertEquals("{title: A}\r\nOne", ChordProExtras.without("{title: A}\r\nOne\r\n{image: x.png}", ALL))
        assertEquals("{title: A}\r\nOne\r\n", ChordProExtras.without("{title: A}\r\nOne\r\n{image: x.png}\r\n", ALL))
        assertEquals("", ChordProExtras.without("{tag: a}", ALL))
    }

    @Test
    fun `blank lines around what is gone are not doubled and others stay`() {
        assertEquals("One\n\nTwo", ChordProExtras.without("One\n\n{image: x.png}\n\nTwo", ALL))
        assertEquals("One\n\nTwo", ChordProExtras.without("One\n\n{image: x.png}\n\n{image: y.png}\n\nTwo", ALL))
        assertEquals("One\n\n\nTwo\n\n\nThree", ChordProExtras.without("One\n\n\n{image: x.png}\nTwo\n\n\nThree", ALL))
        assertEquals("One\n\nTwo", ChordProExtras.without("{tag: a}\n\nOne\n\nTwo\n\n{image: x.png}", ALL))
        assertEquals("One\nTwo", ChordProExtras.without("One\n{image: x.png}\nTwo", ALL))
    }

    @Test
    fun `a line for the players of one instrument and one written over several lines go too`() {
        assertEquals("{title: A}\nWords", ChordProExtras.without("{title: A}\n{image-guitar: x.png}\n{tag-piano: a}\n{meta-guitar: cover https://a.b/c}\nWords", ALL))
        assertEquals("{title: A}\nWords", ChordProExtras.without("{title: A}\n{image: \\\n  src=x.png}\n{META: Tag a}\nWords", ALL))
    }

    @Test
    fun `a commented line goes only where it names a file`() {
        val text = "# {image: x.png}\n#{meta: attachment a.pdf Notes}\n# {tag: a}\n# A remark\nWords"

        assertEquals("# {tag: a}\n# A remark\nWords", ChordProExtras.without(text, ALL))
        assertTrue(libraryFilesNamedBy(ChordProExtras.without(text, ALL)).isEmpty())
    }

    @Test
    fun `what is no directive inside a tab or another program’s block stays`() {
        val text = "{start_of_abc}\nX:1\n{tag a}\n{image x.png}\nK:C\n{cd}e\n{end_of_abc}\n{start_of_tab}\ne|--{1}--|\n{end_of_tab}\n{start_of_textblock}\n# {tag: a}\n{end_of_textblock}"

        assertSame(text, ChordProExtras.without(text, ALL))
    }

    @Test
    fun `how a tab and a tune are played goes with the backing and their notes stay`() {
        val text = "{start_of_tab: Riff}\n{x_campfire_tab: play=\"false\"}\ne|--1--|\n{end_of_tab}\n{start_of_abc}\n{x_campfire_style: folk}\n{x_campfire_tune: organ}\nX:1\nK:C\nCDE\n{end_of_abc}"

        assertEquals(
            "{start_of_tab: Riff}\ne|--1--|\n{end_of_tab}\n{start_of_abc}\nX:1\nK:C\nCDE\n{end_of_abc}",
            ChordProExtras.without(text, setOf(ChordProExtra.BACKING)),
        )
    }

    @Test
    fun `a style goes whole and a later version’s lines with it`() {
        val text = "{title: A}\n{x_campfire_start_of_style: label=\"Mine\"}\n# A note on it\n{x_campfire_track: kick: x . x .}\n\n{x_campfire_future: 1}\n{x_campfire_end_of_style}\n\n# The song's\nWords"

        assertEquals("{title: A}\n\n# The song's\nWords", ChordProExtras.without(text, setOf(ChordProExtra.BACKING)))
    }

    @Test
    fun `a grid hidden from the page goes and one it shows stays`() {
        val shown = "{start_of_grid: Intro}\n| Am . . . |\n{end_of_grid}"
        val text = "{title: A}\n\n$NOTE_STROKE\n{start_of_grid: Verse}\n{x_campfire_hidden}\n# Bars\n| C . . . |\n\n| G . . . |\n{end_of_grid}\n\n{x_campfire_over: Verse}\n$shown\n\n[C]Words"

        val without = ChordProExtras.without(text, setOf(ChordProExtra.BACKING))

        assertEquals("{title: A}\n\n$shown\n\n[C]Words", without)
        assertEquals(ChordProParser.parse("{title: A}\n\n$shown\n\n[C]Words"), ChordProParser.parse(without))
    }

    @Test
    fun `a hidden grid left open or closed by another end takes nothing else with it`() {
        assertEquals("{comment: Slow}\n\n# Next\n{start_of_verse}\nWords\n{end_of_verse}", ChordProExtras.without("{sog}\n{x_campfire_hidden}\n{comment: Slow}\n| C . |\n\n# Next\n{start_of_verse}\nWords\n{end_of_verse}", ALL))
        assertEquals("{sov}\nWords\n{eov}\nMore", ChordProExtras.without("{sov}\nWords\n{sog}\n{x_campfire_hidden}\n| C . |\n{eov}\nMore", ALL))
    }

    @Test
    fun `only what is asked for is looked for`() {
        assertEquals(setOf(ChordProExtra.DRAWINGS), ChordProExtras.extrasIn(SONG, among = setOf(ChordProExtra.DRAWINGS)))
        assertTrue(ChordProExtras.extrasIn("{title: A}\n{meta: language en}\nWords").isEmpty())
    }

    @Test
    fun `what is left out does not change how the rest is edited`() {
        val without = ChordProExtras.without(SONG, ALL)

        assertEquals(ChordProTransposer.transposeText(without, 2), ChordProExtras.without(ChordProTransposer.transposeText(SONG, 2), ALL))
    }

    @Test
    fun `a long song takes time in proportion to its length`() = assertTakesTimeInProportion(
        wholeSize = 6_400,
        inputOf = { size ->
            (1..size).joinToString("\n") {
                "{tag: $it}\n\n$STROKE\n[Am]Words\n{image: $it.png}\n\n{sog: P$it}\n{x_campfire_hidden}\n| C . |\n{eog}\n{x_campfire_start_of_style: label=\"S$it\"}\n{x_campfire_track: kick: x .}\n{x_campfire_end_of_style}"
            }
        },
    ) { ChordProExtras.without(it, ALL) }

    private companion object {
        val ALL = ChordProExtra.entries.toSet()
        const val STROKE = "{x_campfire_mark: tool=\"pen\" color=\"red\" at=\"0\" path=\"0 -40 12 3\"}"
        const val NOTE_STROKE = "{x_campfire_mark: tool=\"pen\" color=\"red\" bar=\"0\" path=\"0 -40 12 3\"}"

        val EXTRA_LINES = mapOf(
            ChordProExtra.TAGS to listOf("{tag: Slow}", "{meta: tag Evening}"),
            ChordProExtra.IMAGES to listOf("{meta: cover https://example.com/cover.jpg}", "{image: src=chart.png}"),
            ChordProExtra.ATTACHMENTS to listOf("{meta: attachment 3fa9c2e81b7d4f06.pdf Notes}"),
            ChordProExtra.DRAWINGS to listOf(STROKE),
            ChordProExtra.BACKING to listOf("{x_campfire_style: folk}", "{x_campfire_over: Riff}"),
        )

        val SONG = """
            {title: Song}
            {tag: Slow}
            {meta: tag Evening}
            {duration: 3:20}
            {tempo: 90}
            {meta: language en}
            {meta: cover https://example.com/cover.jpg}
            {meta: link https://example.com/song}
            {meta: attachment 3fa9c2e81b7d4f06.pdf Notes}
            {x_campfire_style: folk}
            {start_of_verse}
            {x_campfire_over: Riff}
            $STROKE
            [Am]Words of it
            {end_of_verse}
            {image: src=chart.png}
        """.trimIndent()
    }
}
