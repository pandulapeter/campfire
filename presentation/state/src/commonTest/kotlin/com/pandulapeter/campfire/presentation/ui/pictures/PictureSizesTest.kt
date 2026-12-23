/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.pictures

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.InlinePicture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class PictureSizesTest {

    @Test
    fun `each picture among the words is told its size and one that cannot be drawn is left out`() {
        val song = ChordProParser.parse(
            "{soc}\none <img src=a.png/><img src=gone.png/><img src=unread.png/><img id=sign/><img id=bad/><img id=none/>two\n{eoc}\n\n{chorus}\n\n" +
                "{start_of_svg: id=sign}\n<svg width=\"5\" height=\"6\"><path d=\"M0 0h1\"/></svg>\n{end_of_svg}\n{start_of_svg: id=bad}\n<svg><filter/></svg>\n{end_of_svg}",
        )

        val sized = song.withPictureSizes(mapOf("a.png" to SongImageSize.Known(3, 4), "gone.png" to SongImageSize.Missing))

        val sections = listOf(sized.blocks.first(), (sized.blocks[1] as ChordProBlock.ChorusRecall).blocks.first()).map { it as ChordProBlock.Section }
        sections.forEach { section ->
            val pictures = section.lines.filterIsInstance<ChordProLine.Lyrics>().single().pictures
            assertEquals(listOf(InlinePicture.Size(3f, 4f), InlinePicture.Size(5f, 6f)), pictures.map { it.size })
        }
    }

    @Test
    fun `a song with no picture among its words is the same one`() {
        val song = ChordProParser.parse("one [C]two\n\n{image: src=a.png}")
        assertSame(song, song.withPictureSizes(mapOf("a.png" to SongImageSize.Known(3, 4))))
    }

    @Test
    fun `the pictures of a text are found in a tag alone`() {
        assertEquals(setOf("a.png"), imageNamesOf("one <IMG src=a.png>two"))
    }
}
