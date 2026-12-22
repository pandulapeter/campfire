/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.labels

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isPopup
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme_color_teal
import com.pandulapeter.campfire.presentation.resources.song_details_tag_color
import com.pandulapeter.campfire.presentation.resources.song_details_tags_manage
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.openAboutTheSongTile
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test

/**
 * A tag's color chosen in the Tags sheet: the choice opens in a popup menu, which measures its content before it
 * knows its own width, so opening it is a step of its own here rather than something the sheet's tests already cover.
 */
@OptIn(ExperimentalTestApi::class)
internal class TagColorFlowTest {

    @Test
    fun `a tag’s color is chosen in the Tags sheet and is still chosen after a restart`() = runAppTest {
        openTagColors()
        tap(hasContentDescription(string(Res.string.settings_user_interface_theme_color_teal)) and hasAnyAncestor(isPopup()))
        waitForLibrary { "teal" in storedPreferences()["tagColors"].toString() }
        restart()
        openTagColors()
        onNode(hasContentDescription(string(Res.string.settings_user_interface_theme_color_teal)) and hasAnyAncestor(isPopup())).assertIsSelected()
    }

    /** Opens the colors of the demo song's Demo tag, from the About the song sheet's Tags group. */
    private fun AppTestScope.openTagColors() {
        openAboutTheSongTile(Res.string.song_details_tags_manage)
        tap(hasContentDescription(text(Res.string.song_details_tag_color, DEMO_TAG)) and hasClickAction())
    }

    private companion object {
        /** A tag of the demo's House of the Rising Sun, which every test's library holds. */
        const val DEMO_TAG = "Demo"
    }
}
