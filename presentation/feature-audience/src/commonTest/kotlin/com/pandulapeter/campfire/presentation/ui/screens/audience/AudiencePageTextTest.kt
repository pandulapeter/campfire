/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.audience

import com.pandulapeter.campfire.presentation.ui.audience.AudienceFrame
import com.pandulapeter.campfire.presentation.ui.audience.AudienceMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class AudiencePageTextTest {

    @Test
    fun `a page with nothing to sing shows the song instead of a section’s name`() {
        val text = audiencePageTextOf(frame(AudienceFrame.Section(heading = "Intro")))
        assertEquals(true, text?.isTitleCard)
        assertEquals(listOf("Song", "Artist"), text?.sections?.single()?.lines?.map { it.text })
    }

    @Test
    fun `the name of a part with no words stays between those that have some`() {
        val text = audiencePageTextOf(frame(verse("Words"), AudienceFrame.Section(heading = "Solo"), verse("More")))
        assertEquals(listOf("Verse", "Solo", "Verse"), text?.sections?.map { it.heading?.text })
        assertEquals(false, text?.isTitleCard)
    }

    @Test
    fun `a page with nothing on it at all is a black screen`() = assertNull(audiencePageTextOf(AudienceFrame(mode = AudienceMode.LYRICS, title = "", accentColor = 0)))

    @Test
    fun `an empty heading takes no room`() = assertTrue(audiencePageTextOf(frame(verse("Words").copy(heading = "")))?.sections?.single()?.heading == null)

    private fun verse(line: String) = AudienceFrame.Section(heading = "Verse", lines = listOf(AudienceFrame.Line(text = line)))

    private fun frame(vararg sections: AudienceFrame.Section) =
        AudienceFrame(mode = AudienceMode.LYRICS, title = "Song", artist = "Artist", accentColor = 0, sections = sections.toList())
}
