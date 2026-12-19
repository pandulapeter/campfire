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
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_here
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
        // The style and tempo over the song can reach past the window on a phone: the song's end is brought up to its bottom.
        onAllNodes(hasContentDescription(lineOf(LINES))).onFirst().performScrollTo()
        waitForIdle()
        // The lowest line drawn whole in the window, under where the keyboard will reach.
        val low = (1..LINES).map { hasContentDescription(lineOf(it)) }.last { matcher ->
            // Bounds are clipped to the window, so a line cut by its bottom edge is shorter than its own size.
            onAllNodes(matcher).fetchSemanticsNodes().firstOrNull()?.let { node ->
                node.boundsInRoot.bottom in keyboardTop..TestWindow.PHONE.height.value && node.boundsInRoot.height >= node.size.height
            } == true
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
        tap((hasText(string(Res.string.backing_view_visual)) or hasContentDescription(string(Res.string.backing_view_visual))) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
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
