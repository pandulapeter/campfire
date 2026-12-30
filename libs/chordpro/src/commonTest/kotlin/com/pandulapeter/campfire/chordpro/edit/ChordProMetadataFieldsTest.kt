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
import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields.Field
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ChordProMetadataFieldsTest {

    @Test
    fun `several lines of a credit are read and edited as one value`() {
        val text = "{title: T}\n{artist: Simon}\n{meta: artist Garfunkel}\n{composer: A, B}\nla"
        val metadata = ChordProParser.parseMetadata(text)

        assertEquals(listOf("Simon", "Garfunkel"), metadata.artists)
        assertEquals("Simon, Garfunkel", ChordProMetadataFields.valueOf(metadata, Field.ARTIST))
        assertSame(text, ChordProMetadataFields.set(text, mapOf(Field.ARTIST to "Simon, Garfunkel")))
        assertEquals("{title: T}\n{artist: Cash}\n{composer: A, B}\nla", ChordProMetadataFields.set(text, mapOf(Field.ARTIST to "Cash")))
        assertEquals("{title: T}\n{composer: A, B}\nla", ChordProMetadataFields.set(text, mapOf(Field.ARTIST to null)))
    }

    @Test
    fun `only the first artist’s sort name is edited and the other artists keep theirs`() {
        val text = "{title: T}\n{artist: Paul Simon}\n{artist: Art Garfunkel}\n{meta: sortartist Simon, Paul}\n{sortartist: Garfunkel, Art}\nla"

        assertEquals("Simon, Paul", ChordProMetadataFields.valueOf(ChordProParser.parseMetadata(text), Field.SORT_ARTIST))
        assertSame(text, ChordProMetadataFields.set(text, mapOf(Field.SORT_ARTIST to "Simon, Paul")))
        assertEquals(text.replace("Simon, Paul", "Simon"), ChordProMetadataFields.set(text, mapOf(Field.SORT_ARTIST to "Simon")))
        val cleared = ChordProMetadataFields.set(text, mapOf(Field.SORT_ARTIST to null))
        assertEquals("", ChordProParser.parseMetadata(cleared).sortArtist)
        assertTrue("{sortartist: Garfunkel, Art}" in cleared, cleared)
        assertEquals(text, ChordProMetadataFields.set(cleared, mapOf(Field.SORT_ARTIST to "Simon, Paul")))
    }

    @Test
    fun `a sort name is written into the header and taken out whole`() {
        val text = "{title: The Boxer}\n{artist: Simon}\n\nla"

        val sorted = ChordProMetadataFields.set(text, mapOf(Field.SORT_TITLE to "Boxer", Field.SORT_ARTIST to "Paul"))

        assertEquals("Boxer" to "Paul", ChordProParser.parseMetadata(sorted).let { it.sortTitle to it.sortArtist })
        assertEquals(text, ChordProMetadataFields.set(sorted, mapOf(Field.SORT_TITLE to "", Field.SORT_ARTIST to null)))
    }

    @Test
    fun `a credit named twice counts once`() {
        assertEquals("Simon", ChordProParser.parseMetadata("{artist: Simon}\n{artist: }\n{artist: Simon}").artist)
    }

    @Test
    fun `a value is rewritten where it stands - in the spelling it was written in`() {
        val text = "{t: Old}\n{meta: artist Someone}\n\n[G]La"

        val result = ChordProMetadataFields.set(text, mapOf(Field.TITLE to "New", Field.ARTIST to "Somebody"))

        assertEquals("{t: New}\n{meta: artist Somebody}\n\n[G]La", result)
    }

    @Test
    fun `a rewritten value keeps the name its line was written with - its case and its selector`() {
        val text = "{Title: Old}\n{capo-guitar!: 2}\n{meta: tempo 90}\n\n[G]La"

        val result = ChordProMetadataFields.set(text, mapOf(Field.TITLE to "New", Field.CAPO to "3", Field.TEMPO to "100"))

        assertEquals("{Title: New}\n{capo-guitar!: 3}\n{meta: tempo 100}\n\n[G]La", result)
    }

    @Test
    fun `a missing field is written into the header in order`() {
        val text = "{title: T}\n{key: G}\n\nLa"

        val result = ChordProMetadataFields.set(text, mapOf(Field.ALBUM to "Record", Field.YEAR to "1969"))

        assertEquals("{title: T}\n{album: Record}\n{year: 1969}\n{key: G}\n\nLa", result)
    }

    @Test
    fun `a blank value removes the field`() {
        assertEquals("{title: T}\nLa", ChordProMetadataFields.set("{title: T}\n{year: 1969}\nLa", mapOf(Field.YEAR to "  ")))
        assertEquals("{title: T}\nLa", ChordProMetadataFields.set("{title: T}\n{year: 1969}\nLa", mapOf(Field.YEAR to null)))
    }

    @Test
    fun `the readable line is the one rewritten`() {
        val result = ChordProMetadataFields.set("{tempo: Moderato}\n{title: T}\n{tempo: 96}\n\nLa", mapOf(Field.TEMPO to "100"))

        assertEquals("{title: T}\n{tempo: 100}\n\nLa", result)
    }

    @Test
    fun `the lines the parser reads past are dropped`() {
        val result = ChordProMetadataFields.set("{title: A}\n{title: B}\nLa", mapOf(Field.TITLE to "C"))

        assertEquals("{title: C}\nLa", result)
    }

    @Test
    fun `the first line that says something is the one rewritten`() {
        assertEquals("{title: C}\nLa", ChordProMetadataFields.set("{title: }\n{title: A}\n{t: B}\nLa", mapOf(Field.TITLE to "C")))
        assertEquals("{duration: 3:00}\nLa", ChordProMetadataFields.set("{duration: long}\n{duration: 4:28}\nLa", mapOf(Field.DURATION to "3:00")))
    }

    @Test
    fun `an unchanged text is returned as it is`() {
        val text = "{title:   T  }\r\n{artist: A}\r\n"

        assertSame(text, ChordProMetadataFields.set(text, mapOf(Field.TITLE to "T", Field.ARTIST to " A", Field.ALBUM to "")))
    }

    @Test
    fun `line endings survive an edit`() {
        assertEquals("{title: B}\r\nLa\r\n", ChordProMetadataFields.set("{title: A}\r\nLa\r\n", mapOf(Field.TITLE to "B")))
    }

    @Test
    fun `a line break in a value does not end the directive`() {
        assertEquals("{title: A B}\nLa", ChordProMetadataFields.set("{title: T}\nLa", mapOf(Field.TITLE to "A\nB")))
    }

    @Test
    fun `values are read back the way the parser reads them`() {
        val metadata = ChordProParser.parseMetadata("{title: T}\n{meta: album Record}\n{year: }")

        assertEquals("T", ChordProMetadataFields.valueOf(metadata, Field.TITLE))
        assertEquals("Record", ChordProMetadataFields.valueOf(metadata, Field.ALBUM))
        assertEquals(null, ChordProMetadataFields.valueOf(metadata, Field.YEAR))
        assertEquals(null, ChordProMetadataFields.valueOf(metadata, Field.ARTIST))
    }

    @Test
    fun `the time signature is written where the song is played rather than among what it is`() {
        assertEquals("{title: T}\n{time: 6/8}\nLa", ChordProMetadataFields.set("{title: T}\n{time: 4/4}\nLa", mapOf(Field.TIME to "6/8")))
        assertEquals("{title: T}\n{key: G}\n{time: 3/4}\nLa", ChordProMetadataFields.set("{title: T}\n{key: G}\nLa", mapOf(Field.TIME to "3/4")))
        assertEquals("3/4", ChordProMetadataFields.valueOf(ChordProParser.parseMetadata("{time: 3/4}"), Field.TIME))
    }

    @Test
    fun `the key is set on the line the song starts in and leaves its modulations alone`() {
        val text = "{title: T}\n{key: G}\n[G]La\n{key: A}\n[A]La"

        assertEquals("{title: T}\n{key: C}\n[G]La\n{key: A}\n[A]La", ChordProMetadataFields.set(text, mapOf(Field.KEY to "C")))
        val cleared = ChordProMetadataFields.set(text, mapOf(Field.KEY to ""))
        assertEquals("{title: T}\n{key: }\n[G]La\n{key: A}\n[A]La", cleared)
        assertEquals(null, ChordProMetadataFields.valueOf(ChordProParser.summarize(cleared).metadata, Field.KEY))
        assertEquals("{title: T}\n{meta: key }\n[G]La\n{key: A}", ChordProMetadataFields.set("{title: T}\n{meta: key G}\n[G]La\n{key: A}", mapOf(Field.KEY to null)))
    }

    @Test
    fun `the header lines of a field the song changes mid-song are one value and its body lines are its changes`() {
        assertEquals("{tempo: 120}\nLa", ChordProMetadataFields.set("{tempo: 90}\n{tempo: 100}\nLa", mapOf(Field.TEMPO to "120")))
        assertEquals("{title: T}\nLa", ChordProMetadataFields.set("{title: T}\n{key: G}\nLa", mapOf(Field.KEY to null)))
        assertEquals("[C]la\n{key: A}", ChordProMetadataFields.set("[C]la\n{key: G}", mapOf(Field.KEY to "A")))
        assertEquals("[C]la\n{key: A}", ChordProMetadataFields.set("[C]la\n{key: G}\n{key: A}", mapOf(Field.KEY to null)))
    }

    @Test
    fun `the tempo and the time signature are set on the lines the song starts in and leave their changes alone`() {
        val text = "{title: T}\n{time: 4/4}\n{tempo: 90}\n[C]La\n{time: 3/4}\n{tempo: 140}\n[G]La"

        assertEquals(
            "{title: T}\n{time: 6/8}\n{tempo: 90}\n[C]La\n{time: 3/4}\n{tempo: 140}\n[G]La",
            ChordProMetadataFields.set(text, mapOf(Field.TIME to "6/8")),
        )
        assertEquals(
            "{title: T}\n{time: 4/4}\n{tempo: 100}\n[C]La\n{time: 3/4}\n{tempo: 140}\n[G]La",
            ChordProMetadataFields.set(text, mapOf(Field.TEMPO to "100")),
        )
    }

    @Test
    fun `the song defaults change the opening values and every change in the body stays one`() {
        val text = "{title: T}\n{tempo: 120}\n{time: 4/4}\n\n[C]La\n{tempo: 90}\n{time: 3/4}\n[G]La"
        val changes = listOf(ChordProBlock.Timing(tempo = "90", time = "3/4"))

        val edited = ChordProMetadataFields.set(text, mapOf(Field.TEMPO to "100", Field.TIME to "6/8"))
        assertEquals("100", ChordProParser.parse(edited).metadata.tempo)
        assertEquals(changes, ChordProParser.parse(edited).blocks.filterIsInstance<ChordProBlock.Timing>())

        val cleared = ChordProMetadataFields.set(text, mapOf(Field.TEMPO to null))
        assertEquals("{title: T}\n{tempo: }\n{time: 4/4}\n\n[C]La\n{tempo: 90}\n{time: 3/4}\n[G]La", cleared)
        assertEquals("", ChordProParser.parse(cleared).metadata.tempo)
        assertEquals(changes, ChordProParser.parse(cleared).blocks.filterIsInstance<ChordProBlock.Timing>())
    }

    @Test
    fun `the empty lines of the new song template are filled in where they stand`() {
        val template = "{title: T}\n{key: }\n{capo: }\n{tempo: }\n{time: }\n\nLa"

        assertEquals(
            "{title: T}\n{key: Am}\n{capo: 2}\n{tempo: 96}\n{time: 3/4}\n\nLa",
            ChordProMetadataFields.set(template, mapOf(Field.KEY to "Am", Field.CAPO to "2", Field.TEMPO to "96", Field.TIME to "3/4")),
        )
    }

    @Test
    fun `an empty line says nothing about how the song is played`() {
        val metadata = ChordProParser.parseMetadata("{key: }\n{capo: }\n{tempo: }\n{time: }")

        listOf(Field.KEY, Field.CAPO, Field.TEMPO, Field.TIME).forEach { assertEquals(null, ChordProMetadataFields.valueOf(metadata, it)) }
        assertEquals("96", ChordProMetadataFields.valueOf(ChordProParser.parseMetadata("{tempo: 96}\n{tempo: }"), Field.TEMPO))
    }

    @Test
    fun `declare adds a header line only for a field the song has no line of`() {
        val text = "{title: Song}\n{capo: 2}\n\n[G]Hello\n"
        val declared = ChordProMetadataFields.declare(text, mapOf(Field.KEY to "", Field.CAPO to "0", Field.TEMPO to "120"))
        assertEquals("{title: Song}\n{key: }\n{capo: 2}\n{tempo: 120}\n\n[G]Hello\n", declared)
    }

    @Test
    fun `declare leaves the values written for an instrument to its players`() {
        val text = "{title: Song}\n{capo-guitar: 5}\n{tempo-guitar: 80}\n{key-guitar: C}\n\n[G]Hello\n"
        val declared = ChordProMetadataFields.declare(text, mapOf(Field.KEY to "", Field.CAPO to "0", Field.TEMPO to "120"))
        listOf(declared, ChordProPrettifier.prettify(declared)).forEach {
            val metadata = ChordProParser.parseMetadata(ChordProConditionals.resolved(it, listOf("guitar")))
            assertEquals(listOf("C", "5", "80"), listOf(metadata.key, metadata.capo?.toString(), metadata.tempo), it)
        }
    }

    @Test
    fun `declare leaves a field the body changes or an empty line declares alone`() {
        val text = "{title: Song}\n{key: }\n\n[G]Hello\n{tempo: 90}\n[C]World\n"
        assertEquals(text, ChordProMetadataFields.declare(text, mapOf(Field.KEY to "C", Field.TEMPO to "120")))
    }

    @Test
    fun `mapTempoChanges rewrites the changes in the body only - in their own spelling`() {
        assertEquals(
            "{title: S}\n{tempo: 120}\n[C]a\n{tempo: 55}\n[G]b\n",
            ChordProMetadataFields.mapTempoChanges("{title: S}\n{tempo: 120}\n[C]a\n{tempo: 60}\n[G]b\n") { "55" },
        )
        assertEquals(
            "{title: S}\n{tempo: 120}\n[C]a\n{meta: tempo 55}\n[G]b\n",
            ChordProMetadataFields.mapTempoChanges("{title: S}\n{tempo: 120}\n[C]a\n{meta: tempo 60}\n[G]b\n") { "55" },
        )
    }

    @Test
    fun `mapTempoChanges returns a text it changes nothing in as it is`() {
        val text = "{title: S}\n{tempo: 120}\n[C]a\n{tempo: 60}\n[G]b\n"
        assertSame(text, ChordProMetadataFields.mapTempoChanges(text) { null })
        val headerOnly = "{title: S}\n{tempo: 120}\n[C]a\n"
        assertSame(headerOnly, ChordProMetadataFields.mapTempoChanges(headerOnly) { "55" })
    }

    @Test
    fun `declare leaves a key written over several lines alone`() {
        val text = "{title: T}\n{key: \\\n    G}\n[G]La"

        assertSame(text, ChordProMetadataFields.declare(text, mapOf(Field.KEY to "")))
    }

    @Test
    fun `a tempo change written over several lines is mapped`() {
        val text = "{title: T}\n{tempo: 90}\n[G]La\n{tempo: \\\n    120}\n[G]La"

        assertEquals("{title: T}\n{tempo: 90}\n[G]La\n{tempo: 60}\n[G]La", ChordProMetadataFields.mapTempoChanges(text) { if (it == "120") "60" else null })
        assertSame(text, ChordProMetadataFields.mapTempoChanges(text) { null })
    }

    @Test
    fun `the key after a title written over several lines is the header’s`() {
        val title = "{title: A very \\\n    long title}"

        assertEquals("$title\n{key: }\n[G]La\n{key: D}\n[D]La", ChordProMetadataFields.set("$title\n{key: G}\n[G]La\n{key: D}\n[D]La", mapOf(Field.KEY to null)))
    }

    @Test
    fun `a line a comment above goes on in is no field and nothing is written between the two`() {
        val text = "# my note \\\n{key: Bm}\n[G]La"

        assertEquals("{title: New}\n$text", ChordProMetadataFields.set(text, mapOf(Field.TITLE to "New")))
        assertEquals("{key: C}\n$text", ChordProMetadataFields.set(text, mapOf(Field.KEY to "C")))
        assertSame(text, ChordProMetadataFields.set(text, mapOf(Field.KEY to null)))
    }
}
