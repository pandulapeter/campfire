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
import com.pandulapeter.campfire.chordpro.ChordProSummaryCache
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ImageLength
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ChordProImagesTest {

    @Test
    fun `every drawn image’s file is referenced`() {
        assertEquals(setOf("a.png", "b c.png"), ChordProImages.referencedSources("{image: src=a.png}\n[C]La\n{image: \"b c.png\" width=20}"))
    }

    @Test
    fun `files the song does not draw are referenced too`() {
        val text = """
            {image: id=logo src=logo.png}
            {image-piano: src=piano.png}
            {image-guitar!: src=negated.png}
            # {image: src=commented.png}
            #{image: src=tight.png}
              ## {image: src=deep.png}
            {start_of_abc}
            {image: src=abc.png}
            # {image: src=abc-comment.png}
            {end_of_abc}
            {start_of_ly}
            {image lily.png}
            {end_of_ly}
            {image: id=nothing}
        """.trimIndent()

        assertEquals(
            setOf("logo.png", "piano.png", "negated.png", "commented.png", "tight.png", "deep.png", "abc.png", "abc-comment.png", "lily.png"),
            ChordProImages.referencedSources(text),
        )
    }

    @Test
    fun `a file name with an escaped quote is referenced as drawn and as written up to the quote`() {
        val text = "{image: src=\"a\\\"b.png\"}\n{image: src='c.png'}\n{image: src=\"d\\\\e.png\"}"

        assertEquals(setOf("a\"b.png", "a\\", "c.png", "d\\e.png", "d\\\\e.png"), ChordProImages.referencedSources(text))
        assertEquals("{image: src='c.png'}\n{image: src=\"d\\\\e.png\"}", ChordProImages.withoutImage(text, "a\"b.png"))
        assertEquals("{image: src='c.png'}\n{image: src=\"d\\\\e.png\"}", ChordProImages.withoutImage(text, "a\\"))
        assertEquals(setOf("a\\", "c.png", "d\\\\e.png"), ChordProImages.writtenSources(text))
        assertEquals(setOf("art\\chart.png"), ChordProImages.writtenSources("{image: src=\"art\\chart.png\"}"))
    }

    @Test
    fun `the pictures an import looks for are those of the tags too`() {
        val text = "{image: a.png}\n[C]La <img src=\"b.png\"> la <img src=c.png>\n# <img src=\"d.png\">"

        assertEquals(setOf("a.png", "b.png", "c.png", "d.png"), ChordProImages.writtenSources(text))
    }

    @Test
    fun `an empty file name and lines that are no image directive are not referenced`() {
        val text = "{image: src=}\n{image: src=\"\"}\n{image}\n{comment: {image: src=a.png}}\n[C]{image: src=b.png}\n{title: src=c.png}\n# src=d.png"

        assertTrue(ChordProImages.referencedSources(text).isEmpty())
    }

    @Test
    fun `a rewrite changes only the file name`() {
        val text = "{title: T}\n{image: width=50% src=old.png title=\"A picture\" center}\n[C]La"

        assertEquals(
            "{title: T}\n{image: width=50% src=new.png title=\"A picture\" center}\n[C]La",
            ChordProImages.withSourcesRewritten(text) { if (it == "old.png") "new.png" else null },
        )
    }

    @Test
    fun `a rewrite keeps the file’s line breaks and its missing last one`() {
        val text = "{title: T}\r\n{image:src='old file.png'}\r\n[C]La"

        assertEquals("{title: T}\r\n{image:src=new.png}\r\n[C]La", ChordProImages.withSourcesRewritten(text) { "new.png" })
    }

    @Test
    fun `a rewrite quotes a new value only where it needs quotes`() {
        assertEquals("{image: src=\"a b.png\"}\n", ChordProImages.withSourcesRewritten("{image: src=a.png}\n") { "a b.png" })
        assertEquals("{image: src='say \"hi\".png'}", ChordProImages.withSourcesRewritten("{image: src=a.png}") { "say \"hi\".png" })
        assertEquals("{image: \"x=y.png\" center}", ChordProImages.withSourcesRewritten("{image: a.png center}") { "x=y.png" })
    }

    @Test
    fun `a rewrite keeps the short form short`() {
        assertEquals("{image: b.png width=10}", ChordProImages.withSourcesRewritten("{image: \"a.png\" width=10}") { "b.png" })
    }

    @Test
    fun `a rewrite reaches every line referencedSources reads`() {
        val text = "# {image: src=a.png}\n{image-piano: src=a.png}\n{image: id=x src=a.png}\n{start_of_abc}\n{image: src=a.png}\n{end_of_abc}"
        val rewritten = ChordProImages.withSourcesRewritten(text) { "b.png" }

        assertEquals(text.replace("a.png", "b.png"), rewritten)
        assertEquals(setOf("b.png"), ChordProImages.referencedSources(rewritten))
    }

    @Test
    fun `a rewrite that changes nothing returns the text itself`() {
        val text = "{image: src=a.png}\n\r\n"

        assertSame(text, ChordProImages.withSourcesRewritten(text) { null })
        assertSame(text, ChordProImages.withSourcesRewritten(text) { it })
        assertSame(text, ChordProImages.withSourcesRewritten(text) { "a\nb.png" })
    }

    @Test
    fun `a rewrite leaves an unterminated quote’s directive readable`() {
        val rewritten = ChordProImages.withSourcesRewritten("{image: src=\"old png}") { "new.png" }

        assertEquals(setOf("new.png"), ChordProImages.referencedSources(rewritten))
    }

    @Test
    fun `the inserted directive draws its file`() {
        listOf("a.png", "my picture.jpg", "it's.png", "x=y.png").forEach { src ->
            val image = ChordProParser.parse(ChordProImages.directive(src)).blocks.single() as ChordProBlock.Image

            assertEquals(src, image.src)
        }
        assertEquals("{image: src=a.png}", ChordProImages.directive("a.png"))
    }

    @Test
    fun `a removed image takes every line naming it and nothing else`() {
        val text = "{title: T}\r\n{image: src=a.png width=20}\r\n[C]La\r\n# {image: a.png}\r\n{image: src=b.png}\r\n"

        assertEquals("{title: T}\r\n[C]La\r\n{image: src=b.png}\r\n", ChordProImages.withoutImage(text, "a.png"))
        assertEquals(text, ChordProImages.withoutImage(text, "c.png"))
    }

    @Test
    fun `the summary names the same files as referencedSources`() {
        val corpus = listOf(
            "",
            "{image: src=a.png}",
            "{title: T}\n{image: \"b c.png\" width=20}\n[C]La\n# {image: src=commented.png}",
            "{start_of_abc}\nX:1\n{image: src=abc.png}\n{image nocolon.png}\n# {image: src=hash.png}\nK:C\n{end_of_abc}",
            "{start_of_tab}\ne|---|\n{image: src=tab.png}\n{end_of_tab}\n{image-piano: src=p.png}\n{image-x!: n.png}",
            "{image: id=a src=def.png}\n{image: id=a}\n{image: id=b}\n{image: src=}\n{image}",
            "[C]Chords first\n[G]then\n{image: src=late.png}\n\t#\t{image:src='late comment.png'}",
            "{start_of_ly}\n{image: src=ly.png}\n{end_of_ly}\n{start_of_verse}\n{image: src=\"unterminated.png\n{end_of_verse}",
            "la <img src=in.png/> la <IMG src='two words.png' w=0> [C]la\n# <img src=hash.png/>\n{comment: <img src=said.png/>}\n<img src=cut\n<img src=\"open.png/>",
            "la <img \\\n  src=split.png/> la\n{start_of_tab}\n<img src=tab.png/>\n{end_of_tab}\n{start_of_svg}\n<img src=svg.png/>\n{end_of_svg}",
            "{image: src=\"a\\\"b.png\"}\n# {image: 'c\\'d.png'}\n{image: src=\"e\\\\f.png\"}",
        )
        corpus.forEach { text ->
            val expected = ChordProImages.referencedSources(text)

            assertEquals(expected, ChordProParser.summarize(text).imageSources, text)
            assertEquals(expected, ChordProSummaryCache().summaryOf(text).imageSources, text)
        }
    }

    @Test
    fun `a tag among the words is read and rewritten and taken out alone`() {
        val text = "One <img src=a.png w=0/>two [C]<img src=\"b c.png\"/>three\r\n<img src=a.png/>\r\nla <img \\\r\n  src=a.png/>end\r\n"

        assertEquals(setOf("a.png", "b c.png"), ChordProImages.referencedSources(text))
        assertEquals(
            "One <img src=\"x y/\" w=0/>two [C]<img src=\"b c.png\"/>three\r\n<img src=\"x y/\"/>\r\nla <img src=\"x y/\"/>end\r\n",
            ChordProImages.withSourcesRewritten(text) { if (it == "a.png") "x y/" else null },
        )
        assertEquals("One two [C]<img src=\"b c.png\"/>three\r\nla end\r\n", ChordProImages.withoutImage(text, "a.png"))
        assertEquals("One <img src=a.png w=0/>two [C]<img src=z.png/>three", ChordProImages.withSourcesRewritten(text.lines().first()) { if (it == "a.png") null else "z.png" })
    }

    @Test
    fun `the summary cache follows a tag typed into a line`() {
        val cache = ChordProSummaryCache()
        val texts = listOf("La la", "La <img src=a/> la", "La <img src=ab/> la", "La <img src=abc/> la", "La la", "La  la")

        texts.forEach { text -> assertEquals(ChordProImages.referencedSources(text), cache.summaryOf(text).imageSources, text) }
    }

    @Test
    fun `the summary cache follows an image typed line by line`() {
        val cache = ChordProSummaryCache()
        val texts = listOf("[C]La", "[C]La\n{image: src=a.png}", "[C]La\n# {image: src=a.png}", "[C]La\n# {image: src=ab.png}", "[C]Lab\n# {image: src=ab.png}")

        texts.forEach { text -> assertEquals(ChordProImages.referencedSources(text), cache.summaryOf(text).imageSources, text) }
    }

    @Test
    fun `a picture’s attributes are read from its line alone`() {
        assertEquals(mapOf("src" to "a b.png", "width" to "50%", "align" to "left"), ChordProImages.attributesOn("  {image: src=\"a b.png\" width=50% align=left}"))
        assertEquals(mapOf("src" to "x.png", "scale" to "2"), ChordProImages.attributesOn("{image: x.png scale=2}"))
        assertEquals(null, ChordProImages.attributesOn("{comment: x.png}"))
        assertEquals(null, ChordProImages.attributesOn("[C]Words"))
    }

    @Test
    fun `a picture’s attributes are set where they stand - added at its end - and taken out with their space`() {
        val text = "{title: Song}\n{image: src=a.png width=200 align=right}\n[C]Words\n"
        val set = ChordProImages.withAttributes(text, line = 1, changes = mapOf("width" to "50%", "scale" to null, "align" to null, "title" to "My chart"))
        assertEquals("{title: Song}\n{image: src=a.png width=50% title=\"My chart\"}\n[C]Words\n", set)
        val first = ChordProImages.withAttributes("{image: width=200 src=a.png}", line = 0, changes = mapOf("width" to null))
        assertEquals("{image: src=a.png}", first)
        assertEquals(text, ChordProImages.withAttributes(text, line = 2, changes = mapOf("width" to "50%")))
        assertEquals(listOf(50.0), ChordProParser.parse(set).blocks.filterIsInstance<ChordProBlock.Image>().map { (it.width as ImageLength.Percent).percent })
    }

    @Test
    fun `a picture replaced on its line keeps its other attributes`() {
        val text = "{image: src=a.png width=50%}\n{image: src=a.png}\n"
        assertEquals("{image: src=b.png width=50%}\n{image: src=a.png}\n", ChordProImages.withSourceOn(text, line = 0, src = "b.png"))
    }
}
