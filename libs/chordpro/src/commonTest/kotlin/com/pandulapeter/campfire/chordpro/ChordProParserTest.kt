/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro

import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.edit.ChordProPrettifier
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.chordpro.model.CommentPlacement
import com.pandulapeter.campfire.chordpro.model.CommentStyle
import com.pandulapeter.campfire.chordpro.model.GridToken
import com.pandulapeter.campfire.chordpro.model.SectionType
import com.pandulapeter.campfire.chordpro.model.SungOver
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProTokens
import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChordProParserTest {

    @Test
    fun `the accidental signs of a file are read into the ones the app writes`() {
        val song = ChordProParser.parse("{key: F♯m}\n[B♭]a [F♯m7♭5/C♯]b [*B♭ only]c ♭\n{sog}\n| E♭ . |\n{eog}")

        assertEquals("F#m", song.metadata.key)
        val lines = song.blocks.filterIsInstance<ChordProBlock.Section>().flatMap { it.lines }
        assertEquals(listOf("Bb", "F#m7b5/C#", "B♭ only"), (lines[0] as ChordProLine.Lyrics).chords.map { it.name })
        assertEquals(listOf("Eb"), (lines[1] as ChordProLine.Grid).tokens.filterIsInstance<GridToken.Chord>().map { it.name })
    }

    @Test
    fun `a song written in German notation is parsed into the app’s own`() {
        val song = ChordProParser.parse("{key: H}\n[H7]a [B]b [F/B]c\n{sog}\n| H . | B . |\n{eog}")

        assertEquals("B", song.metadata.key)
        val lines = (song.blocks.filterIsInstance<ChordProBlock.Section>().flatMap { it.lines })
        assertEquals(listOf("B7", "Bb", "F/Bb"), (lines[0] as ChordProLine.Lyrics).chords.map { it.name })
        assertEquals(listOf("B", "Bb"), (lines[1] as ChordProLine.Grid).tokens.filterIsInstance<GridToken.Chord>().map { it.name })
    }

    @Test
    fun `long metadata directive names are parsed`() {
        val metadata = ChordProParser.parse(
            """
            {title: The Title}
            {subtitle: The Subtitle}
            {artist: The Artist}
            {composer: The Composer}
            {lyricist: The Lyricist}
            {album: The Album}
            {year: 2026}
            {key: Am}
            {tempo: 96}
            {time: 3/4}
            {duration: 2:30}
            {transpose: +2}
            """.trimIndent()
        ).metadata

        assertEquals("The Title", metadata.title)
        assertEquals("The Subtitle", metadata.subtitle)
        assertEquals("The Artist", metadata.artist)
        assertEquals("The Composer", metadata.composer)
        assertEquals("The Lyricist", metadata.lyricist)
        assertEquals("The Album", metadata.album)
        assertEquals("2026", metadata.year)
        assertEquals("Am", metadata.key)
        assertEquals("96", metadata.tempo)
        assertEquals("3/4", metadata.time)
        assertEquals("2:30", metadata.duration)
        assertEquals(2, metadata.transpose)
    }

    @Test
    fun `only a transpose before the first line transposes the whole song`() {
        val song = ChordProParser.parse(KEY_CHANGE)

        assertEquals(0, song.metadata.transpose)
        assertEquals(ChordProBlock.Transpose(2), song.blocks[1])
        assertEquals(SectionType.Chorus, (song.blocks[2] as ChordProBlock.Section).type)
        assertEquals(0, ChordProParser.summarize(KEY_CHANGE).metadata.transpose)
    }

    @Test
    fun `a modulation carries the key the song declares - wherever the file names it`() {
        listOf(
            "{key: G}\n[G]a\n{transpose: 2}\n[G]b" to "G",
            "[G]a\n{transpose: 2}\n[G]b\n{key: G}" to "G",
            "{key: H-moll}\n[Hm]a\n{transpose: 2}\n[Hm]b" to "B-moll",
            "{key}\n[G]a\n{transpose: 2}\n[G]b" to null,
            "[G]a\n{transpose: 2}\n[G]b" to null,
        ).forEach { (text, expected) ->
            assertEquals(expected, ChordProParser.parse(text).blocks.filterIsInstance<ChordProBlock.Transpose>().single().key, text)
        }
    }

    @Test
    fun `a transpose in the header is the whole song’s - the last one winning`() {
        listOf(
            "{transpose: 2}\n{transpose: 3}\n[C]a" to 3,
            "{transpose: 2}\n{transpose}\n[C]a" to 0,
            "{transpose: 2f}\n[C]a" to 2,
        ).forEach { (text, expected) ->
            val song = ChordProParser.parse(text)

            assertEquals(expected, song.metadata.transpose, text)
            assertTrue(song.blocks.none { it is ChordProBlock.Transpose }, text)
            assertEquals(expected, ChordProParser.summarize(text).metadata.transpose, text)
        }
    }

    @Test
    fun `a transpose with no value restores the one before it`() {
        val song = ChordProParser.parse("{transpose: 1}\n[C]a\n{transpose: 5}\n[C]b\n{transpose}\n[C]c")

        assertEquals(1, song.metadata.transpose)
        assertEquals(
            listOf(
                ChordProBlock.Section(SectionType.Paragraph, null, listOf(ChordProParser.parseLyrics("[C]a"))),
                ChordProBlock.Transpose(4),
                ChordProBlock.Section(SectionType.Paragraph, null, listOf(ChordProParser.parseLyrics("[C]b")), isContinuation = true),
                ChordProBlock.Transpose(0),
                ChordProBlock.Section(SectionType.Paragraph, null, listOf(ChordProParser.parseLyrics("[C]c")), isContinuation = true),
            ),
            song.blocks,
        )
    }

    @Test
    fun `a recalled chorus leaves the modulations inside it out`() {
        val blocks = ChordProParser.parse("{soc}\n[C]a\n{transpose: 2}\n[C]b\n{eoc}\n{chorus}").blocks

        val recall = blocks.last() as ChordProBlock.ChorusRecall
        assertEquals(2, recall.blocks.size)
        assertTrue(recall.blocks.none { it is ChordProBlock.Transpose })
    }

    @Test
    fun `a tempo or time in the body is a change from where it stands`() {
        val song = ChordProParser.parse("{tempo: 120}\n{start_of_verse}\n[C]a\n{end_of_verse}\n\n{tempo: 90}\n{start_of_chorus}\n[C]b\n{end_of_chorus}")

        assertEquals("120", song.metadata.tempo)
        assertEquals(ChordProBlock.Timing(tempo = "90", time = null), song.blocks[1])
        assertEquals(SectionType.Chorus, (song.blocks[2] as ChordProBlock.Section).type)
    }

    @Test
    fun `a timing change cuts the section it stands in`() {
        listOf(
            "{tempo: 120}\n{start_of_verse}\n[C]a\n{tempo: 90}\n[C]b\n{end_of_verse}" to SectionType.Verse,
            "{tempo: 120}\n[C]a\n{tempo: 90}\n[C]b" to SectionType.Paragraph,
        ).forEach { (text, type) ->
            assertEquals(
                listOf(
                    ChordProBlock.Section(type, null, listOf(ChordProParser.parseLyrics("[C]a"))),
                    ChordProBlock.Timing(tempo = "90", time = null),
                    ChordProBlock.Section(type, null, listOf(ChordProParser.parseLyrics("[C]b")), isContinuation = true),
                ),
                ChordProParser.parse(text).blocks,
                text,
            )
        }
    }

    @Test
    fun `a timing change inside a tab keeps the tab open`() {
        val blocks = ChordProParser.parse("{tempo: 120}\n{start_of_tab}\ne|--0--|\n{tempo: 90}\ne|--2--|\n{end_of_tab}").blocks

        assertEquals(ChordProBlock.Timing(tempo = "90", time = null), blocks[1])
        assertEquals(ChordProLine.Tab("e|--2--|", continuesEnvironment = true), (blocks[2] as ChordProBlock.Section).lines.single())
    }

    @Test
    fun `changes with no line between them are one`() {
        listOf(
            "{tempo: 120}\n{time: 4/4}\n[C]a\n{tempo: 90}\n{time: 3/4}\n[C]b",
            "{tempo: 120}\n{time: 4/4}\n[C]a\n\n{tempo: 90}\n\n{time: 3/4}\n[C]b",
            "{tempo: 120}\n{time: 4/4}\n{start_of_verse}\n[C]a\n{tempo: 90}\n\n{time: 3/4}\n[C]b\n{end_of_verse}",
        ).forEach { text ->
            assertEquals(listOf(ChordProBlock.Timing(tempo = "90", time = "3/4")), ChordProParser.parse(text).blocks.filterIsInstance<ChordProBlock.Timing>(), text)
        }
    }

    @Test
    fun `a group of changes that comes back to the values in force is no change`() {
        val header = "{tempo: 100}\n{time: 4/4}\n\n"
        listOf(
            "la\n{tempo: 120}\n{tempo: 100}\nlo" to "la\nlo",
            "{start_of_verse}\nla\n{tempo: 120}\n{tempo: 100}\nlo\n{end_of_verse}" to "{start_of_verse}\nla\nlo\n{end_of_verse}",
            "{start_of_verse}\nla\n\n{tempo: 120}\n{tempo: 100}\nlo\n{end_of_verse}" to "{start_of_verse}\nla\n\nlo\n{end_of_verse}",
            "{start_of_verse}\nla\n{tempo: 120}\n\n{tempo: 100}\nlo\n{end_of_verse}" to "{start_of_verse}\nla\n\nlo\n{end_of_verse}",
            "{start_of_tab}\ne|-0-|\n{tempo: 120}\n{tempo: 100}\ne|-2-|\n{end_of_tab}" to "{start_of_tab}\ne|-0-|\ne|-2-|\n{end_of_tab}",
            "{start_of_tab}\ne|-0-|\n\n{tempo: 120}\n{tempo: 100}\ne|-2-|\n{end_of_tab}" to "{start_of_tab}\ne|-0-|\n\ne|-2-|\n{end_of_tab}",
            "{start_of_tab}\ne|-0-|\n{tempo: 120}\n\n{tempo: 100}\ne|-2-|\n{end_of_tab}" to "{start_of_tab}\ne|-0-|\n\ne|-2-|\n{end_of_tab}",
        ).forEach { (text, withoutGroup) ->
            assertEquals(ChordProParser.parse(header + withoutGroup).blocks, ChordProParser.parse(header + text).blocks, text)
        }
        assertEquals(
            ChordProParser.parse("{tempo: 100}\n\nla\n\nlo").blocks,
            ChordProParser.parse("{tempo: 100}\n\nla\n\n{tempo: 120}\n{tempo: 100}\n\nlo").blocks,
        )
    }

    @Test
    fun `a group of changes is compared with what was in force before all of it`() {
        fun timings(text: String) = ChordProParser.parse(text).blocks.filterIsInstance<ChordProBlock.Timing>()

        assertEquals(
            listOf(ChordProBlock.Timing(tempo = "100", time = "3/4")),
            timings("{tempo: 100}\n{time: 4/4}\n\nla\n{tempo: 120}\n{time: 3/4}\n{tempo: 100}\nlo"),
        )
        assertEquals(emptyList(), timings("{time: 4/4}\n\nla\n{time: 3/4}\n{time: C}\nlo"))
        assertEquals(
            listOf(ChordProBlock.Timing(tempo = "90", time = null)),
            timings("{tempo: 100}\n\nla\n{tempo: 120}\n{tempo: 100}\nlo\n{tempo: 90}\nli"),
        )
    }

    @Test
    fun `a timing change takes the song’s own value named further down`() {
        val text = "{title: X}\n{time: 4/4}\n\nla\n{time: 3/4}\nlo\n{tempo: 90}\nli"

        assertEquals(listOf(ChordProBlock.Timing(tempo = "90", time = "3/4")), ChordProParser.parse(text).blocks.filterIsInstance<ChordProBlock.Timing>())
        assertEquals(ChordProParser.parse(text), ChordProParser.parse(ChordProPrettifier.prettify(text)))
        assertEquals(
            listOf(ChordProBlock.Timing(tempo = null, time = "3/4")),
            ChordProParser.parse("{title: X}\n{time: 4/4}\n\nla\n{time: 3/4}\nlo").blocks.filterIsInstance<ChordProBlock.Timing>(),
        )
    }

    @Test
    fun `a timing change carries the value that did not change`() {
        val timings = ChordProParser.parse("{tempo: 120}\n{time: 6/8}\n[C]a\n{tempo: 90}\n[C]b\n{time: 3/4}\n[C]c").blocks.filterIsInstance<ChordProBlock.Timing>()

        assertEquals(listOf(ChordProBlock.Timing("90", "6/8"), ChordProBlock.Timing("90", "3/4")), timings)
    }

    @Test
    fun `a tempo or time that changes nothing makes no block`() {
        listOf(
            "{time: 4/4}\n[C]a\n{time: C}\n[C]b",
            "{tempo: 120}\n[C]a\n{tempo: 120 bpm}\n[C]b",
            "{tempo: 120}\n[C]a\n{tempo: fast}\n[C]b",
            "{tempo: 120}\n[C]a\n{tempo}\n[C]b",
            "{time: 4/4}\n[C]a\n{time: 5/3}\n[C]b",
            "{tempo: 120}\n[C]a\n{tempo-guitar: 90}\n[C]b",
            "{tempo: 120}\n[C]a\n{tempo: 90}",
            "{tempo: 120}\n[C]a\n{tempo: 90}\n\n",
        ).forEach { text ->
            val blocks = ChordProParser.parse(text).blocks

            assertTrue(blocks.none { it is ChordProBlock.Timing } || blocks.last() is ChordProBlock.Timing, text)
        }
    }

    @Test
    fun `an empty header tempo opens at none and the body still changes it`() {
        val song = ChordProParser.parse("{tempo}\n[C]a\n{tempo: 90}\n[C]b")

        assertEquals("", song.metadata.tempo)
        assertEquals(listOf(ChordProBlock.Timing(tempo = "90", time = null)), song.blocks.filterIsInstance<ChordProBlock.Timing>())
    }

    @Test
    fun `the first readable tempo of a headerless song is its own and a second one is a change`() {
        val song = ChordProParser.parse("[C]a\n{tempo: fast}\n{tempo: 90}\n[C]b\n{meta: tempo 120}\n[C]c")

        assertEquals("90", song.metadata.tempo)
        assertEquals(listOf(ChordProBlock.Timing(tempo = "120", time = null)), song.blocks.filterIsInstance<ChordProBlock.Timing>())
    }

    @Test
    fun `a recalled chorus leaves the timing changes inside it out`() {
        val blocks = ChordProParser.parse("{tempo: 120}\n{soc}\n[C]a\n{tempo: 90}\n[C]b\n{eoc}\n{chorus}").blocks

        val recall = blocks.last() as ChordProBlock.ChorusRecall
        assertEquals(2, recall.blocks.size)
        assertTrue(recall.blocks.none { it is ChordProBlock.Timing })
    }

    @Test
    fun `short metadata directive names are parsed`() {
        val metadata = ChordProParser.parse("{t: Short Title}\n{st: Short Subtitle}").metadata

        assertEquals("Short Title", metadata.title)
        assertEquals("Short Subtitle", metadata.subtitle)
    }

    @Test
    fun `capo is parsed as a number and ignored when it is not one`() {
        assertEquals(2, ChordProParser.parse("{capo: 2}").metadata.capo)
        assertNull(ChordProParser.parse("{capo: high}").metadata.capo)
    }

    @Test
    fun `meta directives end up in custom`() {
        assertEquals(
            mapOf("tuning" to listOf("DADGAD")),
            ChordProParser.parse("{meta: tuning DADGAD}").metadata.custom,
        )
    }

    @Test
    fun `verse chorus and bridge environments are parsed with their labels`() {
        val blocks = ChordProParser.parse(
            """
            {start_of_verse: Verse 1}
            [Am]first
            {end_of_verse}

            {start_of_chorus: The Chorus}
            [C]second
            {end_of_chorus}

            {start_of_bridge}
            [F]third
            {end_of_bridge}
            """.trimIndent()
        ).blocks

        assertEquals(3, blocks.size)
        assertEquals(SectionType.Verse, (blocks[0] as ChordProBlock.Section).type)
        assertEquals("Verse 1", (blocks[0] as ChordProBlock.Section).label)
        assertEquals(SectionType.Chorus, (blocks[1] as ChordProBlock.Section).type)
        assertEquals("The Chorus", (blocks[1] as ChordProBlock.Section).label)
        assertEquals(SectionType.Bridge, (blocks[2] as ChordProBlock.Section).type)
        assertNull((blocks[2] as ChordProBlock.Section).label)
    }

    @Test
    fun `short environment names and label attributes are parsed`() {
        val plain = ChordProParser.parse("{sov: Verse 1}\n[Am]a\n{eov}").blocks.single() as ChordProBlock.Section
        val attribute = ChordProParser.parse("{sov: label=\"Verse 1\"}\n[Am]a\n{eov}").blocks.single() as ChordProBlock.Section

        assertEquals(SectionType.Verse, plain.type)
        assertEquals("Verse 1", plain.label)
        assertEquals(plain, attribute)
    }

    @Test
    fun `an unclosed environment at the end of the file is still a section`() {
        val section = ChordProParser.parse("{start_of_verse: Verse 1}\n[Am]a").blocks.single() as ChordProBlock.Section

        assertEquals(SectionType.Verse, section.type)
        assertEquals(1, section.lines.size)
    }

    @Test
    fun `an environment closes the previous one`() {
        val blocks = ChordProParser.parse("{start_of_verse}\n[Am]a\n{start_of_chorus}\n[C]b\n{end_of_chorus}").blocks

        assertEquals(2, blocks.size)
        assertEquals(SectionType.Verse, (blocks[0] as ChordProBlock.Section).type)
        assertEquals(SectionType.Chorus, (blocks[1] as ChordProBlock.Section).type)
    }

    @Test
    fun `an unreadable tempo or time signature does not hide a readable one`() {
        listOf(
            "{tempo: Moderato}\n{tempo: 96}\n\nLa" to "96",
            "{tempo: fast}\n\nLa" to "fast",
            "{tempo:}\n{tempo: 96}\n\nLa" to "96",
            "{tempo:}\n\nLa\n{tempo: 96}" to "",
        ).forEach { (text, tempo) ->
            assertEquals(tempo, ChordProParser.parse(text).metadata.tempo, text)
            assertEquals(tempo, ChordProParser.summarize(text).metadata.tempo, text)
        }
        val text = "{time: waltz}\n{time: 3/4}\n\nLa"
        assertEquals("3/4", ChordProParser.parse(text).metadata.time)
        assertEquals("3/4", ChordProParser.summarize(text).metadata.time)
    }

    @Test
    fun `a negative capo is ignored`() {
        assertEquals(2, ChordProParser.parse("{capo: 2}\n{capo: -1}").metadata.capo)
        assertEquals(2, ChordProParser.summarize("{capo: 2}\n{capo: -1}").metadata.capo)
        assertNull(ChordProParser.parse("{capo: -1}").metadata.capo)
        assertNull(ChordProParser.summarize("{capo: -1}").metadata.capo)
    }

    @Test
    fun `chorus recall is a block of its own`() {
        val blocks = ChordProParser.parse("{start_of_chorus}\n[C]a\n{end_of_chorus}\n\n{chorus}\n\n{chorus: Chorus 2}").blocks

        assertEquals(3, blocks.size)
        assertEquals(ChordProBlock.ChorusRecall(null, blocks = listOf(blocks[0])), blocks[1])
        assertEquals(ChordProBlock.ChorusRecall("Chorus 2", blocks = listOf(blocks[0])), blocks[2])
    }

    @Test
    fun `the half of a section after a comment is its continuation`() {
        listOf(
            "{soc}\n[C]one\n{comment: softly}\n[G]two\n{eoc}",
            "{soc}\n[C]one\n{colb}\n[G]two\n{eoc}",
            "{soc}\n[C]one\n{ci: x}\n[G]two\n{eoc}",
            "{c: Verse 1}\n[G]a\n{ci: x}\n[C]b",
        ).forEach { text ->
            val blocks = ChordProParser.parse(text).blocks

            assertEquals(3, blocks.size, text)
            val first = blocks[0] as ChordProBlock.Section
            val second = blocks[2] as ChordProBlock.Section
            assertFalse(first.isContinuation, text)
            assertTrue(second.isContinuation, text)
            assertEquals(first.type, second.type, text)
            assertEquals(first.label, second.label, text)
        }
    }

    @Test
    fun `a recall carries every piece of the last chorus`() {
        val blocks = ChordProParser.parse("{soc}\n[C]one\n{comment: softly}\n[G]two\n{eoc}\n\n{chorus}").blocks

        assertEquals(
            listOf(
                ChordProBlock.Section(SectionType.Chorus, null, listOf(ChordProParser.parseLyrics("[C]one"))),
                ChordProBlock.Comment("softly", CommentStyle.PLAIN, CommentPlacement.IN_SECTION),
                ChordProBlock.Section(SectionType.Chorus, null, listOf(ChordProParser.parseLyrics("[G]two")), isContinuation = true),
            ),
            (blocks.last() as ChordProBlock.ChorusRecall).blocks,
        )
    }

    @Test
    fun `recalls stop repeating once they would multiply the song`() {
        val text = "{soc}\n" + "[H]a\n".repeat(3_000) + "{eoc}\n" + "{chorus}\n".repeat(3_000)

        val song = ChordProParser.parse(text)

        val recalls = song.blocks.filterIsInstance<ChordProBlock.ChorusRecall>()
        assertEquals(3_000, recalls.size)
        assertEquals(listOf(song.blocks.first()), recalls.first().blocks)
        assertEquals(emptyList(), recalls.last().blocks)
        assertTrue(recalls.sumOf { recall -> recall.blocks.sumOf { (it as? ChordProBlock.Section)?.lines?.size ?: 0 } } <= 20_000)
        ChordProTransposer.transpose(song, 2)
    }

    @Test
    fun `one long chorus line recalled many times stops repeating too`() {
        val text = "{soc}\n" + "[H]a".repeat(5_000) + "\n{eoc}\n" + "{chorus}\n".repeat(1_000)

        val song = ChordProParser.parse(text)

        val recalls = song.blocks.filterIsInstance<ChordProBlock.ChorusRecall>()
        assertEquals(listOf(song.blocks.first()), recalls.first().blocks)
        assertEquals(emptyList(), recalls.last().blocks)
        ChordProTransposer.transpose(song, 2)
    }

    @Test
    fun `a long chorus recalled many times is repeated every time`() {
        val text = "{soc}\n" + "[G]Some words of a long chorus line that [C]go on and [D]on\n".repeat(40) + "{eoc}\n" + "{chorus}\n".repeat(20)

        val recalls = ChordProParser.parse(text).blocks.filterIsInstance<ChordProBlock.ChorusRecall>()

        assertEquals(20, recalls.size)
        recalls.forEach { recall -> assertEquals(40, recall.blocks.sumOf { (it as ChordProBlock.Section).lines.size }) }
    }

    @Test
    fun `hidden grids bound by label do not slow the parse down`() {
        fun text(size: Int) = (0 until size).joinToString("\n") { "{start_of_grid: G$it}\n{x_campfire_hidden}\n| G | C |\n{end_of_grid}\n\n{start_of_verse: V$it}\n[G]a [C]b\n{end_of_verse}\n" }
        assertTakesTimeInProportion(wholeSize = 4_096, inputOf = ::text) { ChordProParser.parse(it) }

        val bound = ChordProParser.parse(text(2).replace("start_of_verse: V", "start_of_verse: G")).blocks
            .filterIsInstance<ChordProBlock.Section>()
            .mapNotNull { it.sungOver }
        assertEquals((0..1).map { SungOver("G$it", styleName = null, ordinal = it, isImplicit = true) }, bound)
    }

    @Test
    fun `blank lines before a run of comments do not slow the parse down`() {
        fun text(lines: Int) = "{soc}\n" + "\n".repeat(lines) + "{c:x}\n".repeat(lines) + "{eoc}"
        // A comment that looks back over the blank lines before it reads them all again, the square of their number.
        assertTakesTimeInProportion(wholeSize = 150_000, inputOf = ::text) { ChordProParser.parse(it) }

        val blocks = ChordProParser.parse(text(150_000)).blocks

        assertEquals(150_000, blocks.count { it is ChordProBlock.Comment })
        assertTrue(blocks.none { it is ChordProBlock.Section })
    }

    @Test
    fun `a recall carries the comments the chorus opens and ends with`() {
        val blocks = ChordProParser.parse("{soc}\n{c: softly}\n[C]one\n{c: x2}\n{eoc}\n{c: then}\n\n{chorus}").blocks

        assertEquals(
            listOf("softly", "x2"),
            (blocks.last() as ChordProBlock.ChorusRecall).blocks.filterIsInstance<ChordProBlock.Comment>().map { it.text },
        )
    }

    @Test
    fun `a comment records which section it was written in`() {
        fun placements(text: String) = ChordProParser.parse(text).blocks.filterIsInstance<ChordProBlock.Comment>().map { it.text to it.placement }

        assertEquals(
            listOf(
                "before" to CommentPlacement.BETWEEN_SECTIONS,
                "opens" to CommentPlacement.START_OF_SECTION,
                "cuts" to CommentPlacement.IN_SECTION,
                "ends" to CommentPlacement.IN_SECTION,
                "after" to CommentPlacement.BETWEEN_SECTIONS,
            ),
            placements("{c: before}\n{sov}\n{c: opens}\nla\n{c: cuts}\nla\n{c: ends}\n{eov}\n{c: after}"),
        )
        // The lines of an implicit paragraph are in no section, and the tab environment around one was.
        assertEquals(
            listOf("lyrics" to CommentPlacement.BETWEEN_SECTIONS, "tab" to CommentPlacement.IN_SECTION, "after tab" to CommentPlacement.BETWEEN_SECTIONS),
            placements("la\n{c: lyrics}\nla\n\n{sot}\ne|-0-|\n{c: tab}\n{eot}\n{c: after tab}\nla"),
        )
        // Blank lines are not a part of the section yet, so the comment after them still opens it.
        val blankFirst = ChordProParser.parse("{sov}\n\n{c: opens}\nla\n{eov}").blocks
        assertEquals(CommentPlacement.START_OF_SECTION, (blankFirst[0] as ChordProBlock.Comment).placement)
        assertFalse((blankFirst[1] as ChordProBlock.Section).isContinuation)
    }

    @Test
    fun `a comment in a section with no line belongs to no section`() {
        assertEquals(
            ChordProBlock.Comment("instrumental", CommentStyle.PLAIN),
            ChordProParser.parse("{sov: Solo}\n{c: instrumental}\n{eov}\n\nla").blocks.first(),
        )
    }

    @Test
    fun `a comment records whether it was a note about a tab or a grid`() {
        fun comment(text: String) = ChordProParser.parse(text).blocks.filterIsInstance<ChordProBlock.Comment>().single()

        assertTrue(comment("{sov}\nla\n{sot}\n{c: x}\ne|-0-|\n{eot}\n{eov}").isInTabOrGrid)
        assertTrue(comment("{sov}\n{sog}\n| Am . |\n{c: x}\n{eog}\nla\n{eov}").isInTabOrGrid)
        assertFalse(comment("{sov}\n{sot}\ne|-0-|\n{eot}\n{c: x}\nla\n{eov}").isInTabOrGrid)
        // An environment with no line in it has nothing the comment would be hidden with.
        assertFalse(comment("{sov}\nla\n{sot}\n{c: x}\n{eot}\nla\n{eov}").isInTabOrGrid)
    }

    @Test
    fun `a recall with no chorus before it carries nothing`() {
        val blocks = ChordProParser.parse("{sov}\n[C]one\n{eov}\n{chorus}").blocks

        assertEquals(ChordProBlock.ChorusRecall(null), blocks.last())
    }

    @Test
    fun `a recall inside a chorus repeats the chorus before it`() {
        val blocks = ChordProParser.parse("{soc}\n[A]first\n{eoc}\n{soc}\n{sot}\ne|-0-|\n{chorus}\ne|-2-|\n{eot}\n{eoc}").blocks

        val recall = blocks.filterIsInstance<ChordProBlock.ChorusRecall>().single()
        assertEquals(listOf(blocks[0]), recall.blocks)
    }

    @Test
    fun `the three comment styles are recognised`() {
        val blocks = ChordProParser.parse("{comment: Plain}\n{ci: Italic}\n{comment_box: Boxed}").blocks

        assertEquals(ChordProBlock.Comment("Plain", CommentStyle.PLAIN), blocks[0])
        assertEquals(ChordProBlock.Comment("Italic", CommentStyle.ITALIC), blocks[1])
        assertEquals(ChordProBlock.Comment("Boxed", CommentStyle.BOX), blocks[2])
    }

    @Test
    fun `source comment lines are ignored`() {
        val blocks = ChordProParser.parse("# a note to self\n   # indented too\n[Am]a").blocks

        val section = blocks.single() as ChordProBlock.Section
        assertEquals(1, section.lines.size)
    }

    @Test
    fun `lines outside environments form paragraphs split by blank lines`() {
        val blocks = ChordProParser.parse("first\nsecond\n\nthird").blocks

        assertEquals(2, blocks.size)
        assertEquals(SectionType.Paragraph, (blocks[0] as ChordProBlock.Section).type)
        assertEquals(2, (blocks[0] as ChordProBlock.Section).lines.size)
        assertEquals(1, (blocks[1] as ChordProBlock.Section).lines.size)
    }

    @Test
    fun `pasted lyrics are cut into a paragraph per block - whatever spaces their blank lines hold`() {
        val blocks = ChordProParser.parse("one\r\ntwo\r\n \u00a0\t\r\nthree\r\nfour\r\n\r\n\r\nfive").blocks

        assertEquals(
            listOf(listOf("one", "two"), listOf("three", "four"), listOf("five")),
            blocks.map { block ->
                val section = block as ChordProBlock.Section
                assertEquals(SectionType.Paragraph, section.type)
                assertNull(section.label)
                section.lines.map { (it as ChordProLine.Lyrics).text }
            },
        )
    }

    @Test
    fun `legacy comment headings open implicit sections`() {
        val blocks = ChordProParser.parse(
            """
            {c: Verse 1}
            [G]a

            {c: Pre-Chorus}
            [C]b

            {c: Chorus}
            [D]c
            """.trimIndent()
        ).blocks

        assertEquals(3, blocks.size)
        assertEquals(SectionType.Verse, (blocks[0] as ChordProBlock.Section).type)
        assertEquals("Verse 1", (blocks[0] as ChordProBlock.Section).label)
        assertEquals(SectionType.Custom("pre-chorus"), (blocks[1] as ChordProBlock.Section).type)
        assertEquals("Pre-Chorus", (blocks[1] as ChordProBlock.Section).label)
        assertEquals(SectionType.Chorus, (blocks[2] as ChordProBlock.Section).type)
    }

    @Test
    fun `a legacy heading inside an explicit environment stays a comment`() {
        val blocks = ChordProParser.parse("{start_of_chorus}\n{c: Verse 1}\n[C]a\n{end_of_chorus}").blocks

        assertEquals(2, blocks.size)
        assertEquals(ChordProBlock.Comment("Verse 1", CommentStyle.PLAIN, CommentPlacement.START_OF_SECTION), blocks[0])
        assertEquals(SectionType.Chorus, (blocks[1] as ChordProBlock.Section).type)
    }

    @Test
    fun `a legacy heading with no lines under it is kept as the comment it was`() {
        val blocks = ChordProParser.parse("{sov}\n[Am]la\n{eov}\n{c: Chorus x2}\n{soc}\n[C]lo\n{eoc}").blocks

        assertEquals(3, blocks.size)
        assertEquals(SectionType.Verse, (blocks[0] as ChordProBlock.Section).type)
        assertEquals(ChordProBlock.Comment("Chorus x2", CommentStyle.PLAIN), blocks[1])
        assertEquals(SectionType.Chorus, (blocks[2] as ChordProBlock.Section).type)
    }

    @Test
    fun `a legacy heading followed by a blank line is kept as a comment`() {
        val blocks = ChordProParser.parse("{c: Chorus x2}\n\n[C]lo").blocks

        assertEquals(2, blocks.size)
        assertEquals(ChordProBlock.Comment("Chorus x2", CommentStyle.PLAIN), blocks[0])
        assertEquals(SectionType.Paragraph, (blocks[1] as ChordProBlock.Section).type)
    }

    @Test
    fun `a legacy heading at the end of the file is kept as a comment`() {
        val blocks = ChordProParser.parse("[C]la\n\n{c: Outro}").blocks

        assertEquals(ChordProBlock.Comment("Outro", CommentStyle.PLAIN), blocks.last())
    }

    @Test
    fun `a break right after a legacy heading keeps the heading`() {
        val blocks = ChordProParser.parse("{c: Chorus}\n{colb}\n[C]la").blocks

        assertEquals(2, blocks.size)
        assertEquals(ChordProBlock.Break, blocks[0])
        assertEquals("Chorus", (blocks[1] as ChordProBlock.Section).label)
    }

    @Test
    fun `a break at the end of a legacy heading section does not repeat the heading`() {
        val blocks = ChordProParser.parse("{c: Chorus}\n[C]la\n{colb}").blocks

        assertEquals(2, blocks.size)
        assertEquals("Chorus", (blocks[0] as ChordProBlock.Section).label)
        assertEquals(ChordProBlock.Break, blocks[1])
    }

    @Test
    fun `a delegate block keeps its braces and hash lines`() {
        val section = ChordProParser.parse("{start_of_ly}\n\\relative c' {\n{ c d e }\n#(set-global-staff-size 20)\n}\n{end_of_ly}").blocks.single() as ChordProBlock.Section

        assertEquals(
            listOf("\\relative c' {", "{ c d e }", "#(set-global-staff-size 20)", "}").map { ChordProLine.Verbatim(it, environment = "ly") },
            section.lines,
        )
    }

    @Test
    fun `an empty tab environment labels nothing`() {
        assertEquals(
            listOf(ChordProBlock.Section(SectionType.Paragraph, null, listOf(ChordProParser.parseLyrics("[C]la la")))),
            ChordProParser.parse("{start_of_tab: Riff}\n{end_of_tab}\n[C]la la").blocks,
        )
        assertEquals(emptyList(), ChordProParser.parse("{sot: Riff}\n\n{eot}").blocks)
    }

    @Test
    fun `tab lines keep their indentation`() {
        val section = ChordProParser.parse("{start_of_tab: Riff}\n  e|---0---|\n{end_of_tab}").blocks.single() as ChordProBlock.Section

        assertEquals(SectionType.Paragraph, section.type)
        assertEquals("Riff", section.label)
        assertEquals(ChordProLine.Tab("  e|---0---|", label = "Riff"), section.lines.single())
    }

    @Test
    fun `a tab environment inside a section is a run of lines rather than a section of its own`() {
        val blocks = ChordProParser.parse(
            """
            {start_of_verse: Solo}
            [Am]over the solo
            {start_of_tab}
            e|---0---|
            {end_of_tab}
            back to [C]lyrics
            {end_of_verse}
            """.trimIndent()
        ).blocks

        val section = blocks.single() as ChordProBlock.Section
        assertEquals(SectionType.Verse, section.type)
        assertEquals("Solo", section.label)
        assertEquals(3, section.lines.size)
        assertTrue(section.lines[0] is ChordProLine.Lyrics)
        assertEquals(ChordProLine.Tab("e|---0---|"), section.lines[1])
        assertTrue(section.lines[2] is ChordProLine.Lyrics)
    }

    @Test
    fun `a tab or grid environment inside a section keeps its own label on its lines`() {
        val section = ChordProParser.parse(
            """
            {start_of_verse: Intro}
            [Am] [C]
            {start_of_tab: Picking pattern}
            e|---0---|
            {end_of_tab}
            {start_of_grid: Changes}
            | Am . | C . |
            {end_of_grid}
            {start_of_tab}
            e|---3---|
            {end_of_tab}
            {end_of_verse}
            """.trimIndent()
        ).blocks.single() as ChordProBlock.Section

        assertEquals("Intro", section.label)
        assertEquals("Picking pattern", (section.lines[1] as ChordProLine.Tab).label)
        assertEquals("Changes", (section.lines[2] as ChordProLine.Grid).label)
        assertNull((section.lines[3] as ChordProLine.Tab).label)
    }

    @Test
    fun `a grid environment inside a section does not break it up either`() {
        val section = ChordProParser.parse(
            """
            {start_of_chorus}
            {start_of_grid}
            | Am | C |
            {end_of_grid}
            [G]and on
            {end_of_chorus}
            """.trimIndent()
        ).blocks.single() as ChordProBlock.Section

        assertEquals(SectionType.Chorus, section.type)
        assertEquals(2, section.lines.size)
        assertTrue(section.lines[0] is ChordProLine.Grid)
        assertTrue(section.lines[1] is ChordProLine.Lyrics)
    }

    @Test
    fun `a comment inside a tab environment does not end the tablature`() {
        val blocks = ChordProParser.parse("{start_of_tab: Riff}\ne|---0---2---|\n{comment: Repeat x2}\ne|---3---5---|\n{end_of_tab}\nla [C]la").blocks

        assertEquals(3, blocks.size)
        assertEquals(ChordProLine.Tab("e|---0---2---|", label = "Riff"), (blocks[0] as ChordProBlock.Section).lines.single())
        assertEquals(ChordProBlock.Comment("Repeat x2", CommentStyle.PLAIN, CommentPlacement.IN_SECTION, isInTabOrGrid = true, isInTab = true), blocks[1])
        val secondSection = blocks[2] as ChordProBlock.Section
        assertEquals("Riff", secondSection.label)
        assertEquals(ChordProLine.Tab("e|---3---5---|", continuesEnvironment = true, label = "Riff"), secondSection.lines[0])
        assertEquals(ChordProParser.parseLyrics("la [C]la"), secondSection.lines[1])
    }

    @Test
    fun `a break inside a grid environment does not end the grid`() {
        listOf("{column_break}", "{new_page}", "{np}", "{colb}", "{ci: x}", "{cb: x}").forEach { directive ->
            val blocks = ChordProParser.parse("{start_of_grid}\n| Am . . . |\n$directive\n| C . . . |\n{end_of_grid}").blocks

            assertEquals(3, blocks.size)
            assertEquals(
                ChordProLine.Grid(listOf(GridToken.Bar("|"), GridToken.Chord("C"), GridToken.Beat, GridToken.Beat, GridToken.Beat, GridToken.Bar("|")), line = 1),
                (blocks[2] as ChordProBlock.Section).lines.single(),
            )
        }
    }

    @Test
    fun `a legacy heading name inside a tab environment stays a comment`() {
        val blocks = ChordProParser.parse("{sot}\ne|---0---|\n{c: Solo}\ne|---3---|\n{eot}").blocks

        assertEquals(ChordProBlock.Comment("Solo", CommentStyle.PLAIN, CommentPlacement.IN_SECTION, isInTabOrGrid = true, isInTab = true), blocks[1])
        assertEquals(ChordProLine.Tab("e|---3---|", continuesEnvironment = true), (blocks[2] as ChordProBlock.Section).lines.single())
    }

    @Test
    fun `a legacy heading still opens the section a tab is written in`() {
        val section = ChordProParser.parse("{c: Solo}\n{sot}\ne|---0---|\n{eot}").blocks.single() as ChordProBlock.Section

        assertEquals(SectionType.Custom("solo"), section.type)
        assertEquals("Solo", section.label)
        assertEquals(listOf(ChordProLine.Tab("e|---0---|")), section.lines)
    }

    @Test
    fun `a chorus recall inside a tab environment does not end the tablature`() {
        val blocks = ChordProParser.parse("{sot}\ne|---0---|\n{chorus}\ne|---3---|\n{eot}").blocks

        assertEquals(ChordProBlock.ChorusRecall(null), blocks[1])
        assertEquals(ChordProLine.Tab("e|---3---|", continuesEnvironment = true), (blocks[2] as ChordProBlock.Section).lines.single())
    }

    @Test
    fun `the lines after the first of a tab environment continue it`() {
        assertEquals(
            listOf(ChordProLine.Tab("e|-0-|"), ChordProLine.Tab("e|-2-|", continuesEnvironment = true)),
            (ChordProParser.parse("{sot}\ne|-0-|\ne|-2-|\n{eot}").blocks.single() as ChordProBlock.Section).lines,
        )
        assertEquals(
            listOf(ChordProLine.Tab("e|-0-|"), ChordProLine.Tab("e|-2-|", environment = 1)),
            (ChordProParser.parse("{sov}\n{sot}\ne|-0-|\n{eot}\n{sot}\ne|-2-|\n{eot}\n{eov}").blocks.single() as ChordProBlock.Section).lines,
        )
    }

    @Test
    fun `grid lines are split into tokens`() {
        val section = ChordProParser.parse("{start_of_grid}\n| Am . . . | C . . . |\n{end_of_grid}").blocks.single() as ChordProBlock.Section

        assertEquals(
            listOf(
                GridToken.Bar("|"),
                GridToken.Chord("Am"),
                GridToken.Beat,
                GridToken.Beat,
                GridToken.Beat,
                GridToken.Bar("|"),
                GridToken.Chord("C"),
                GridToken.Beat,
                GridToken.Beat,
                GridToken.Beat,
                GridToken.Bar("|"),
            ),
            (section.lines.single() as ChordProLine.Grid).tokens,
        )
    }

    @Test
    fun `text after the last bar of a grid line is free text`() {
        val section = ChordProParser.parse("{sog}\n| Am | (twice)\n{eog}").blocks.single() as ChordProBlock.Section

        assertEquals(GridToken.Text("(twice)"), (section.lines.single() as ChordProLine.Grid).tokens.last())
    }

    @Test
    fun `the words before the first bar of a grid line are its margin label`() {
        assertEquals(
            listOf(GridToken.Text("A"), GridToken.Bar("||"), GridToken.Chord("G7"), GridToken.Beat, GridToken.Bar("|")),
            ChordProTokens.parseGridTokens("A    || G7 . |"),
        )
        assertEquals(
            listOf(GridToken.Text("Coda"), GridToken.Bar("|"), GridToken.Chord("D7"), GridToken.Bar("|.")),
            ChordProTokens.parseGridTokens("Coda | D7 |."),
        )
        assertEquals(listOf(GridToken.Chord("Am"), GridToken.Chord("C")), ChordProTokens.parseGridTokens("Am C"))
    }

    @Test
    fun `a grid row without its outer bar lines starts and ends on chords`() {
        assertEquals(
            listOf(
                GridToken.Chord("G"),
                GridToken.Bar("|"),
                GridToken.Chord("D"),
                GridToken.Bar("|"),
                GridToken.Chord("Em"),
                GridToken.Bar("|"),
                GridToken.Chord("C"),
            ),
            ChordProTokens.parseGridTokens("G    |    D    |    Em    |    C"),
        )
        assertEquals(
            listOf(GridToken.Chord("Am"), GridToken.Beat, GridToken.Bar("|"), GridToken.Chord("F~G"), GridToken.Bar("|.")),
            ChordProTokens.parseGridTokens("Am . | F~G |."),
        )
        assertEquals(
            listOf(GridToken.Bar("||"), GridToken.Chord("G"), GridToken.Bar(":|"), GridToken.Chord("D7"), GridToken.Repeat("%")),
            ChordProTokens.parseGridTokens("|| G :| D7 %"),
        )
        assertEquals(
            listOf(GridToken.Bar("|:"), GridToken.Chord("C"), GridToken.Bar(":|2"), GridToken.Chord("G")),
            ChordProTokens.parseGridTokens("|: C :|2 G"),
        )
    }

    @Test
    fun `a grid row keeps its margin labels and notes where they are not chords`() {
        assertEquals(
            listOf(GridToken.Text("A"), GridToken.Bar("|:"), GridToken.Chord("G"), GridToken.Bar(":|"), GridToken.Text("x2")),
            ChordProTokens.parseGridTokens("A |: G :| x2"),
        )
        assertEquals(
            listOf(GridToken.Text("A"), GridToken.Bar("|"), GridToken.Chord("G"), GridToken.Bar("|"), GridToken.Text("Coda")),
            ChordProTokens.parseGridTokens("A | G | Coda"),
        )
        assertEquals(
            listOf(GridToken.Text("Intro"), GridToken.Bar("|"), GridToken.Chord("G"), GridToken.Bar("|"), GridToken.Chord("D")),
            ChordProTokens.parseGridTokens("Intro | G | D"),
        )
    }

    @Test
    fun `repeats voltas and chord positions are not chords`() {
        assertEquals(
            listOf(
                GridToken.Bar("|:"),
                GridToken.Chord("C7"),
                GridToken.Text("/"),
                GridToken.Bar(":|:"),
                GridToken.Chord("G7"),
                GridToken.Beat,
                GridToken.Bar(":|2>"),
                GridToken.Chord("D"),
                GridToken.Bar("|"),
            ),
            ChordProTokens.parseGridTokens("|: C7 / :|: G7 . :|2> D |"),
        )
        val voltas = ChordProTokens.parseGridTokens("|1 C :|2 D |")
        assertEquals(GridToken.Bar("|1"), voltas.first())
        assertTrue(GridToken.Bar(":|2") in voltas)
    }

    @Test
    fun `annotations are told apart from chords and empty brackets are dropped`() {
        val section = ChordProParser.parse("[Am]a []b [*hold]c").blocks.single() as ChordProBlock.Section
        val line = section.lines.single() as ChordProLine.Lyrics

        assertEquals("a b c", line.text)
        assertEquals(
            listOf(
                ChordProLine.Lyrics.Chord(position = 0, name = "Am", isAnnotation = false),
                ChordProLine.Lyrics.Chord(position = 4, name = "hold", isAnnotation = true),
            ),
            line.chords,
        )
    }

    @Test
    fun `summarize reports no chords for a lyrics only song and for annotations only`() {
        val lyricsOnly = "{title: T}\n\njust some words\nand some more"
        val annotationsOnly = "{title: T}\n\n[*softly]just some words"

        assertFalse(ChordProParser.summarize(lyricsOnly).hasChords)
        assertFalse(ChordProParser.parse(lyricsOnly).hasChords)
        assertFalse(ChordProParser.summarize(annotationsOnly).hasChords)
        assertFalse(ChordProParser.parse(annotationsOnly).hasChords)
    }

    @Test
    fun `summarize reports chords in lyrics - grids and tabs but not in preformatted text`() {
        assertTrue(ChordProParser.summarize("[Am]a").hasChords)
        assertTrue(ChordProParser.parse("[Am]a").hasChords)
        assertTrue(ChordProParser.summarize("{sog}\n| Am . . . |\n{eog}").hasChords)
        assertTrue(ChordProParser.parse("{sog}\n| Am . . . |\n{eog}").hasChords)
        listOf(
            "{start_of_tab}\ne|--0--3--|\n{end_of_tab}",
            "{start_of_tab}\nAm   G\n{end_of_tab}",
            "{start_of_tab}\ne|--[Am]--|\n{end_of_tab}",
        ).forEach { text ->
            assertTrue(ChordProParser.summarize(text).hasChords, text)
            assertTrue(ChordProParser.parse(text).hasChords, text)
        }
        val preformatted = "{start_of_tab}\nTuning: DADGAD\nlet ring\n{end_of_tab}"
        assertFalse(ChordProParser.summarize(preformatted).hasChords)
        assertFalse(ChordProParser.parse(preformatted).hasChords)
    }

    @Test
    fun `a song with an abc block is summarized as holding sheet music`() {
        assertTrue(ChordProParser.summarize("{title: A}\n{start_of_abc}\nX:1\nK:C\nCDEF|\n{end_of_abc}").hasSheetMusic)
        // After the chords are found the rest of the body is skipped for them, but not for this.
        assertTrue(ChordProParser.summarize("[Am]a\n{start_of_abc}\nX:1\nK:C\nCDEF|\n{end_of_abc}").hasSheetMusic)
        assertFalse(ChordProParser.summarize("[Am]a\n{start_of_tab}\ne|--0--3--|\n{end_of_tab}").hasSheetMusic)
        // A block with no tune renders nothing.
        assertFalse(ChordProParser.summarize("{start_of_abc}\nK:C\nCDEF|\n{end_of_abc}").hasSheetMusic)
    }

    @Test
    fun `summarize and parse agree about chords`() {
        listOf(
            "[Am]a",
            "{sog}\n| Am . . . |\n{eog}",
            "{start_of_tab}\ne|--0--3--|\n{end_of_tab}",
            "{start_of_tab}\nAm   G\n{end_of_tab}",
            "{start_of_tab}\ne|--[Am]--|\n{end_of_tab}",
            "{start_of_tab}\nTuning: DADGAD\nlet ring\n{end_of_tab}",
        ).forEach { text ->
            assertEquals(ChordProParser.summarize(text).hasChords, ChordProParser.parse(text).hasChords, text)
        }
    }

    @Test
    fun `carriage returns are accepted and a trailing newline adds no line`() {
        val song = ChordProParser.parse("{title: T}\r\n\r\n{start_of_verse}\r\n[Am]a\r\n\r\n{end_of_verse}\r\n")

        assertEquals("T", song.metadata.title)
        val section = song.blocks.single() as ChordProBlock.Section
        assertEquals(listOf(ChordProParser.parseLyrics("[Am]a")), section.lines)
    }

    @Test
    fun `unknown and selector suffixed directives are ignored`() {
        val song = ChordProParser.parse("{define: Am base-fret 1 frets 0 0 2 2 1 0}\n{title-guitar: Ignored}\n{pagetype: a4}\n[Am]a")

        assertNull(song.metadata.title)
        assertEquals(emptyMap(), song.metadata.custom)
        assertEquals(1, song.blocks.size)
    }

    @Test
    fun `x prefixed directives are kept as custom metadata`() {
        assertEquals(
            mapOf("x_custom" to listOf("kept")),
            ChordProParser.parse("{x_custom: kept}").metadata.custom,
        )
    }

    @Test
    fun `summarize reads the metadata of a song whose chords come before the last directive`() {
        val summary = ChordProParser.summarize("{title: T}\n\n[Am]a\n\n{tag: campfire}")

        assertTrue(summary.hasChords)
        assertEquals("T", summary.metadata.title)
        assertEquals(listOf("campfire"), summary.metadata.tags)
    }

    @Test
    fun `tags that differ only in case are one tag - the first spelling winning`() {
        assertEquals(listOf("Demo"), ChordProParser.parseMetadata("{tag: Demo}\n{tag: DEMO}\n{tag: demo}").tags)
    }

    @Test
    fun `a dotted capital I and a plain i are the same tag as equals ignoring case says`() {
        assertEquals(listOf("İstanbul"), ChordProParser.parseMetadata("{tag: İstanbul}\n{tag: istanbul}").tags)
    }

    @Test
    fun `the order of tags and languages is the order of the file`() {
        val metadata = ChordProParser.parseMetadata(
            "{tag: b}\n{meta: language hu}\n{tag: c}\n{lang: en}\n{tag: a}\n{meta: language de}\n{tag: B}\n{lang: hu}",
        )

        assertEquals(listOf("b", "c", "a"), metadata.tags)
        assertEquals(listOf("hu", "en", "de"), metadata.languages)
    }

    @Test
    fun `a song keeps only its first MAX_TAGS tags and MAX_LANGUAGES languages`() {
        val tags = (0 until 100_000).joinToString("\n") { "{tag: t$it}" }
        val languages = (0 until 100_000).joinToString("\n") { "{lang: q$it}" }

        assertEquals((0 until ChordProMetadata.MAX_TAGS).map { "t$it" }, ChordProParser.summarize(tags).metadata.tags)
        assertEquals((0 until ChordProMetadata.MAX_LANGUAGES).map { "q$it" }, ChordProParser.summarize(languages).metadata.languages)
    }

    @Test
    fun `parseMetadata matches the metadata of a full parse`() {
        val text = """
            # a comment
            {title: The Title}
            {t: Overridden Title}
            {st: The Subtitle}
            {artist: The Artist}
            {key: Am}
            {capo: 2}
            {transpose: 1}
            {meta: tuning DADGAD}
            {x_custom: kept}
            {comment: Not metadata}

            {start_of_verse: Verse 1}
            [Am]a
            {end_of_verse}
        """.trimIndent()

        assertEquals(ChordProParser.parse(text).metadata, ChordProParser.parseMetadata(text))
        assertEquals("The Title", ChordProParser.parseMetadata(text).title)
    }

    @Test
    fun `parseMetadata reads what the About the song sheet offers the same as a full parse`() {
        val texts = listOf(
            """
            {title: Body first}
            {album: The Album}
            {tag: Folk}

            {start_of_chorus}
            [G]la la
            {end_of_chorus}
            [C]verse
            {year: 1999}
            {composer: Late Composer}
            {tag: Late}
            {meta: language hu}
            {meta: link https://example.com After the body}
            """.trimIndent(),
            """
            {meta: album Meta Album}
            {meta: year 2001}
            {meta: composer Meta Composer}
            {meta: lyricist Meta Lyricist}
            {arranger: One}
            {meta: arranger Two}
            {meta: copyright 1999 Records}
            {sorttitle: Sound of Silence}
            {sortartist: Simon, Paul}
            {meta: duration 3:45}
            {meta: tag Meta}
            {meta: language eng}
            {meta: link https://example.org}
            """.trimIndent(),
            """
            {title: Notes}
            {start_of_abc}
            {album: Inside abc}
            {tag: Inside}
            X:1
            {end_of_abc}
            {lyricist: After abc}
            """.trimIndent(),
            """
            {title: First}
            {tag: One}
            [D]a
            {new_song}
            {title: Second}
            {album: Second Album}
            {tag: Two}
            """.trimIndent(),
            """
            # {tag: commented}
              {tag: indented}
            {tag-guitar: selected}
            {album-piano: Selected Album}
            {start_of_tab}
            {year: 1970}
            e|---0---|
            {end_of_tab}
            {duration: 4:00}
            """.trimIndent(),
            "{year:}\n{album:}\n{composer: }\n{tag:}\n{meta: language}\n{meta: link}",
            "",
        )

        texts.forEach { text ->
            val parsed = ChordProParser.parse(text).metadata
            val scanned = ChordProParser.parseMetadata(text)
            assertEquals(parsed.album, scanned.album, text)
            assertEquals(parsed.year, scanned.year, text)
            assertEquals(parsed.composer, scanned.composer, text)
            assertEquals(parsed.lyricist, scanned.lyricist, text)
            assertEquals(parsed.duration, scanned.duration, text)
            assertEquals(parsed.tags, scanned.tags, text)
            assertEquals(parsed.languages, scanned.languages, text)
            assertEquals(parsed.links, scanned.links, text)
        }
    }

    @Test
    fun `directives written with whitespace instead of a colon are read`() {
        val song = ChordProParser.parse(
            "{title Wonderwall}\n{artist Oasis}\n{tag Needs study}\n{meta language en}\n\n{start_of_verse Verse 1}\n[Am]a\n{end_of_verse}\n\n" +
                    "{start_of_grid shape=\"1+4x2+4\"}\n| C . |\n{end_of_grid}",
        )

        assertEquals("Wonderwall", song.metadata.title)
        assertEquals("Oasis", song.metadata.artist)
        assertEquals(listOf("Needs study"), song.metadata.tags)
        assertEquals(listOf("en"), song.metadata.languages)
        assertEquals(ChordProBlock.Section(SectionType.Verse, "Verse 1", listOf(ChordProParser.parseLyrics("[Am]a"))), song.blocks[0])
        val grid = song.blocks[1] as ChordProBlock.Section
        assertEquals(SectionType.Paragraph, grid.type)
        assertNull(grid.label)
        assertTrue(grid.lines.single() is ChordProLine.Grid)
        assertEquals(ChordProParser.parse("{sov: Verse 1}\n[Am]a\n{eov}"), ChordProParser.parse("{sov label='Verse 1'}\n[Am]a\n{eov}"))
        assertEquals(
            listOf<ChordProBlock>(ChordProBlock.Section(SectionType.Paragraph, null, listOf(ChordProLine.Lyrics("{Verse 2}", emptyList())))),
            ChordProParser.parse("{Verse 2}").blocks,
        )
    }

    @Test
    fun `the standard meta names are read as their own directives`() {
        val text = "{meta: title Amazing Grace}\n{meta: Artist John Newton}\n{meta: key G}\n{meta: capo 2}\n{meta: tuning DADGAD}"
        val metadata = ChordProParser.parse(text).metadata

        assertEquals("Amazing Grace", metadata.title)
        assertEquals("John Newton", metadata.artist)
        assertEquals("G", metadata.key)
        assertEquals(2, metadata.capo)
        assertEquals(mapOf("tuning" to listOf("DADGAD")), metadata.custom)
        assertEquals(metadata, ChordProParser.summarize(text).metadata)
        assertEquals(metadata, ChordProParser.parseMetadata(text))
        assertEquals("B", ChordProParser.summarize("{meta: key H}\n[H]a").metadata.key)
    }

    @Test
    fun `a song is in the key it starts in`() {
        val text = "{key: F}\n[C]a\n{key: A}\n[E]b"

        assertEquals("F", ChordProParser.parse(text).metadata.key)
        assertEquals("F", ChordProParser.summarize(text).metadata.key)
        assertEquals("G", ChordProParser.parse("{key: }\n{key: G}").metadata.key)
    }

    @Test
    fun `a song is played at the tempo and time signature it starts in and with its first capo`() {
        val text = "{title: T}\n{time: 4/4}\n{tempo: 90}\n{capo: 1}\n[C]la\n{time: 3/4}\n{tempo: 140}\n{capo: 3}\n[G]la"

        listOf(ChordProParser.parse(text).metadata, ChordProParser.summarize(text).metadata, ChordProParser.parseMetadata(text)).forEach {
            assertEquals("4/4", it.time)
            assertEquals("90", it.tempo)
            assertEquals(1, it.capo)
        }
        assertEquals("96", ChordProParser.parseMetadata("{tempo: }\n{tempo: 96}").tempo)
    }

    @Test
    fun `a field said once is the first line of it that says something`() {
        val text = "{title: }\n{title: A}\n{t: B}\n{meta: title C}\n{year: 1999}\n{year: }\n{duration: long}\n{duration: 4:28}\n{duration: 3:00}\n[C]la"

        listOf(ChordProParser.parse(text).metadata, ChordProParser.summarize(text).metadata, ChordProParser.parseMetadata(text)).forEach {
            assertEquals("A", it.title)
            assertEquals("1999", it.year)
            assertEquals("4:28", it.duration)
        }
        assertEquals("", ChordProParser.parseMetadata("{title: }").title)
        assertEquals("long", ChordProParser.parseMetadata("{duration: long}").duration)
    }

    @Test
    fun `a line in the body is the song’s value only where its header has no line of that field`() {
        listOf<Triple<String, String, (ChordProMetadata) -> String?>>(
            Triple("key", "A", { it.key }),
            Triple("tempo", "96", { it.tempo }),
            Triple("time", "3/4", { it.time }),
        ).forEach { (name, value, read) ->
            fun readAll(text: String) = listOf(ChordProParser.parse(text).metadata, ChordProParser.summarize(text).metadata, ChordProParser.parseMetadata(text))
                .map { read(it)?.takeIf(String::isNotBlank) }
                .distinct()
                .single()

            assertNull(readAll("{$name: }\n[C]la\n{$name: $value}\nla"), name)
            assertEquals(value, readAll("{$name: }\n{$name: $value}\n[C]la"), name)
            assertEquals(value, readAll("[C]la\n{$name: $value}"), name)
        }
    }

    @Test
    fun `the lines of an abc block are kept verbatim with no chords`() {
        val section = ChordProParser.parse("{start_of_abc}\nX:1\n[CEG]2 [A2B] |\n{end_of_abc}").blocks.single() as ChordProBlock.Section

        assertEquals(SectionType.Custom("abc"), section.type)
        assertEquals(listOf(ChordProLine.Verbatim("X:1", "abc", tune = 0), ChordProLine.Verbatim("[CEG]2 [A2B] |", "abc", tune = 0)), section.lines)
        assertFalse(ChordProParser.summarize("{start_of_ly}\n[c e g]\n{end_of_ly}").hasChords)
        val textBlock = ChordProParser.parse("{start_of_textblock}\nfirst\n{comment: Chorus}\nsecond\n{end_of_textblock}").blocks
        assertEquals(ChordProBlock.Comment("Chorus", CommentStyle.PLAIN, CommentPlacement.IN_SECTION), textBlock[1])
    }

    @Test
    fun `the lines of a LilyPond or an SVG block are verbatim lines of their environment`() {
        val ly = ChordProParser.parse("{start_of_ly: Melody}\n\\relative c' { c4 d e }\n\n<<\n{end_of_ly}").blocks.single() as ChordProBlock.Section
        val svg = ChordProParser.parse("{START_OF_SVG}\n<svg width=\"10\">\n</svg>\n{end_of_svg}").blocks.single() as ChordProBlock.Section

        assertEquals("Melody", ly.label)
        assertEquals(
            listOf(ChordProLine.Verbatim("\\relative c' { c4 d e }", "ly"), ChordProLine.Blank, ChordProLine.Verbatim("<<", "ly")),
            ly.lines,
        )
        assertEquals(listOf(ChordProLine.Verbatim("<svg width=\"10\">", "svg"), ChordProLine.Verbatim("</svg>", "svg")), svg.lines)
    }

    @Test
    fun `the lines of a text block stay chordless lyrics`() {
        val section = ChordProParser.parse("{start_of_textblock}\n[C]first\n<b>second</b>\n{end_of_textblock}").blocks.single() as ChordProBlock.Section

        assertEquals(SectionType.Custom("textblock"), section.type)
        assertEquals(listOf(ChordProLine.Lyrics("[C]first", emptyList()), ChordProLine.Lyrics("<b>second</b>", emptyList())), section.lines)
    }

    @Test
    fun `an abc block written for an instrument carries its selector on every line and comment`() {
        val blocks = ChordProParser.parse("{start_of_abc-piano}\nX:1\n{comment: Left hand}\nCDEF|\n{end_of_abc}").blocks

        assertEquals(listOf(ChordProLine.Verbatim("X:1", "abc", selector = "piano", tune = 0)), (blocks[0] as ChordProBlock.Section).lines)
        assertEquals("piano", (blocks[1] as ChordProBlock.Comment).selector)
        assertEquals(listOf(ChordProLine.Verbatim("CDEF|", "abc", selector = "piano", tune = 0)), (blocks[2] as ChordProBlock.Section).lines)
    }

    @Test
    fun `an abc block cut by a comment keeps its lines verbatim on both sides`() {
        val blocks = ChordProParser.parse("{start_of_abc}\nX:1\n{comment: Second part}\n|:GABc:|\n{end_of_abc}").blocks

        assertEquals(listOf(ChordProLine.Verbatim("X:1", "abc", tune = 0)), (blocks[0] as ChordProBlock.Section).lines)
        assertEquals(listOf(ChordProLine.Verbatim("|:GABc:|", "abc", tune = 0)), (blocks[2] as ChordProBlock.Section).lines)
    }

    @Test
    fun `an abc block inside a verse is a run of the verse which goes on after it`() {
        val blocks = ChordProParser.parse("{start_of_verse: Intro}\n[C]la\n{start_of_abc}\nX:1\nCDEF|\n{end_of_abc}\n[G]li\n{end_of_verse}\n[D]lo").blocks

        assertEquals(2, blocks.size)
        val verse = blocks[0] as ChordProBlock.Section
        assertEquals(SectionType.Verse, verse.type)
        assertEquals("Intro", verse.label)
        assertEquals(listOf(ChordProLine.Verbatim("X:1", "abc", tune = 0), ChordProLine.Verbatim("CDEF|", "abc", tune = 0)), verse.lines.filterIsInstance<ChordProLine.Verbatim>())
        assertEquals(listOf("C", "G"), verse.lines.filterIsInstance<ChordProLine.Lyrics>().flatMap { line -> line.chords.map { it.name } })
        assertEquals(SectionType.Paragraph, (blocks[1] as ChordProBlock.Section).type)
    }

    @Test
    fun `an abc block inside a chorus is recalled with it`() {
        val blocks = ChordProParser.parse("{start_of_chorus}\n[C]la\n{start_of_abc}\nX:1\n{comment: Twice}\nCDEF|\n{end_of_abc}\n{end_of_chorus}\n{chorus}").blocks
        val recall = blocks.last() as ChordProBlock.ChorusRecall

        assertEquals(blocks.dropLast(1), recall.blocks)
        assertEquals(
            listOf(ChordProLine.Verbatim("X:1", "abc", tune = 0), ChordProLine.Verbatim("CDEF|", "abc", tune = 0)),
            recall.blocks.filterIsInstance<ChordProBlock.Section>().flatMap { it.lines }.filterIsInstance<ChordProLine.Verbatim>(),
        )
    }

    @Test
    fun `another end inside an abc block in a verse ends the verse too`() {
        val blocks = ChordProParser.parse("{start_of_verse}\n{start_of_abc}\nX:1\n{end_of_verse}\n[C]la").blocks

        assertEquals(listOf(SectionType.Verse, SectionType.Paragraph), blocks.map { (it as ChordProBlock.Section).type })
        assertEquals("la", ((blocks[1] as ChordProBlock.Section).lines.single() as ChordProLine.Lyrics).text)
    }

        @Test
    fun `an environment with a selector is the environment it selects`() {
        val blocks = ChordProParser.parse("{start_of_chorus-guitar}\n[C]la\n{end_of_chorus}\n{chorus}").blocks

        assertEquals(SectionType.Chorus, (blocks[0] as ChordProBlock.Section).type)
        assertEquals(ChordProBlock.ChorusRecall(null, blocks = listOf(blocks[0])), blocks[1])
        assertEquals(
            SectionType.Custom("pre-chorus"),
            (ChordProParser.parse("{start_of_pre-chorus}\n[C]la\n{end_of_pre-chorus}").blocks.single() as ChordProBlock.Section).type,
        )
        val tab = ChordProParser.parse("{start_of_tab-guitar}\ne|--0--|\n{end_of_tab}").blocks.single() as ChordProBlock.Section
        assertEquals(listOf(ChordProLine.Tab("e|--0--|", selector = "guitar")), tab.lines)
    }

    @Test
    fun `a negated selector is read as the directive it is written on`() {
        assertEquals("X", ChordProParser.parse("{title-guitar!: X}").metadata.title)
        assertNull(ChordProParser.parse("{title-guitar: Y}").metadata.title)
        assertNull(ChordProDirectives.matchDirective("{tit!le: X}"))
        assertNull(ChordProDirectives.matchDirective("{title!: X}"))
    }

    @Test
    fun `a highlight is shown as a comment and never taken for a heading`() {
        val blocks = ChordProParser.parse("{highlight: Chorus}\n[C]la").blocks

        assertEquals(ChordProBlock.Comment("Chorus", CommentStyle.PLAIN), blocks.first())
        assertEquals(SectionType.Paragraph, (blocks[1] as ChordProBlock.Section).type)
        val tab = ChordProParser.parse("{sot}\ne|-3-|\n{highlight: x}\ne|-5-|\n{eot}").blocks
        assertEquals(3, tab.size)
        assertEquals(ChordProLine.Tab("e|-3-|"), (tab[0] as ChordProBlock.Section).lines.single())
        assertEquals(ChordProBlock.Comment("x", CommentStyle.PLAIN, CommentPlacement.IN_SECTION, isInTabOrGrid = true, isInTab = true), tab[1])
        assertEquals(ChordProLine.Tab("e|-5-|", continuesEnvironment = true), (tab[2] as ChordProBlock.Section).lines.single())
    }

    @Test
    fun `summarize and parse agree about the key of generated songs`() {
        // The full parse finds German notation by walking its own model, independently of the summary's probe, so a
        // probe that missed a place where a chord name can stand would make the two disagree about the key.
        val random = Random(14)
        repeat(20_000) {
            val text = (1..random.nextInt(1, 6)).joinToString("\n") { GERMAN_PROBE_PIECES.random(random) }
            val key = ChordProParser.parse(text).metadata.key
            assertEquals(key, ChordProParser.summarize(text).metadata.key, text)
            assertEquals(key, ChordProParser.parseMetadata(text).key, text)
        }
    }

    @Test
    fun `German notation is looked for only where chord names are written`() {
        assertEquals("B", ChordProParser.summarize("{key: B}\nthe house [Am]x").metadata.key)
        assertEquals("Bb", ChordProParser.summarize("{key: B}\n[Hm7]x").metadata.key)
        assertEquals("Bb", ChordProParser.summarize("{key: B}\n{start_of_grid}\n| H . |\n{end_of_grid}").metadata.key)
        assertEquals("B", ChordProParser.summarize("{key: B}\n{start_of_abc}\n[H] abc\n{end_of_abc}").metadata.key)
    }

    @Test
    fun `environment labels are read as ChordPro reads each kind of start`() {
        fun labels(text: String) = ChordProParser.parse(text).blocks.map {
            when (it) {
                is ChordProBlock.Section -> it.label
                is ChordProBlock.ChorusRecall -> "recall " + it.label
                else -> null
            }
        }
        assertEquals(listOf<String?>("Chorus", "recall Again"), labels("{soc: label=Chorus}\n[G]la\n{eoc}\n{chorus: label=Again}"))
        assertEquals(listOf<String?>("Verse"), labels("{sov: label=\"Verse\" twice}\nla\n{eov}"))
        assertEquals(listOf<String?>("Verse 1"), labels("{sov: label=\"Verse 1\" foo=\"x\"}\nla\n{eov}"))
        assertEquals(listOf<String?>("Verse"), labels("{sov: label=\"Verse}\nla\n{eov}"))
        assertEquals(listOf<String?>("0", "recall 0"), labels("{sov: 0}\nla\n{eov}\n{chorus: label=0}"))
        assertEquals(listOf<String?>("Verse 1"), labels("{sov: Verse 1}\nla\n{eov}"))
        assertEquals(listOf<String?>("Tune"), labels("{start_of_abc: label=Tune width=80%}\nX:1\n{end_of_abc}"))
    }

    private companion object {
        val GERMAN_PROBE_PIECES = listOf(
            "{key: H}", "{key: B}", "{key: Bb}", "{key: h}", "{key: Hm}",
            "The house [H]here",
            "[h]oh [B]yes",
            "the [Am]hill",
            "[C/h]low, [C/H]low",
            "{start_of_grid}\n| H . B . |\n{end_of_grid}",
            "{start_of_grid}\nH | C . |\n{end_of_grid}",
            "{start_of_tab}\n H   B\ne|--1h2--|\n{end_of_tab}",
            "{start_of_tab}\n E   H7\ne|--1h2--|\n{end_of_tab}",
            "{start_of_abc}\n[H] abc\n{end_of_abc}",
            "{comment: [H] here}",
            "# [H] comment",
            "[*Hush] quiet",
            "[ H ]spaced",
            "[Hmaj7]x",
            "[Bb]x",
            "[Hello] word",
            "{start_of_verse}\n[H]verse\n{end_of_verse}",
            "plain the line",
        )
        const val KEY_CHANGE = "{title: Key Change}\n{start_of_verse}\n[C]one [G]two\n{end_of_verse}\n\n{transpose: 2}\n{start_of_chorus}\n[C]three [G]four\n{end_of_chorus}"
    }
}
