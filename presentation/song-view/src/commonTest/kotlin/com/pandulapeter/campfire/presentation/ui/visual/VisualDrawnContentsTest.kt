/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent
import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.language.textDirection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VisualDrawnContentsTest {

    @Test
    fun `a part holding one item and nothing else is that item and one holding words or a recall is none`() {
        val blocks = ChordProSongBlocks.blocksOf(
            "{start_of_tab}\ne|--0--|\n{end_of_tab}\n\n{start_of_verse}\nWords\n{image: src=\"a.png\"}\n{end_of_verse}\n\n{chorus}\n",
        )
        assertEquals(SongBlockContent.Kind.TAB, onlyItemOf(blocks[0])?.kind)
        assertNull(onlyItemOf(blocks[1]))
        assertNull(onlyItemOf(blocks[2]))
    }

    @Test
    fun `a tab is drawn from its own lines under the song’s title`() {
        val text = "{title: Song}\n\n{start_of_tab}\ne|--0--|\n{end_of_tab}\n"
        assertEquals("{title: Song}\n{start_of_tab}\ne|--0--|\n{end_of_tab}", textsOf(text, selectors = null).single())
    }

    @Test
    fun `a tune of an abc block is drawn inside its block’s start and end lines`() {
        val text = "{start_of_abc-piano}\nX:1\nK:G\n{end_of_abc}\n"
        assertEquals("{start_of_abc-piano}\nX:1\nK:G\n{end_of_abc}", textsOf(text, selectors = null, title = null).single())
    }

    @Test
    fun `the strokes drawn on a tab and on a tune are drawn on them`() {
        val stroke = "{x_campfire_mark: tool=\"pen\" color=\"red\" note=\"0\" path=\"0 0\"}"
        val tab = "$stroke\n{start_of_tab}\ne|--0--|\n{end_of_tab}"
        val tune = "$stroke\n{start_of_abc}\nX:1\nK:G\n{end_of_abc}"
        assertEquals(listOf(tab, tune), textsOf("$tab\n\n$tune\n", selectors = null, title = null).toList())
        assertEquals(listOf(tab), textsOf("{start_of_verse}\nWords\n$tab\n{end_of_verse}\n", selectors = null, title = null).toList())
    }

    @Test
    fun `a tab and a tune of a song read from the right are drawn from the right`() {
        val text = "{start_of_tab}\ne|--0--|\n{end_of_tab}\n\n{start_of_abc}\nX:1\nK:G\n{end_of_abc}\n"
        val blocks = ChordProSongBlocks.blocksOf(text)
        listOf(true, false).forEach { isRightToLeft ->
            val drawn = visualDrawnContentsOf(text, blocks, title = "Song", selectors = null, isRightToLeft = isRightToLeft)
            val directions = blocks.flatMap { it.contents }.filterIsInstance<SongBlockContent.Other>().mapNotNull(drawn::textOf).map { ChordProParser.parse(it).textDirection }
            assertEquals(List(2) { if (isRightToLeft) WritingDirection.RIGHT_TO_LEFT else WritingDirection.LEFT_TO_RIGHT }, directions)
        }
    }

    @Test
    fun `of tabs written for instruments one after the other only the reader’s is drawn`() {
        val text = "{start_of_tab-guitar}\ne|--0--|\n{end_of_tab}\n\n{start_of_tab-ukulele}\nA|--0--|\n{end_of_tab}\n"
        assertEquals(listOf("{start_of_tab-ukulele}\nA|--0--|\n{end_of_tab}"), textsOf(text, selectors = listOf("ukulele"), title = null))
        assertEquals(2, textsOf(text, selectors = null, title = null).size)
    }

    @Test
    fun `tabs one after the other are one item standing for every one of them`() {
        val tab = "{start_of_tab}\ne|--0--|\n{end_of_tab}\n"
        val text = "$tab\nWords\n\n{start_of_intro}\n$tab\n$tab{end_of_intro}\n"
        val blocks = ChordProSongBlocks.blocksOf(text)
        val drawn = visualDrawnContentsOf(text, blocks, title = null, selectors = null)
        assertEquals(listOf(1, 2), drawn.tabEnvironmentsOf(checkNotNull(onlyItemOf(blocks.last()))))
    }

    @Test
    fun `a tab written for another instrument is not drawn - wherever it stands`() {
        val text = "{start_of_tab-guitar}\ne|--0--|\n{end_of_tab}\n\nSome words\n\n{start_of_tab-ukulele}\nA|--0--|\n{end_of_tab}\n"
        assertEquals(1, textsOf(text, selectors = listOf("ukulele"), title = null).size)
        assertEquals(0, textsOf(text, selectors = listOf("mandolin"), title = null).size)
    }

    @Test
    fun `a tab for everybody but the reader’s instrument is not drawn`() {
        val text = "{start_of_tab-guitar!}\nA|--0--|\n{end_of_tab}\n"
        assertEquals(emptyList(), textsOf(text, selectors = listOf("guitar"), title = null))
    }

    @Test
    fun `a picture is drawn from its line and LilyPond is not drawn`() {
        val text = "{start_of_verse}\nWords\n{image: src=\"cover.png\"}\n{end_of_verse}\n\n{start_of_ly}\n\\relative { c' }\n{end_of_ly}\n"
        assertEquals(listOf("{image: src=\"cover.png\"}"), textsOf(text, selectors = null, title = null))
    }

    @Test
    fun `an SVG block is drawn where it stands and shown as written where nothing of it is`() {
        fun svg(options: String, inside: String) = "{start_of_svg$options}\n<svg width=\"5\" height=\"5\">$inside</svg>\n{end_of_svg}"
        val drawn = svg("", "<path d=\"M0 0h1\"/>")
        val others = listOf(svg(": id=a", "<path d=\"M0 0h1\"/>"), svg("", "<filter/>"))

        assertEquals(listOf(drawn), textsOf("$drawn\n", selectors = null, title = null))
        others.forEach { block ->
            val blocks = ChordProSongBlocks.blocksOf("$block\n")
            val contents = visualDrawnContentsOf("$block\n", blocks, title = null, selectors = null)
            val content = blocks.flatMap { it.contents }.filterIsInstance<SongBlockContent.Other>().single()
            assertNull(contents.textOf(content), block)
            assertTrue(contents.writtenOf(content).orEmpty().isNotEmpty(), block)
        }
    }

    @Test
    fun `an image naming a drawing by its id is drawn with it`() {
        val text = "{start_of_verse}\nWords\n{image: id=a}\n{end_of_verse}\n\n{start_of_svg: id=a scale=2}\n<svg width=\"5\" height=\"5\"><path d=\"M0 0h1\"/></svg>\n{end_of_svg}\n"
        val image = ChordProParser.parse(textsOf(text, selectors = null, title = null).single()).blocks.filterIsInstance<ChordProBlock.Image>().single()
        assertEquals(5f, image.svg?.picture?.width)
        assertEquals(2.0, image.scale)
    }

    @Test
    fun `a grid among the words is not drawn`() {
        val text = "{start_of_verse}\n{start_of_grid}\n| G . |\n{end_of_grid}\nWords\n{end_of_verse}\n"
        val blocks = ChordProSongBlocks.blocksOf(text)
        val grid = blocks.flatMap { it.contents }.filterIsInstance<SongBlockContent.Other>().single()
        assertNull(visualDrawnContentsOf(text, blocks, title = null, selectors = null).textOf(grid))
    }

    private fun textsOf(text: String, selectors: List<String>?, title: String? = "Song"): List<String> {
        val blocks = ChordProSongBlocks.blocksOf(text)
        val drawn = visualDrawnContentsOf(text, blocks, title, selectors)
        return blocks.flatMap { it.contents }.filterIsInstance<SongBlockContent.Other>().mapNotNull(drawn::textOf)
    }
}
