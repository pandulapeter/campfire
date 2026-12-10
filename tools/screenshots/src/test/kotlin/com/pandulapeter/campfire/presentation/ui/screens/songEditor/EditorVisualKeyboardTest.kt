/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_chart
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertTrue

/** On a phone, a line of the editor's Visual pane typed into rises above the touch keyboard as it comes up. */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualKeyboardTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `a low line typed into is scrolled above the keyboard`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.PHONE,
    ) {
        openVisual()
        val keyboardTop = TestWindow.PHONE.height.value - KEYBOARD_HEIGHT.value
        // The lowest line drawn whole in the window, under where the keyboard will reach.
        val low = (1..LINES).map { hasContentDescription(lineOf(it)) }.last { matcher ->
            onAllNodes(matcher).fetchSemanticsNodes().firstOrNull()?.boundsInRoot?.let { it.bottom in keyboardTop..TestWindow.PHONE.height.value } == true
        }
        onNode(low).performTouchInput { click(Offset(width / 2f, height - 4f)) }
        val field = hasSetTextAction() and isFocused() and !inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(field).fetchSemanticsNodes().isNotEmpty() }
        keyboardHeight = KEYBOARD_HEIGHT
        waitForIdle()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(field).fetchSemanticsNodes().singleOrNull()?.boundsInRoot?.let { it.bottom <= keyboardTop } == true }
        val bounds = onNode(field).fetchSemanticsNode().boundsInRoot
        assertTrue(bounds.top >= 0f, "The line typed into went up out of the window: $bounds.")
    }

    private fun AppTestScope.openVisual() {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.backing_chart))).fetchSemanticsNodes().isNotEmpty() }
        // A song with chords and no grid is offered Chart from chords first.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isNotEmpty() }
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        val KEYBOARD_HEIGHT = 310.dp
        const val TITLE = "Campfire visual keyboard test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_keyboard.cho"
        const val LINES = 16

        fun lineOf(line: Int) = "[G]Paper boat number $line"

        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}

            {start_of_verse}
        """.trimIndent() + "\n" + (1..LINES).joinToString("\n", transform = ::lineOf) + "\n{end_of_verse}\n"
    }
}
