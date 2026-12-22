/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.song.Song
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppBarLinksDecisionsTest {

    @Test
    fun `an upright phone leaves the links to the sheet and one on its side shows them`() {
        listOf(true, false).forEach { hasCover ->
            assertFalse(appBarButtons(430.dp, hasCover = hasCover, isReadOnly = false, hasKeyChip = true).areLinksShown)
            assertTrue(appBarButtons(800.dp, hasCover = hasCover, isReadOnly = false, hasKeyChip = true).areLinksShown)
        }
    }

    @Test
    fun `the links are the last to come into the bar`() = (240..900).forEach { width ->
        val buttons = appBarButtons(width.dp, hasCover = true, isReadOnly = false, hasKeyChip = true)
        if (buttons.areLinksShown) assertTrue(buttons.isCoverShown && buttons.isSetlistAssignmentsShown, "$width")
    }

    @Test
    fun `the links take what the title leaves them and the title is never cut short for more`() {
        assertEquals(700, linksMaxWidth(room = 1000, titleWidth = 300, minLinksWidth = 128))
        assertEquals(128, linksMaxWidth(room = 400, titleWidth = 900, minLinksWidth = 128))
        assertEquals(100, linksMaxWidth(room = 100, titleWidth = 300, minLinksWidth = 128))
    }

    @Test
    fun `a song has links beside its title only with a link or an attachment that counts`() {
        val linked = checkNotNull(linkedSongOf(song, "{title: A}\n{meta: link https://example.com Video}\n{meta: attachment a.pdf Chart}\n[C]La", areAttachmentsEnabled = true))
        assertEquals(listOf("Video"), linked.links.map { it.name })
        assertEquals(listOf("Chart"), linked.attachments.map { it.name })
        assertNull(linkedSongOf(song, "{title: A}\n{meta: attachment a.pdf Chart}", areAttachmentsEnabled = false))
        assertNull(linkedSongOf(song, "{title: A}\n[C]La", areAttachmentsEnabled = true))
        assertNull(linkedSongOf(song, songText = null, areAttachmentsEnabled = true))
    }

    private val song = Song(
        fileName = "a.cho",
        title = "A",
        artist = "",
        key = null,
        transpose = 0,
        tags = emptyList(),
        languages = emptyList(),
        coverArtUrl = null,
        hasChords = true,
        canUpdateFileName = false,
        lastModified = 0,
        size = 0,
    )
}
