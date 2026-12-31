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
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_styles
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.song_details_song_info
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.hasClickLabel
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import com.pandulapeter.campfire.presentation.resources.backing_add_everywhere
import com.pandulapeter.campfire.presentation.resources.backing_view_text
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.metronome_start
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import kotlinx.serialization.json.JsonPrimitive
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The editor's Visual pane in a desktop's window: the song and the side panel holding its style alone stand side
 * by side; narrowed under 840 dp of the interface (the desktop's interface is drawn smaller, so
 * that is a narrower window than 840 of the test's), the panel goes and the style heads the song again, as it does in a
 * song opened with no backing.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualSidePanelTest {

    @Test
    fun `in a desktop’s window the song and the panel with its style stand side by side`() = runSidePanelTest {
        val line = requireNotNull(boundsOf(LINE))
        // The song's styles, under their heading.
        val stylesHeading = requireNotNull(boundsOf(string(Res.string.backing_styles)))
        assertTrue(stylesHeading.left >= line.right, "The styles ($stylesHeading) did not stand beside the song ($line).")
        // No card of the song in the panel or over the song: the editor's title is the one way to the About the song sheet.
        assertEquals(1, onAllNodes(hasClickLabel(string(Res.string.song_details_song_info))).fetchSemanticsNodes().size, "The pane showed a card of the song.")
    }

    @Test
    fun `a window narrowed past the wide layout heads the song with its style again`() = runSidePanelTest {
        // 600 of the window's dp, under 840 of the desktop's smaller interface.
        resizeWindow(width = 600.dp, height = TestWindow.DESKTOP.height)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            val stylesHeading = boundsOf(string(Res.string.backing_styles))
            // The song may stand under the window's edge by now, where its drawn bounds are none.
            val lineTop = onAllNodes(hasContentDescription(LINE)).fetchSemanticsNodes().firstOrNull()?.positionInRoot?.y
            stylesHeading != null && lineTop != null && stylesHeading.bottom <= lineTop && stylesHeading.left < windowSize.width / 2f
        }
    }

    @Test
    fun `a song with no backing keeps the page until backing made in it is there as the pane opens`() = runSidePanelTest(PLAIN_SONG, TestWindow(width = 800.dp, height = 600.dp)) {
        val isPanel = {
            val stylesHeading = requireNotNull(boundsOf(string(Res.string.backing_styles)))
            stylesHeading.left >= windowSize.width / 2f
        }
        assertTrue(!isPanel(), "The styles took half the page of a song with no backing.")
        val left = requireNotNull(boundsOf(LINE)).left
        onNode(hasText(string(Res.string.backing_add_everywhere)) and hasClickAction()).performScrollTo().performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.backing_add_everywhere)) and hasClickAction()).fetchSemanticsNodes().isEmpty() }
        waitForIdle()
        assertTrue(!isPanel(), "The styles took half the page as the song got its backing.")
        assertEquals(left, requireNotNull(boundsOf(LINE)).left)
        tap(hasText(string(Res.string.backing_view_text)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isEmpty() }
        openVisual()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isPanel() }
    }

    @Test
    fun `the play button is in its corner from the first frame of a song with no backing opened on the pane`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to PLAIN_SONG.encodeToByteArray()),
        window = TestWindow(width = 800.dp, height = 600.dp),
        platform = ImpersonatedPlatform.WINDOWS,
        extraPreferences = mapOf("isEditorVisualShown" to JsonPrimitive(true)),
    ) {
        val button = hasContentDescription(string(Res.string.metronome_start)) and hasClickAction()
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        waitForIdle()
        mainClock.autoAdvance = false
        onNode(hasText(string(Res.string.songs_edit_song)) and hasClickAction()).performClick()
        // Measured from the editor's close button, as the whole screen slides in; song details' own button, sliding out, comes first.
        val close = hasContentDescription(string(Res.string.close)) and hasClickAction()
        fun xOf(matcher: SemanticsMatcher) = onAllNodes(matcher).fetchSemanticsNodes().lastOrNull()?.positionInRoot?.x
        val places = mutableListOf<Float>()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            mainClock.advanceTimeByFrame()
            xOf(close)?.let { places += requireNotNull(xOf(button)) - it }
            places.size >= OPENING_FRAMES
        }
        mainClock.autoAdvance = true
        waitForIdle()
        val corner = requireNotNull(xOf(button)) - requireNotNull(xOf(close))
        assertTrue(places.all { abs(it - corner) <= 1f }, "The button went by $places to $corner.")
    }

    @Test
    fun `a window with room for both keeps the panel beside a song with no backing`() = runSidePanelTest(PLAIN_SONG, TestWindow(width = 1600.dp, height = 900.dp)) {
        val line = requireNotNull(boundsOf(LINE))
        assertTrue(requireNotNull(boundsOf(string(Res.string.backing_styles))).left >= line.right, "The styles did not stand beside the song.")
    }

    /** Where the text [text] is drawn, null where it is nowhere in sight. */
    private fun AppTestScope.boundsOf(text: String): Rect? =
        onAllNodes(hasText(text) or hasContentDescription(text)).fetchSemanticsNodes().firstOrNull { it.boundsInRoot.width > 0f }?.boundsInRoot

    private fun runSidePanelTest(song: String = SONG, window: TestWindow = TestWindow.DESKTOP, block: AppTestScope.() -> Unit) = runAppTest(
        libraryFiles = mapOf(SONG_PATH to song.encodeToByteArray()),
        window = window,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        openVisual()
        block()
    }

    private fun AppTestScope.openVisual() {
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val OPENING_FRAMES = 60
        const val TITLE = "Campfire side panel test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_side_panel.cho"
        const val LINE = "[G]Paper boat on the river"
        val PLAIN_SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n\n{start_of_verse}\n$LINE\n{end_of_verse}\n"
        val SONG = "$PLAIN_SONG\n{start_of_grid}\n| G . . . |\n{end_of_grid}\n"
    }
}
