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
import kotlin.test.assertTrue

/** What a song's other lines say of a heading's word that is also sung. */
class ChordSheetSungHeadingsTest {

    private fun read(vararg texts: String): ChordSheetSungHeadings {
        val lines = ChordSheet.ofPlainText(texts.joinToString("\n")).pages.single().lines.mapIndexed { index, line ->
            Rendered(texts[index], DoubleArray(texts[index].length) { it.toDouble() }, line)
        }
        return ChordSheetSungHeadings(lines, LineFeatures.of(lines))
    }

    @Test
    fun `a word also sung is a heading where it stands as two sure headings do`() {
        val sure = arrayOf("Verse 1", "The river runs", "", "Chorus", "Sing it out", "")
        assertEquals(true, read(*sure, "Tag", "Sing it low").isHeading(6))
        // Not in another case, with a line over it, with none under it, or beside one sure heading alone.
        assertEquals(false, read(*sure, "TAG", "Sing it low").isHeading(6))
        assertEquals(false, read(*sure, "And sing", "Tag", "Sing it low").isHeading(7))
        assertEquals(false, read(*sure, "Tag", "", "Sing it low").isHeading(6))
        assertEquals(false, read("Verse 1", "The river runs", "", "Tag", "Sing it low").isHeading(3))
    }

    private fun convert(text: String) = ChordSheetConverter.convert(ChordSheet.ofPlainText(text)).single()

    @Test
    fun `a word also sung heads the lyric right under it beside two sure headings written so`() {
        val song = convert("Verse 1\nThe river runs\n\nChorus\nSing it out\n\nTag\nSing it low")

        assertTrue("{comment: Tag}\nSing it low" in song, song)
    }
}
