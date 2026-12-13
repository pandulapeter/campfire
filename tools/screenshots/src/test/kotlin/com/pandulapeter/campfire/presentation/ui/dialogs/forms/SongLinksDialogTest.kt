/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.forms

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_link_add
import com.pandulapeter.campfire.presentation.resources.song_details_links_edit
import com.pandulapeter.campfire.screenshots.openAboutTheSongTile
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
internal class SongLinksDialogTest {

    @Test
    fun `an added link is the one typed in next`() = runAppTest {
        openAboutTheSongTile(Res.string.song_details_links_edit)
        val fields = onAllNodes(hasSetTextAction()).fetchSemanticsNodes().size
        onNodeWithContentDescription(string(Res.string.song_details_link_add)).performClick()
        waitForIdle()
        assertEquals(fields + FIELDS_PER_LINK, onAllNodes(hasSetTextAction()).fetchSemanticsNodes().size)
        onAllNodes(hasSetTextAction())[fields].assertIsFocused()
    }

    private companion object {
        const val FIELDS_PER_LINK = 2
    }
}
