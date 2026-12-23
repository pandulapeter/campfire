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
import com.pandulapeter.campfire.chordpro.model.CommentPlacement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ChordProSvgPicturesTest {

    private fun blocksOf(text: String) = ChordProSvgPictures.withNotices(ChordProParser.parse(text), NOTICE).blocks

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
    fun `a song without pictures is left as it is`() {
        val song = ChordProParser.parse("{start_of_abc}\nX:1\nK:C\nCDEF|\n{end_of_abc}")

        assertSame(song, ChordProSvgPictures.withNotices(song, NOTICE))
    }

    private companion object {
        const val NOTICE = "not shown"
        const val SVG = "<svg width=\"10\">\n  <rect/>\n</svg>"
    }
}
