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
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.delete
import com.pandulapeter.campfire.presentation.resources.song_editor_discard
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_delete_song
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.openEditor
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
            val delete = answer(string(Res.string.delete))
            assertNoSecondPressAnswers(delete, framesBetween, reach = { tap(hasContentDescription(string(Res.string.songs_actions))) }) {
                onNode(hasText(string(Res.string.songs_delete_song)) and hasClickAction()).performTouchInput { click() }
            }
            assertTrue(File(library, "songs/$FILE").exists())
            tap(hasContentDescription(string(Res.string.songs_actions)))
            tap(hasText(string(Res.string.songs_delete_song)) and hasClickAction())
            tap(delete)
            waitForLibrary { !File(library, "songs/$FILE").exists() }
        }
    }

    @Test
    fun `the second press of a double tap on Close neither drops the typed text nor closes the question about it`() = listOf(3, 12, 24).forEach { framesBetween ->
        runAppTest {
            openEditor()
            onNode(hasSetTextAction()).performTextInput(TYPED)
            waitForIdle()
            assertNoSecondPressAnswers(answer(string(Res.string.song_editor_discard)), framesBetween) {
                onNodeWithContentDescription(string(Res.string.close)).performTouchInput { click() }
            }
            onNode(hasSetTextAction() and hasText(TYPED, substring = true)).assertExists()
        }
    }

    private fun answer(text: String) = hasText(text) and hasClickAction() and hasAnyAncestor(isDialog())

    /** A press on [answer] and one beside the question, each [framesBetween] frames after the press that [ask]s it. */
    private fun AppTestScope.assertNoSecondPressAnswers(answer: SemanticsMatcher, framesBetween: Int, reach: () -> Unit = {}, ask: () -> Unit) =
        listOf<() -> Unit>({ onNode(answer).performTouchInput { click() } }, { pressAt(Offset(x = 2f, y = 2f)) }).forEach { secondPress ->
            reach()
            mainClock.autoAdvance = false
            ask()
            repeat(framesBetween) { mainClock.advanceTimeByFrame() }
            secondPress()
            mainClock.autoAdvance = true
            waitForIdle()
            onNode(answer).assertExists("Gone at a second press $framesBetween frames after the first.")
            pressBack()
            waitForIdle()
        }

    private fun AppTestScope.pressAt(position: Offset) = onAllNodes(isRoot()).onLast().performTouchInput { click(position) }

    private companion object {
        const val TYPED = "Typed and not saved"
        const val TITLE = "Amber Fields"
        const val FILE = "campfire_tests-amber_fields.cho"
    }
}
