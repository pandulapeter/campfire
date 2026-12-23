/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.export

import com.pandulapeter.campfire.data.model.share.Share
import com.pandulapeter.campfire.data.model.share.ShareLinks
import com.pandulapeter.campfire.data.model.share.ShareState
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.presentation.ui.print.PrintSong
import com.pandulapeter.campfire.presentation.ui.print.PrintSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LinkDrawingsTest {

    private val leavingOut = LinkExportState.Shared(
        Share(
            shareId = "abcdefghijklmnop",
            kind = SharedLinkKind.SONG,
            fileName = "a.cho",
            title = "A",
            link = requireNotNull(
                ShareLinks.create(
                    provider = SyncProviderId.DROPBOX,
                    kind = SharedLinkKind.SONG,
                    shareId = "abcdefghijklmnop",
                    parts = listOf("fileid", "rlkey"),
                    title = "A",
                ),
            ),
            sharedAt = null,
            state = ShareState.OK,
            includesDrawings = false,
        ),
    )

    @Test
    fun `the choice is offered where any song has a drawing - whether or not drawings are shown`() {
        val drawn = "One\n{x_campfire_mark: tool=\"pen\" color=\"red\" at=\"0\" path=\"0 0\"}\nTwo"
        fun source(vararg texts: String?) = PrintSource(
            title = "Set",
            songs = texts.map { PrintSong(fileName = "a.cho", title = "A", artist = null, song = null, text = it) },
            areDrawingsShown = false,
        )

        assertTrue(hasDrawings(source("One", null, drawn)))
        assertFalse(hasDrawings(source("One", null)))
        // A PDF prints none of them then, so its own box has nothing to leave out.
        assertFalse(offersPrintedDrawings(source(drawn)))
        assertTrue(offersPrintedDrawings(source(drawn).copy(areDrawingsShown = true)))
        assertFalse(offersPrintedDrawings(source("One").copy(areDrawingsShown = true)))
    }

    @Test
    fun `a share shows its own choice and what it is being changed to until it is`() {
        assertFalse(areDrawingsIncluded(leavingOut, changingTo = null, picked = true, lostChoice = null))
        assertTrue(areDrawingsIncluded(leavingOut, changingTo = true, picked = null, lostChoice = null))
        assertTrue(canChangeDrawings(leavingOut, isChanging = false))
        assertFalse(canChangeDrawings(leavingOut, isChanging = true))
    }

    @Test
    fun `a link not made yet includes the drawings unless they were left out here or by the one it replaces`() {
        assertTrue(areDrawingsIncluded(LinkExportState.NotShared, changingTo = null, picked = null, lostChoice = null))
        assertFalse(areDrawingsIncluded(LinkExportState.NotShared, changingTo = null, picked = false, lostChoice = null))
        assertFalse(areDrawingsIncluded(LinkExportState.CopyMissing, changingTo = null, picked = null, lostChoice = false))
        assertEquals(listOf(true, true, false, false), listOf(LinkExportState.NotShared, LinkExportState.CopyMissing, LinkExportState.Creating, LinkExportState.Stopping).map { canChangeDrawings(it, isChanging = false) })
    }
}
