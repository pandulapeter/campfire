/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.pickers

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performSemanticsAction
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_choose_setlists
import com.pandulapeter.campfire.presentation.resources.songs_select_multiple
import com.pandulapeter.campfire.presentation.resources.songs_selection_actions
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.screenshots.HOME_ON_THE_RANGE
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import com.pandulapeter.campfire.screenshots.RISING_SUN_TITLE
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** The selection's Choose setlists sheet, where a setlist ticked for the songs is unticked again by second thoughts. */
@OptIn(ExperimentalTestApi::class)
internal class SelectionSetlistsFlowTest {

    @Test
    fun `a setlist ticked for the selected songs gets them, and unticked gives back only those it did not hold`() = runAppTest(
        libraryFiles = mapOf(SETLIST_PATH to """{"title": "$SETLIST_TITLE", "songs": [{"file": "$HOME_ON_THE_RANGE"}]}""".encodeToByteArray()),
    ) {
        tap(hasContentDescription(string(Res.string.songs_actions)) and hasAnyAncestor(hasText(RISING_SUN_TITLE)))
        tap(hasText(string(Res.string.songs_select_multiple)))
        // The row's own action: its middle can be a chip under the title, which filters instead.
        onNode(hasText(HOME_TITLE, substring = true) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        tap(hasContentDescription(string(Res.string.songs_selection_actions)))
        tap(hasText(string(Res.string.songs_choose_setlists)) and hasClickAction())
        val setlist = File(dataDirectory, "library/$SETLIST_PATH")

        tap(hasText(SETLIST_TITLE) and hasClickAction() and hasAnyAncestor(isDialog()))
        waitForLibrary { HOUSE_OF_THE_RISING_SUN in setlist.readText() }
        tap(hasText(SETLIST_TITLE) and hasClickAction() and hasAnyAncestor(isDialog()))
        waitForLibrary { HOUSE_OF_THE_RISING_SUN !in setlist.readText() }
        waitForIdle()
        assertTrue(HOME_ON_THE_RANGE in setlist.readText(), "The song the setlist held before was taken out of it.")
    }

    @Test
    fun `a sheet that Android ended the app under leaves nothing to the next selection of songs`() = runAppTest(
        libraryFiles = mapOf(SETLIST_PATH to """{"title": "$SETLIST_TITLE", "songs": []}""".encodeToByteArray()),
    ) {
        fun tick(songFileName: String) {
            runOnIdle { viewModel.dialogHost.showDialog(DialogType.SelectionSetlists(listOf(songFileName))) }
            tap(hasText(SETLIST_TITLE) and hasClickAction() and hasAnyAncestor(isDialog()))
            waitForLibrary { songFileName in File(dataDirectory, "library/$SETLIST_PATH").readText() }
        }
        tick(HOUSE_OF_THE_RISING_SUN)
        kill(isReturnedTo = true)
        waitForIdle()
        tick(HOME_ON_THE_RANGE)
        assertTrue(HOUSE_OF_THE_RISING_SUN in File(dataDirectory, "library/$SETLIST_PATH").readText(), "The first song was taken out.")
    }

    private companion object {
        const val SETLIST_TITLE = "Campfire Night"
        const val SETLIST_PATH = "setlists/campfire_tests-campfire_night.setlist.json"
        const val HOME_TITLE = "Home on the Range"
    }
}
