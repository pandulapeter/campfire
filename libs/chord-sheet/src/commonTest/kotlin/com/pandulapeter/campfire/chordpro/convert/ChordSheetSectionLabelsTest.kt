/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChordSheetSectionLabelsTest {

    @Test
    fun `a heading gives its label and the section it opens`() {
        fun read(line: String) = ChordSheetSectionLabels.headingOf(line, startsParagraph = true)?.let { it.label to it.type }

        assertEquals("Verse 1" to "verse", read("Verse 1:"))
        assertEquals("Chorus" to "chorus", read("[Chorus]"))
        assertEquals("Intro" to null, read("Intro:"))
        assertNull(read("Down by the river"))
    }

    @Test
    fun `a word as likely sung is a heading only where it starts a paragraph`() {
        assertEquals("Tag", ChordSheetSectionLabels.headingOf("Tag", startsParagraph = true)?.label)
        assertNull(ChordSheetSectionLabels.headingOf("Tag", startsParagraph = false))
    }
}
