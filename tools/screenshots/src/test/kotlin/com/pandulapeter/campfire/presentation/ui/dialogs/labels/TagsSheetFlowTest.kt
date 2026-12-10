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
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.song_details_tags_manage
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import com.pandulapeter.campfire.screenshots.openAboutTheSongTile
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse

/**
 * The Tags sheet writes every tap as it happens, and what is typed into its field is only a search until entered. The
 * demo's House of the Rising Sun carries Demo and Fingerpicking; Singalong is the other demo song's.
 */
@OptIn(ExperimentalTestApi::class)
internal class TagsSheetFlowTest {

    @Test
    fun `a tag ticked after a search is written at once and the letters typed are not`() = runAppTest {
        openAboutTheSongTile(Res.string.song_details_tags_manage)
        onAllNodes(hasSetTextAction() and hasAnyAncestor(isDialog())).onLast().performTextInput("Sing")
        tap(hasText("Singalong") and hasClickAction() and hasAnyAncestor(isDialog()))
        val song = File(songsFolder, HOUSE_OF_THE_RISING_SUN)
        waitForLibrary { "{tag: Singalong}" in song.readText() }
        onAllNodes(hasContentDescription(string(Res.string.close)) and hasAnyAncestor(isDialog())).onLast().performClick()
        waitForIdle()
        assertFalse("{tag: Sing}" in song.readText(), "The letters typed into the search became a tag.")
    }
}
