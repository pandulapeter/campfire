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
import com.pandulapeter.campfire.chordpro.ChordProSerializer
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class ChordProTagsTest {

    @Test
    fun `tags are read from the tag directive and from its meta spelling`() {
        val metadata = ChordProParser.parseMetadata("{title: T}\n{tag: campfire}\n{meta: tag Needs study}")

        assertEquals(listOf("campfire", "Needs study"), metadata.tags)
    }

    @Test
    fun `the value of a tag directive is taken whole`() {
        val metadata = ChordProParser.parseMetadata("{tag: slow, but not too slow}")

        assertEquals(listOf("slow, but not too slow"), metadata.tags)
    }

    @Test
    fun `a tag repeated in another spelling is read once`() {
        val metadata = ChordProParser.parseMetadata("{tag: Campfire}\n{tag: campfire}")

        assertEquals(listOf("Campfire"), metadata.tags)
    }

    @Test
    fun `tags do not end up among the custom metadata`() {
        val metadata = ChordProParser.parseMetadata("{tag: campfire}\n{meta: tuning DADGAD}")

        assertEquals(mapOf("tuning" to listOf("DADGAD")), metadata.custom)
    }

    @Test
    fun `serializing writes every tag as its own directive`() {
        val song = ChordProParser.parse("{title: T}\n{meta: tag slow}\n{tag: campfire}")

        assertEquals("{title: T}\n{tag: slow}\n{tag: campfire}", ChordProSerializer.serialize(song))
    }

    @Test
    fun `a new tag is written after the last one the song already has`() {
        val text = "{title: T}\n{tag: slow}\n{artist: A}\n\nThe first line"

        assertEquals("{title: T}\n{tag: slow}\n{tag: campfire}\n{artist: A}\n\nThe first line", ChordProTags.addTag(text, "campfire"))
    }

    @Test
    fun `the first tag of a song is written after its metadata`() {
        val text = "{title: T}\n{artist: A}\n\n{start_of_verse}\nThe first line\n{end_of_verse}"

        assertEquals(
            "{title: T}\n{artist: A}\n{tag: campfire}\n\n{start_of_verse}\nThe first line\n{end_of_verse}",
            ChordProTags.addTag(text, "campfire"),
        )
    }

    @Test
    fun `a song that opens with its lyrics gets the tag above them`() {
        assertEquals("{tag: campfire}\nThe first line", ChordProTags.addTag("The first line", "campfire"))
    }

    @Test
    fun `a comment heading is not metadata to write a tag after`() {
        val text = "{title: T}\n{comment: Intro}\nThe first line"

        assertEquals("{title: T}\n{tag: campfire}\n{comment: Intro}\nThe first line", ChordProTags.addTag(text, "campfire"))
    }

    @Test
    fun `a tag the song already carries is not written twice`() {
        val text = "{tag: Campfire}\nThe first line"

        assertEquals(text, ChordProTags.addTag(text, "  campfire  "))
    }

    @Test
    fun `a blank tag is not written`() {
        val text = "{title: T}\nThe first line"

        assertEquals(text, ChordProTags.addTag(text, "   "))
    }

    @Test
    fun `removing a tag takes its whole line with it`() {
        val text = "{title: T}\n{tag: slow}\n{tag: campfire}\nThe first line"

        assertEquals("{title: T}\n{tag: campfire}\nThe first line", ChordProTags.removeTag(text, "SLOW"))
    }

    @Test
    fun `removing a tag finds it in either spelling`() {
        val text = "{meta: tag slow}\n{tag: campfire}\nThe first line"

        assertEquals("{tag: campfire}\nThe first line", ChordProTags.removeTag(text, "slow"))
        assertEquals("[C]a", ChordProTags.removeTag("{tag Needs study}\n[C]a", "needs study"))
    }

    @Test
    fun `the lyrics are left alone by both edits`() {
        val text = "{title: T}\n\n[Am]The first [C]line\n  indented, with {braces} in it"

        assertEquals(text, ChordProTags.removeTag(ChordProTags.addTag(text, "campfire"), "campfire"))
    }

    @Test
    fun `a new tag is written with the line endings of the file and keeps its trailing line break`() {
        assertEquals("{title: A}\r\n{tag: x}\r\nla\r\n", ChordProTags.addTag("{title: A}\r\nla\r\n", "x"))
    }

    @Test
    fun `removing a tag keeps the line endings of the file`() {
        assertEquals("{title: A}\r\nla\r\n", ChordProTags.removeTag("{title: A}\r\n{tag: x}\r\nla\r\n", "x"))
    }

    @Test
    fun `a new tag is written with a CR-only file’s line endings`() {
        assertEquals("{title: A}\r{tag: Demo}\r[C]la\r", ChordProTags.addTag("{title: A}\r[C]la\r", "Demo"))
    }

    @Test
    fun `removing a tag keeps a CR-only file’s line endings`() {
        assertEquals("{title: A}\r[C]la\r", ChordProTags.removeTag("{title: A}\r{tag: Demo}\r[C]la\r", "Demo"))
    }

    @Test
    fun `a file without a trailing line break does not gain one`() {
        assertEquals("{title: A}\n{tag: x}\nla", ChordProTags.addTag("{title: A}\nla", "x"))
    }

    @Test
    fun `a line break inside a tag becomes a space`() {
        listOf("Christmas\rCarols", "Christmas\r\nCarols", "Christmas\nCarols").forEach { tag ->
            val text = ChordProTags.addTag("{title: X}\n", tag)
            val song = ChordProParser.parse(text)

            assertEquals("{title: X}\n{tag: Christmas Carols}\n", text)
            assertEquals(listOf("Christmas Carols"), song.metadata.tags)
            assertEquals(emptyList(), song.blocks)
        }
    }

    @Test
    fun `a tag cannot write a second directive`() {
        val song = ChordProParser.parse(ChordProTags.addTag("{title: X}\n", "x}\r{title: Hijacked}"))

        assertEquals("X", song.metadata.title)
    }

    @Test
    fun `a tag added with a line break is removed with the same value`() {
        val text = "{title: T}\n\nThe first line\n"

        assertEquals(text, ChordProTags.removeTag(ChordProTags.addTag(text, "a\rb"), "a\rb"))
    }

    @Test
    fun `a tag is not added again in another normalization form`() {
        assertEquals("{tag: Cafe\u0301}", ChordProTags.addTag("{tag: Cafe\u0301}", "Caf\u00e9", fold))
        assertEquals("{tag: Cafe\u0301}\n{tag: Caf\u00e9}", ChordProTags.addTag("{tag: Cafe\u0301}", "Caf\u00e9"))
    }

    @Test
    fun `removing a tag removes it in every normalization form`() {
        assertEquals("[C]a", ChordProTags.removeTag("{tag: Cafe\u0301}\n{tag: Caf\u00e9}\n[C]a", "Caf\u00e9", fold))
    }

    /** A stand-in for the Unicode normalization the app passes, which this module does not have. */
    private val fold = { value: String -> value.replace("e\u0301", "\u00e9") }

    @Test
    fun `a tag the file carries past the cap is not written again`() {
        val text = "{title: T}\n" + (0..ChordProMetadata.MAX_TAGS).joinToString("\n") { "{tag: t$it}" }

        assertEquals(text, ChordProTags.addTag(text, "t${ChordProMetadata.MAX_TAGS}"))
    }

    @Test
    fun `a tag written over several lines is not added again`() {
        val text = "{title: T}\n{tag: Needs\\\n    study}\n{tag: Slow \\\n    song}\n[C]Line"

        assertSame(text, ChordProTags.addTag(text, "Slow song"))
    }

    @Test
    fun `a tag written over several lines is removed`() {
        val text = "{title: T}\n{tag: Slow \\\n    song}\n[C]Line"

        assertEquals("{title: T}\n[C]Line", ChordProTags.removeTag(text, "Slow song"))
        assertSame(text, ChordProTags.removeTag(text, "Campfire"))
    }

    @Test
    fun `a tag goes after a title written over several lines`() {
        val title = "{title: A very \\\n    long title}"

        assertEquals("$title\n{tag: Slow}\n\n[C]Line", ChordProTags.addTag("$title\n\n[C]Line", "Slow"))
    }

    @Test
    fun `a tag a comment above goes on in is no tag of the song`() {
        val text = "# my note \\\n{tag: Slow}\n[C]Line"

        assertSame(text, ChordProTags.removeTag(text, "Slow"))
        assertEquals("{tag: Slow}\n$text", ChordProTags.addTag(text, "Slow"))
    }
}
