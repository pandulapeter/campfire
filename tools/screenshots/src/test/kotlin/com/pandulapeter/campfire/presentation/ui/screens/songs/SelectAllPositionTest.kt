/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songs

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.checklist_selected
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_random_picks
import com.pandulapeter.campfire.presentation.resources.songs_select_multiple
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertTrue

/** Select all with the random picks in sight, which it leaves at the end of the list, behind every song it ticks. */
@OptIn(ExperimentalTestApi::class)
internal class SelectAllPositionTest {

    @Test
    fun `selecting every song on a phone leaves the list by its start`() = assertListStaysByItsStart(TestWindow.PHONE)

    @Test
    fun `selecting every song in a wide window leaves the list by its start`() = assertListStaysByItsStart(TestWindow.DESKTOP)

    private fun assertListStaysByItsStart(window: TestWindow) = runAppTest(
        window = window,
        libraryFiles = (1..SONG_COUNT).associate { number -> "songs/a_$number.cho" to "{title: ${titleOf(number)}}\n[C]A line to sing\n".encodeToByteArray() },
    ) {
        waitUntil { onAllNodes(hasText(string(Res.string.songs_random_picks))).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(hasContentDescription(string(Res.string.songs_actions)) and hasClickAction()).onFirst().performClick()
        tap(hasText(string(Res.string.songs_select_multiple)))
        waitForIdle()
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.A) } }
        waitUntil { onAllNodes(hasText(string(Res.string.checklist_selected, 1), substring = true)).fetchSemanticsNodes().isEmpty() }
        waitForIdle()
        // The song ticked first stands over the picks, so the list can be a row or two into the selection.
        assertTrue(FIRST_SONGS.all { isShown(titleOf(it)) }, "The first songs are out of sight.")
    }

    private fun AppTestScope.isShown(title: String) =
        onAllNodes(hasText(title)).run { fetchSemanticsNodes().isNotEmpty() && onFirst().isDisplayed() }

    private companion object {
        const val SONG_COUNT = 200
        val FIRST_SONGS = 3..6

        fun titleOf(number: Int) = "Aria ${number.toString().padStart(3, '0')}"
    }
}
