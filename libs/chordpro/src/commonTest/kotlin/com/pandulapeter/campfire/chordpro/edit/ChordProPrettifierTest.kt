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
import com.pandulapeter.campfire.chordpro.assertTakesTimeInProportion
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChordProPrettifierTest {

    @Test
    fun `metadata follows the shared order and repeated directives retain their order`() {
        val raw = "{meta: link https://example.com Song}\n{tag: Second}\n{capo: 2}\n{artist: Singer}\n{t: Song}\n{tag: First}\n{meta: language en}\n{key: G}\nWords"
        assertEquals(
            "{t: Song}\n{artist: Singer}\n{key: G}\n{capo: 2}\n{tag: Second}\n{tag: First}\n{meta: language en}\n{meta: link https://example.com Song}\n\nWords\n",
            ChordProPrettifier.prettify(raw),
        )
        assertEquals(ChordProParser.parse(raw), ChordProParser.parse(ChordProPrettifier.prettify(raw)))
    }

    @Test
    fun `sections have one separating blank line and content retains its spacing`() {
        val raw = "\r\n{artist: Singer}\r\n\r\n{title: Song}\r\n{sov: Verse 1}\r\n  [G]Hello   world  \r\n{eov}\r\n{soc}\r\n[C]Sing\r\n{eoc}\r\n\r\n\r\n"
        assertEquals(
            "{title: Song}\n{artist: Singer}\n\n{sov: Verse 1}\n  [G]Hello   world  \n{eov}\n\n{soc}\n[C]Sing\n{eoc}\n",
            ChordProPrettifier.prettify(raw),
        )
        assertEquals(ChordProParser.parse(raw), ChordProParser.parse(ChordProPrettifier.prettify(raw)))
    }

    @Test
    fun `blank lines at the end of a section are removed and the one between sections stays`() {
        val raw = "{title: Song}\n\n{start_of_verse}\nHello\n\n\n{end_of_verse}\n\n{soc}\n  [C]Sing\n \n{eoc}\n\n{sov}\n{sot}\ne|--0--|\n\n{eot}\n\n{eov}\n"
        val formatted = ChordProPrettifier.prettify(raw)
        assertEquals(
            "{title: Song}\n\n{start_of_verse}\nHello\n{end_of_verse}\n\n{soc}\n  [C]Sing\n{eoc}\n\n{sov}\n{sot}\ne|--0--|\n\n{eot}\n{eov}\n",
            formatted,
        )
        assertEquals(formatted, ChordProPrettifier.prettify(formatted))
        val caret = raw.indexOf("\n\n\n{end_of_verse}") + 2
        assertEquals(formatted.indexOf("{end_of_verse}"), ChordProPrettifier.prettifiedOffset(raw, formatted, caret))
        assertEquals(formatted.indexOf("Sing") + 2, ChordProPrettifier.prettifiedOffset(raw, formatted, raw.indexOf("Sing") + 2))
    }

    @Test
    fun `tab grid and nested environment interiors are untouched`() {
        val interior = "{sov}\n{sot}\n    G     C  \n\n\n e|--0--   \n{eot}\n{sog}\n | G . | C . |  \n\n{eog}\n{eov}"
        assertEquals("{title: Song}\n\n$interior\n", ChordProPrettifier.prettify("{title: Song}\n$interior"))
    }

    @Test
    fun `tab and grid runs stay in the paragraph they open or continue`() {
        for (raw in listOf(
            "Hello [G]world\n{start_of_tab}\ne|--0--|\n{end_of_tab}\nMore [C]words",
            "{sot}\ne|--0--|\n{eot}\nMore [C]words",
            "Hello\n{sot}\ne|-0-|\n{eot}\nMore",
        )) {
            assertEquals("$raw\n", ChordProPrettifier.prettify(raw))
            assertEquals(ChordProParser.parse(raw).blocks, ChordProParser.parse(ChordProPrettifier.prettify(raw)).blocks)
        }
    }

    @Test
    fun `balanced fragments preserve their sections and format idempotently`() {
        val random = Random(1)
        val fragments = listOf(
            "Hello [G]world", "More [C]words", "", "{chorus}",
            "{sot}\ne|--0--|\n{eot}", "{sot}\ne|--0--|\n\ne|-1-|\n{eot}",
            "{sog}\n | G . | C . |\n{eog}", "{soc}\n[C]Sing\n{eoc}", "{sov}\nVerse\n{eov}",
            "{c: Chorus}", "{c: x2}", "{ci: softly}", "{np}",
        )
        repeat(2000) {
            val raw = List(random.nextInt(1, 7)) { fragments[random.nextInt(fragments.size)] }.joinToString("\n")
            val formatted = ChordProPrettifier.prettify(raw)
            assertEquals(ChordProParser.parse(raw).blocks, ChordProParser.parse(formatted).blocks, raw)
            assertEquals(formatted, ChordProPrettifier.prettify(formatted), raw)
        }
    }

    @Test
    fun `delegated syntax including metadata shaped lines is literal`() {
        for (name in listOf("abc", "ly", "svg", "textblock")) {
            val interior = "{start_of_$name}\n  # literal  \n{title: Literal}\n{new_song}\n{ c d e }\n\n\n{end_of_$name}"
            assertEquals("{title: Song}\n\n$interior\n\n[G]Next\n", ChordProPrettifier.prettify("{title: Song}\n$interior\n[G]Next"))
        }
    }

    @Test
    fun `source comments settings and custom directives survive`() {
        val raw = "# Copyright\n{artist: Singer}\n{title: Song}\n# About the capo\n{capo: 2}\n{transpose: 3}\n{meta: custom Something}\n{x_custom: Value}\n{define: C frets x 3 2 0 1 0}\nWords\n{key: D}\n{unknown: Something}\nMore"
        val expected = "# Copyright\n{title: Song}\n{artist: Singer}\n# About the capo\n{capo: 2}\n{transpose: 3}\n{meta: custom Something}\n{x_custom: Value}\n{define: C frets x 3 2 0 1 0}\n\nWords\n{key: D}\n{unknown: Something}\nMore\n"
        assertEquals(expected, ChordProPrettifier.prettify(raw))
        assertEquals(ChordProParser.parse(raw), ChordProParser.parse(expected))
    }

    @Test
    fun `comments separate headings without separating them from their following lyrics`() {
        assertEquals("{c: Verse}\nWords\n\n{c: Chorus}\nSing\n\n{chorus}\n\n{np}\n\nMore\n",
            ChordProPrettifier.prettify("{c: Verse}\nWords\n{c: Chorus}\nSing\n{chorus}\n{np}\nMore"))
    }

    @Test
    fun `a comment or a break inside a heading section stays inside it`() {
        listOf(
            "{c: Chorus}\nLine one\n{c: x2}\nLine two\n\n{chorus}",
            "{c: Chorus}\nLine one\n{np}\nLine two\n\n{chorus}",
            "Line one\n{c: note}\nLine two",
        ).forEach { raw ->
            val formatted = ChordProPrettifier.prettify(raw)
            assertEquals(ChordProParser.parse(raw).blocks, ChordProParser.parse(formatted).blocks, raw)
            assertEquals(formatted, ChordProPrettifier.prettify(formatted), raw)
        }
    }

    @Test
    fun `a collection formats each header without removing its separators`() {
        assertEquals("{title: First}\n{artist: A}\n\nWords\n\n{ns}\n\n{title: Second}\n{artist: B}\n\nMore\n",
            ChordProPrettifier.prettify("{artist: A}\n{title: First}\nWords\n{ns}\n{artist: B}\n{title: Second}\nMore"))
    }

    @Test
    fun `unfinished literal environments keep final blanks`() {
        val raw = "{sot}\n e|--0--  \n\n\n"
        assertEquals(raw, ChordProPrettifier.prettify(raw))
    }

    @Test
    fun `empty and whitespace only input stays empty`() {
        for (raw in listOf("", " ", "\r\n \r\n\t")) assertEquals("", ChordProPrettifier.prettify(raw))
    }

    @Test
    fun `the song’s own tempo and time in the body move into the header`() {
        val raw = "{title: Song}\n\n[C]Words\n{tempo: fast}\n{meta: tempo 90}\n[G]More\n{time: 3/4}\n{tempo: 120}\n"
        assertEquals("{title: Song}\n{meta: tempo 90}\n{time: 3/4}\n\n[C]Words\n{tempo: fast}\n[G]More\n{tempo: 120}\n", ChordProPrettifier.prettify(raw))
        assertEquals(ChordProParser.parse(raw), ChordProParser.parse(ChordProPrettifier.prettify(raw)))
    }

    @Test
    fun `a header line of the field keeps every body line where it stands`() {
        listOf(
            "{title: Song}\n{tempo}\n\n[C]Words\n\n{tempo: 90}\n[G]More\n",
            "{title: Song}\n{tempo: 120}\n\n{start_of_abc}\n{tempo: 90}\n{end_of_abc}\n",
        ).forEach { raw -> assertEquals(raw, ChordProPrettifier.prettify(raw), raw) }
    }

    @Test
    fun `changes with only blank lines between them are one group heading what follows`() {
        val raw = "{tempo: 120}\n{time: 4/4}\n{sov}\n[C]a\n{eov}\n{time: 3/4}\n\n\n{tempo: 90}\n\n{soc}\n[C]b\n{eoc}\n"
        val formatted = ChordProPrettifier.prettify(raw)

        assertEquals("{tempo: 120}\n{time: 4/4}\n\n{sov}\n[C]a\n{eov}\n\n{tempo: 90}\n{time: 3/4}\n{soc}\n[C]b\n{eoc}\n", formatted)
        assertEquals(ChordProParser.parse(raw), ChordProParser.parse(formatted))
        assertEquals(formatted, ChordProPrettifier.prettify(formatted))
    }

    @Test
    fun `a change inside a paragraph stays inside it`() {
        val raw = "{tempo: 120}\n\n[C]a\n{tempo: 90}\n[C]b\n"
        val formatted = ChordProPrettifier.prettify(raw)

        assertEquals(raw, formatted)
        assertEquals(ChordProParser.parse(raw), ChordProParser.parse(formatted))
    }

    @Test
    fun `a blank line that closes a paragraph after the change cutting it is kept`() {
        val raws = listOf(
            "{title: X}\n{tempo: 100}\n\nla\n{tempo: 120}\n\nlo",
            "{title: X}\n{tempo: 100}\n\nla\n{tempo: 120}\n\n{time: 3/4}\n\nlo",
            "{title: X}\n{tempo: 100}\n\nla\n{tempo: 120}\nlo",
            "{title: X}\n{tempo: 100}\n\nla\n\n{tempo: 120}\n\nlo",
        )

        assertEquals("{title: X}\n{tempo: 100}\n\nla\n{tempo: 120}\n\nlo\n", ChordProPrettifier.prettify(raws.first()))
        raws.forEach { raw ->
            val formatted = ChordProPrettifier.prettify(raw)
            assertEquals(ChordProParser.parse(raw), ChordProParser.parse(formatted), raw)
            assertEquals(formatted, ChordProPrettifier.prettify(formatted), raw)
        }
    }

    @Test
    fun `the caret stays on a tempo moved into the header`() {
        val before = "{title: Song}\n\n[C]Words\n{tempo: 90}\n"
        val after = ChordProPrettifier.prettify(before)

        assertEquals(after.indexOf("90"), ChordProPrettifier.prettifiedOffset(before, after, before.indexOf("90")))
    }

    @Test
    fun `formatting maps the caret to its lyric line and removed blanks to the next line`() {
        val before = "{artist: Singer}\n{title: Song}\n\n\nHello world"
        val after = ChordProPrettifier.prettify(before)
        assertEquals(after.indexOf("Hello") + 3, ChordProPrettifier.prettifiedOffset(before, after, before.indexOf("Hello") + 3))
        assertEquals(after.indexOf("Hello"), ChordProPrettifier.prettifiedOffset(before, after, before.indexOf("\n\n\n") + 2))
        for (offset in before.indices) assertEquals(offset, ChordProPrettifier.prettifiedOffset(before, before, offset))
        val lines = "{title: T}\n{artist: A}\nHello\nWorld"
        val sorted = ChordProPrettifier.prettify(lines)
        val end = lines.indexOf("Hello") + "Hello".length
        assertEquals(sorted.indexOf("Hello") + "Hello".length, ChordProPrettifier.prettifiedOffset(lines, sorted, end))
        val indented = "  {artist: Singer}\n {title: Song}\nWords"
        val formatted = ChordProPrettifier.prettify(indented)
        assertEquals(formatted.indexOf("Singer") + 2, ChordProPrettifier.prettifiedOffset(indented, formatted, indented.indexOf("Singer") + 2))
    }

    @Test
    fun `formatting accepts arbitrary offsets and all supported line endings`() {
        for (before in listOf("", "Words", "{artist: A}\r\n{title: T}\r\nWords\r\n", "One\rTwo", "One\n\nTwo")) {
            for (after in listOf("", ChordProPrettifier.prettify(before))) {
                for (offset in -3..before.length + 3) {
                    assertTrue(ChordProPrettifier.prettifiedOffset(before, after, offset) in 0..after.length)
                }
            }
        }
        val before = "{artist: A}\r\n{title: T}\r\nWords"
        val after = ChordProPrettifier.prettify(before)
        assertEquals(after.indexOf("Words") + 2, ChordProPrettifier.prettifiedOffset(before, after, before.indexOf("Words") + 2))
        assertEquals(after.indexOf("Words"), ChordProPrettifier.prettifiedOffset(before, after, before.indexOf("\r\n", before.indexOf("{title")) + 1))
    }

    @Test
    fun `repeated lines map without searching their earlier matches again`() {
        fun texts(lines: Int) = ("{c: Chorus}\n".repeat(lines) + "Last lyric").let { before -> before to ChordProPrettifier.prettify(before) }
        // Searching each line's earlier matches again grows with the square of the lines.
        assertTakesTimeInProportion(wholeSize = 50_000, inputOf = ::texts) { (before, after) ->
            ChordProPrettifier.prettifiedOffset(before, after, before.indexOf("Last lyric") + 4)
        }
        val (before, after) = texts(50_000)
        assertEquals(after.indexOf("Last lyric") + 4, ChordProPrettifier.prettifiedOffset(before, after, before.indexOf("Last lyric") + 4))
    }

    @Test
    fun `a new song inside an open environment is not counted as one when moving tempos into headers`() {
        val formatted = ChordProPrettifier.prettify(NEW_SONG_IN_CHORUS)

        assertEquals(formatted, ChordProPrettifier.prettify(formatted))
        assertEquals(1, formatted.lines().count { it == "{tempo: 100}" }, formatted)
        assertFalse("{tempo" in formatted.substringAfterLast("{new_song}"), formatted)
    }

    @Test
    fun `formatting is idempotent for complete and unfinished documents`() {
        val inputs = listOf(
            "{artist: A}\n{title: T}\n{sov}\n[G]Words\n{eov}\n{soc}\n[C]Sing\n{eoc}",
            "# Comment\n{t: T}\n{meta: custom Value}\nWords\n\n\nMore",
            "{start_of_svg}\n  <svg/>  \n\n",
            "{sot}\n e|--0--  \n\n\n",
            "{title: One}\n{ns}\n{title: Two}",
            NEW_SONG_IN_CHORUS,
        )
        for (raw in inputs) {
            val formatted = ChordProPrettifier.prettify(raw)
            assertEquals(formatted, ChordProPrettifier.prettify(formatted))
            assertTrue(formatted.endsWith("\n"))
        }
    }

    @Test
    fun `chord definitions are formatted where they stand as before there were chord diagrams`() {
        // An import compares formatted texts, so a library file holding definitions that came out differently would be
        // asked about as a conflict: the definitions anchor the header around them like any directive the app does not
        // order.
        assertEquals(
            "{artist: A}\n{define: G frets 3 2 0 0 0 3}\n{title: T}\n{define-ukulele: C frets 0 0 0 3}\n{key: G}\n\n[G]la\n\n{define: D keys 0 4 7}\n[D]lo\n",
            ChordProPrettifier.prettify(
                "{artist: A}\n{define: G frets 3 2 0 0 0 3}\n{title: T}\n{define-ukulele: C frets 0 0 0 3}\n{key: G}\n[G]la\n\n{define: D keys 0 4 7}\n[D]lo",
            ),
        )
        assertEquals(
            "{title: T}\n{chord: Am}\n{define: G base-fret 1 frets 3 2 0 0 0 3}\n\n[G]la\n",
            ChordProPrettifier.prettify("{title: T}\n{chord: Am}\n{define: G base-fret 1 frets 3 2 0 0 0 3}\n\n\n[G]la"),
        )
    }

    @Test
    fun `a stray end of a tab or grid leaves the paragraph it stands in whole`() {
        for (raw in listOf("la\n{eot}\nlo", "la\n{end_of_grid}\nlo")) {
            val formatted = ChordProPrettifier.prettify(raw)
            assertEquals("$raw\n", formatted)
            assertEquals(ChordProParser.parse(raw).blocks, ChordProParser.parse(formatted).blocks)
        }
    }

    @Test
    fun `a break after a stray end of a section is formatted the same the second time`() {
        val formatted = ChordProPrettifier.prettify("la\n{end_of_chorus}\n{np}\n{c: x}")
        assertEquals("la\n{end_of_chorus}\n\n{np}\n\n{c: x}\n", formatted)
        assertEquals(formatted, ChordProPrettifier.prettify(formatted))
    }

    @Test
    fun `a blank line that a line of a section goes on in stays before the end of the section`() {
        val raw = "{title: X}\n\n{start_of_verse}\nSome words \\\n\n{end_of_verse}\n\nAfter\n"
        assertEquals(raw, ChordProPrettifier.prettify(raw))
    }

    @Test
    fun `a tempo that a line above it goes on in is no tempo to move into the header`() {
        val raw = "{title: X}\n\nWords \\\n{tempo: 100}\nMore\n"
        assertEquals(raw, ChordProPrettifier.prettify(raw))
    }

    private companion object {
        const val NEW_SONG_IN_CHORUS =
            "{title: A}\n{start_of_chorus}\nla\n{new_song}\n{title: B}\nlb\n{tempo: 100}\n{end_of_chorus}\n{new_song}\n{title: C}\n\nlc"
    }
}
