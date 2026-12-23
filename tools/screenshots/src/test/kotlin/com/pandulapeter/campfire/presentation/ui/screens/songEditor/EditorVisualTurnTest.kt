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
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.onRoot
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
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The editor's Visual pane keeps its place as a phone is turned, though its lines then wrap into fewer rows, and the line
 * typed into its typing.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualTurnTest {

    private val typedField = hasSetTextAction() and isFocused()

    @Test
    fun `a phone turned on its side keeps the line at the pane’s top on the screen`() = runTurnTest {
        val top = shownLines().first()
        resizeWindow(TestWindow.PHONE_ON_ITS_SIDE.width, TestWindow.PHONE_ON_ITS_SIDE.height)
        waitForIdle()
        assertTrue(top in shownLines(), "$top left the screen, which shows ${shownLines()}.")
    }

    @Test
    fun `a phone turned while a line is typed into keeps it on the screen and typed into until its keyboard is put away`() = runTurnTest {
        startTyping()
        // As Android 11 orders it: the keyboard gone, the window's new size a moment later, then the keyboard back.
        keyboardHeight = 0.dp
        mainClock.advanceTimeBy(MOMENT_MILLIS)
        resizeWindow(TestWindow.PHONE_ON_ITS_SIDE.width, TestWindow.PHONE_ON_ITS_SIDE.height)
        mainClock.advanceTimeBy(LONG_MILLIS)
        waitForIdle()
        assertEquals(1, onAllNodes(typedField).fetchSemanticsNodes().size, "The turn ended the typing.")
        assertTrue(onNode(typedField).fetchSemanticsNode().boundsInRoot.height > 0f, "The line typed into left the screen.")
        keyboardHeight = KEYBOARD_HEIGHT_ON_ITS_SIDE
        waitForIdle()
        onNode(typedField).performTextInput(ADDED)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(typedField and hasText(ADDED, substring = true)).fetchSemanticsNodes().isNotEmpty() }
        keyboardHeight = 0.dp
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(typedField).fetchSemanticsNodes().isEmpty() }
    }

    /** Types into the first line shown, the keyboard up. */
    private fun AppTestScope.startTyping() {
        onNode(hasContentDescription(shownLines().first())).performTouchInput { click(Offset(width / 2f, height - 4f)) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(typedField).fetchSemanticsNodes().isNotEmpty() }
        keyboardHeight = KEYBOARD_HEIGHT
        waitForIdle()
    }

    /** The lines drawn whole, from the top. */
    private fun AppTestScope.shownLines() = LINES.mapNotNull { line ->
        // Bounds are clipped to what is drawn, so a line cut by an edge is shorter than its own size.
        onAllNodes(hasContentDescription(line)).fetchSemanticsNodes().firstOrNull { it.boundsInRoot.height >= it.size.height && it.boundsInRoot.height > 0f }?.let { line to it.boundsInRoot.top }
    }.sortedBy { (_, top) -> top }.map { (line, _) -> line }

    private fun runTurnTest(block: AppTestScope.() -> Unit) = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.PHONE,
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap((hasText(string(Res.string.backing_view_visual)) or hasContentDescription(string(Res.string.backing_view_visual))) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
        // Scrolled to as a user scrolls: a part far down the page is not composed until the page comes near it.
        val middle = hasContentDescription(LINES[LINES.size / 2])
        repeat(MAX_SWIPES) { if (onAllNodes(middle).fetchSemanticsNodes().isEmpty()) onRoot().performTouchInput { swipeUp() } }
        onNode(middle).performScrollTo()
        waitForIdle()
        block()
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val MAX_SWIPES = 10
        const val MOMENT_MILLIS = 200L
        const val LONG_MILLIS = 2_000L
        const val ADDED = "home"
        val KEYBOARD_HEIGHT = 310.dp
        val KEYBOARD_HEIGHT_ON_ITS_SIDE = 180.dp
        const val TITLE = "Campfire visual turn test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_turn.cho"
        const val VERSES = 8
        const val VERSE_LINES = 4
        val LINES = (1..VERSES).flatMap { verse -> (1..VERSE_LINES).map { "[G]Verse $verse line $it of a paper [C]boat that goes on down the river to the sea" } }
        val SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n" + LINES.chunked(VERSE_LINES).joinToString("") { "\n{start_of_verse}\n${it.joinToString("\n")}\n{end_of_verse}\n" }
    }
}
