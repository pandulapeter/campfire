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

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add_section
import com.pandulapeter.campfire.presentation.resources.backing_groove
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.groove_starting_point
import com.pandulapeter.campfire.presentation.resources.song_details_song_info
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.hasClickLabel
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The editor's Visual pane in a desktop's window: the song and the side panel holding its card and its groove stand side
 * by side; narrowed under 840 dp of the interface (the desktop's interface is drawn smaller, so
 * that is a narrower window than 840 of the test's), the panel goes and the groove heads the song again.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualSidePanelTest {

    @Test
    fun `in a desktop’s window the song and the panel with its groove stand side by side`() = runSidePanelTest {
        val line = requireNotNull(boundsOf(LINE))
        // The groove's editor, headed by its Starting point.
        val groove = requireNotNull(boundsOf(string(Res.string.groove_starting_point)))
        assertTrue(groove.left >= line.right, "The groove ($groove) did not stand beside the song ($line).")
        // The panel heads nothing of the song: the song's card stands in it too, beside the song rather than above it.
        val card = requireNotNull(onAllNodes(hasClickLabel(string(Res.string.song_details_song_info))).fetchSemanticsNodes().firstOrNull()?.boundsInRoot)
        assertTrue(card.left >= line.right, "The song's card ($card) stood above the song ($line) rather than beside it.")
    }

    @Test
    fun `a window narrowed past the wide layout heads the song with its groove again`() = runSidePanelTest {
        // 600 of the window's dp, under 840 of the desktop's smaller interface.
        resizeWindow(width = 600.dp, height = TestWindow.DESKTOP.height)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            val groove = boundsOf(string(Res.string.backing_groove))
            // The song may stand under the window's edge by now, where its drawn bounds are none.
            val lineTop = onAllNodes(hasContentDescription(LINE)).fetchSemanticsNodes().firstOrNull()?.positionInRoot?.y
            groove != null && lineTop != null && groove.bottom <= lineTop && groove.left < windowSize.width / 2f
        }
    }

    /** Where the text [text] is drawn, null where it is nowhere in sight. */
    private fun AppTestScope.boundsOf(text: String): Rect? =
        onAllNodes(hasText(text) or hasContentDescription(text)).fetchSemanticsNodes().firstOrNull { it.boundsInRoot.width > 0f }?.boundsInRoot

    private fun runSidePanelTest(block: AppTestScope.() -> Unit) = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.backing_add_section))).fetchSemanticsNodes().isNotEmpty() }
        block()
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire side panel test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_side_panel.cho"
        const val LINE = "[G]Paper boat on the river"
        val SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n\n{start_of_verse}\n$LINE\n{end_of_verse}\n"
    }
}
