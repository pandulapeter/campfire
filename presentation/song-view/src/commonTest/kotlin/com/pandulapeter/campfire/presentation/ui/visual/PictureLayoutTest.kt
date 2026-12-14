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

import com.pandulapeter.campfire.chordpro.edit.ChordProImages
import kotlin.test.Test
import kotlin.test.assertEquals

class PictureLayoutTest {

    private fun attributes(line: String) = ChordProImages.attributesOn(line).orEmpty()

    @Test
    fun `a picture’s size is the one its width names and none for one sized by hand`() {
        assertEquals(PictureSize.AUTOMATIC, pictureSizeOf(attributes("{image: a.png}")))
        assertEquals(PictureSize.MEDIUM, pictureSizeOf(attributes("{image: src=a.png width=50%}")))
        assertEquals(null, pictureSizeOf(attributes("{image: src=a.png width=200}")))
        assertEquals(null, pictureSizeOf(attributes("{image: src=a.png scale=2}")))
    }

    @Test
    fun `a size picked writes its width alone`() {
        val text = "{image: src=a.png height=100 scale=0.5}"
        val sized = ChordProImages.withAttributes(text, 0, pictureSizeChanges(PictureSize.SMALL))
        assertEquals("{image: src=a.png width=25%}", sized)
        assertEquals(PictureSize.SMALL, pictureSizeOf(attributes(sized)))
        assertEquals("{image: src=a.png}", ChordProImages.withAttributes(sized, 0, pictureSizeChanges(PictureSize.AUTOMATIC)))
    }

    @Test
    fun `a picture’s alignment is read as the song view reads it and centre writes none`() {
        assertEquals(PictureAlignment.CENTER, pictureAlignmentOf(attributes("{image: a.png}")))
        assertEquals(PictureAlignment.RIGHT, pictureAlignmentOf(attributes("{image: a.png align=right}")))
        assertEquals(PictureAlignment.LEFT, pictureAlignmentOf(attributes("{image: a.png center=0}")))
        val left = ChordProImages.withAttributes("{image: a.png center=0}", 0, pictureAlignmentChanges(PictureAlignment.LEFT))
        assertEquals("{image: a.png align=left}", left)
        assertEquals("{image: a.png}", ChordProImages.withAttributes(left, 0, pictureAlignmentChanges(PictureAlignment.CENTER)))
    }
}
