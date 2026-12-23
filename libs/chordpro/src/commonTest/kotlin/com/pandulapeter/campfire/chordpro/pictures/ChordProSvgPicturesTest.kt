/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.pictures

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.model.CommentPlacement
import com.pandulapeter.campfire.chordpro.model.ImageAlignment
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ChordProSvgPicturesTest {

    private fun blocksOf(text: String) = ChordProSvgPictures.placed(ChordProParser.parse(text), NOTICE).blocks

    private fun ChordProBlock.words() = (this as ChordProBlock.Section).lines.filterIsInstance<ChordProLine.Lyrics>().map { it.text }

    @Test
    fun `a picture with an id leaves nothing where it is written`() {
        listOf(
            "{start_of_svg}\nid=fermata\n$SVG\n{end_of_svg}",
            "{start_of_svg}\nscale=2 id=\"fermata\"\n$SVG\n{end_of_svg}",
            "{start_of_svg id=\"fermata\"}\n$SVG\n{end_of_svg}",
            "{start_of_svg: id=fermata}\n$SVG\n{end_of_svg}",
        ).forEach { picture ->
            assertEquals(listOf(listOf("Nine months")), blocksOf("Nine months\n\n$picture").map { it.words() }, picture)
        }
    }

    @Test
    fun `an id of the svg element is not the id of the picture`() {
        val notice = blocksOf("{start_of_svg}\n<svg\n  id=\"svg2\"\n  width=\"5\">\n</svg>\n{end_of_svg}").single() as ChordProBlock.Comment

        assertEquals(NOTICE, notice.text)
        assertEquals(CommentPlacement.BETWEEN_SECTIONS, notice.placement)
    }

    @Test
    fun `a picture inside a verse is noted where it stands and the verse goes on after it`() {
        val blocks = blocksOf("{start_of_verse}\nfirst\n{start_of_svg}\n$SVG\n{end_of_svg}\nsecond\n{end_of_verse}")

        assertEquals(3, blocks.size)
        assertEquals(listOf("first"), blocks[0].words())
        assertEquals(CommentPlacement.IN_SECTION, (blocks[1] as ChordProBlock.Comment).placement)
        assertEquals(listOf("second"), blocks[2].words())
        assertFalse((blocks[0] as ChordProBlock.Section).isContinuation)
        assertTrue((blocks[2] as ChordProBlock.Section).isContinuation)
    }

    @Test
    fun `a named picture inside a verse does not cut it`() {
        val blocks = blocksOf("{start_of_verse}\nfirst\n{start_of_svg}\nid=a\n$SVG\n{end_of_svg}\nsecond\n{end_of_verse}")

        assertEquals(listOf("first", "second"), blocks.single().words())
    }

    @Test
    fun `a recalled chorus is told of its pictures too`() {
        val recall = blocksOf("{start_of_chorus}\nla\n{start_of_svg}\n$SVG\n{end_of_svg}\n{end_of_chorus}\n\n{chorus}").last() as ChordProBlock.ChorusRecall

        assertEquals(listOf(NOTICE), recall.blocks.filterIsInstance<ChordProBlock.Comment>().map { it.text })
    }

    @Test
    fun `a picture that can be drawn stands where it is written with the options of its block`() {
        val blocks = blocksOf("{start_of_verse}\nfirst\n{start_of_svg: align=left}\nscale=2 align=right\n$DRAWN\n{end_of_svg}\nsecond\n{end_of_verse}")

        val image = blocks[1] as ChordProBlock.Image
        assertEquals(2.0 to ImageAlignment.LEFT, image.scale to image.alignment)
        assertEquals(10f, image.svg?.picture?.width)
        assertTrue((blocks[2] as ChordProBlock.Section).isContinuation)
    }

    @Test
    fun `an image draws the block it names wherever that is written`() {
        val image = blocksOf("{image: id=a scale=3}\n\n{start_of_svg}\nid=a scale=2 align=right\n$DRAWN\n{end_of_svg}").single() as ChordProBlock.Image
        assertEquals(3.0 to ImageAlignment.RIGHT, image.scale to image.alignment)
        assertEquals("", image.src)

        val notice = blocksOf("{image: id=a}\n\n{start_of_svg: id=a}\n$SVG\n{end_of_svg}").single() as ChordProBlock.Comment
        assertEquals(NOTICE, notice.text)
    }

    @Test
    fun `a song keeps no more drawings than a page shows however many it writes`() {
        fun large(width: Int) = "<svg width=\"$width\" height=\"9\"><defs><g id=\"a\">${"<path d=\"M0 0h1\"/>".repeat(60)}</g></defs>${"<use href=\"#a\"/>".repeat(60)}</svg>"
        fun ChordProSong.drawings() = blocks.flatMap { block ->
            when (block) {
                is ChordProBlock.Image -> listOfNotNull(block.svg)
                is ChordProBlock.Section -> block.lines.filterIsInstance<ChordProLine.Lyrics>().flatMap { line -> line.pictures.mapNotNull { it.svg } }
                else -> emptyList()
            }
        }
        val standing = (1..40).joinToString("\n") { "{start_of_svg}\n${large(it)}\n{end_of_svg}\n" }
        val named = (1..40).joinToString("\n") { "la <img id=a$it/>\n\n{start_of_svg: id=a$it}\n${large(it)}\n{end_of_svg}\n" }
        listOf(standing, named, "$standing\n$named").forEach { text ->
            val drawings = ChordProSvgPictures.placed(ChordProParser.parse(text), NOTICE).drawings().distinct()
            assertTrue(drawings.size in 2..10, "${drawings.size} drawings are kept.")
        }
        val repeated = ChordProSvgPictures.placed(ChordProParser.parse("{start_of_svg}\n${large(1)}\n{end_of_svg}\n\n".repeat(40)), NOTICE).drawings()
        assertEquals(40, repeated.size)
        repeated.forEach { assertSame(repeated.first(), it) }
    }

    @Test
    fun `a song without pictures is left as it is`() {
        val song = ChordProParser.parse("{start_of_abc}\nX:1\nK:C\nCDEF|\n{end_of_abc}")

        assertSame(song, ChordProSvgPictures.placed(song, NOTICE))
    }

    private companion object {
        const val NOTICE = "not shown"

        /** A picture with nothing to draw, which is not one that can be shown. */
        const val SVG = "<svg width=\"10\">\n  <rect/>\n</svg>"
        const val DRAWN = "<svg width=\"10\" height=\"5\">\n  <path d=\"M0 0h1\"/>\n</svg>"
    }
}
