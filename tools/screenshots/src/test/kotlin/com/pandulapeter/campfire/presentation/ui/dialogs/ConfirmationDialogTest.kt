/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.delete
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_delete_song
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
internal class ConfirmationDialogTest {

    @Test
    fun `the second press of a double tap neither answers nor closes the question the first one opened`() = listOf(3, 6, 12, 24).forEach { framesBetween ->
        runAppTest(libraryFiles = mapOf("songs/$FILE" to "{title: $TITLE}\nWords".encodeToByteArray())) {
            tap(hasText(TITLE) and hasClickAction())
            val delete = hasText(string(Res.string.delete)) and hasClickAction() and hasAnyAncestor(isDialog())
            listOf<AppTestScope.() -> Unit>(
                { onNode(delete).performTouchInput { click() } },
                { pressAt(Offset(x = 2f, y = 2f)) },
            ).forEach { secondPress ->
                tap(hasContentDescription(string(Res.string.songs_actions)))
                mainClock.autoAdvance = false
                onNode(hasText(string(Res.string.songs_delete_song)) and hasClickAction()).performTouchInput { click() }
                repeat(framesBetween) { mainClock.advanceTimeByFrame() }
                secondPress()
                mainClock.autoAdvance = true
                waitForIdle()
                onNode(delete).assertExists("Gone at a second press $framesBetween frames after the first.")
                assertTrue(File(library, "songs/$FILE").exists())
                pressBack()
                waitForIdle()
            }
            tap(hasContentDescription(string(Res.string.songs_actions)))
            tap(hasText(string(Res.string.songs_delete_song)) and hasClickAction())
            tap(delete)
            waitForLibrary { !File(library, "songs/$FILE").exists() }
        }
    }

    private fun AppTestScope.pressAt(position: Offset) = onAllNodes(isRoot()).onLast().performTouchInput { click(position) }

    private companion object {
        const val TITLE = "Amber Fields"
        const val FILE = "campfire_tests-amber_fields.cho"
    }
}
