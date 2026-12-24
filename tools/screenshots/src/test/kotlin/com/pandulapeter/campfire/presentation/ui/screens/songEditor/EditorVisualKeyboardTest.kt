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
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_chord
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * On a phone, a line of the editor's Visual pane typed into rises above the touch keyboard as it comes up, its actions with
 * it as its words wrap, and the play button leaves while the keyboard is up.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualKeyboardTest {

    private val inSheet = hasAnyAncestor(isDialog())

    private val typedField = hasSetTextAction() and isFocused() and !inSheet

    private val keyboardTop = TestWindow.PHONE.height.value - KEYBOARD_HEIGHT.value

    @Test
    fun `a low line typed into is scrolled above the keyboard`() = runKeyboardTest {
        startTypingLowLine()
        val bounds = onNode(typedField).fetchSemanticsNode().boundsInRoot
        assertTrue(bounds.top >= 0f, "The line typed into went up out of the window: $bounds.")
    }

    @Test
    fun `a line typed into keeps its actions above the keyboard as its words wrap onto another row`() = runKeyboardTest {
        startTypingLowLine()
        val rowHeight = onNode(typedField).fetchSemanticsNode().boundsInRoot.height
        onNode(typedField).performTextInput(" drifting slowly down the river all the way to the open sea")
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onNode(typedField).fetchSemanticsNode().boundsInRoot.height > rowHeight }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isWithActionsAboveKeyboard() }
    }

    @Test
    fun `a line whose first chord brings in the offer of a backing above it stays above the keyboard with its actions`() = runKeyboardTest(CHORDLESS_SONG) {
        startTypingLowLine(::chordlessLineOf)
        mainClock.autoAdvance = false
        "[Am]".forEach { letter ->
            onNode(typedField).performTextInput(letter.toString())
            drawFrames(LETTER_FRAMES)
        }
        drawFrames(REST_FRAMES)
        mainClock.autoAdvance = true
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.backing_add))).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        assertTrue(isWithActionsAboveKeyboard(), "The line typed into or its actions are under the keyboard.")
    }

    @Test
    fun `a line typed into is above the keyboard again once the phone is turned and back`() = runKeyboardTest {
        startTypingLowLine()
        resizeWindow(TestWindow.PHONE.height, TestWindow.PHONE.width)
        keyboardHeight = TURNED_KEYBOARD_HEIGHT
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isLineWithin(TestWindow.PHONE.width - TURNED_KEYBOARD_HEIGHT) }
        resizeWindow(TestWindow.PHONE.width, TestWindow.PHONE.height)
        keyboardHeight = KEYBOARD_HEIGHT
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isWithActionsAboveKeyboard() }
    }

    @Test
    fun `a line typed into with a hardware keyboard is in view again once the phone is turned`() = runKeyboardTest {
        startTypingLowLine(keyboard = 0.dp)
        resizeWindow(TestWindow.PHONE.height, TestWindow.PHONE.width)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isLineWithin(TestWindow.PHONE.width) }
    }

    @Test
    fun `the play button leaves while the keyboard is up and comes back once it is down`() = runKeyboardTest {
        val play = hasContentDescription(string(Res.string.metronome_start)) and hasClickAction()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(play).fetchSemanticsNodes().isNotEmpty() }
        startTypingLowLine()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(play).fetchSemanticsNodes().isEmpty() }
        keyboardHeight = 0.dp
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(play).fetchSemanticsNodes().isNotEmpty() }
    }

    /** Types into the lowest line drawn whole under where the keyboard will reach, then raises the keyboard. */
    private fun AppTestScope.startTypingLowLine(lineOf: (Int) -> String = ::lineOf, keyboard: Dp = KEYBOARD_HEIGHT) {
        // The style and tempo over the song can reach past the window on a phone: the song's end is brought up to its bottom.
        onAllNodes(hasContentDescription(lineOf(LINES))).onFirst().performScrollTo()
        waitForIdle()
        val low = (1..LINES).map { hasContentDescription(lineOf(it)) }.last { matcher ->
            // Bounds are clipped to the window, so a line cut by its bottom edge is shorter than its own size.
            onAllNodes(matcher).fetchSemanticsNodes().firstOrNull()?.let { node ->
                node.boundsInRoot.bottom in keyboardTop..TestWindow.PHONE.height.value && node.boundsInRoot.height >= node.size.height
            } == true
        }
        onNode(low).performTouchInput { click(Offset(width / 2f, height - 4f)) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(typedField).fetchSemanticsNodes().isNotEmpty() }
        keyboardHeight = keyboard
        waitForIdle()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isLineWithin(TestWindow.PHONE.height - keyboard) }
    }

    /**
     * Draws [count] frames at the pace a phone draws them: the offer is read from the text in the background, so on a clock
     * running ahead of it the line would be pushed down only once every scroll is over.
     */
    private fun AppTestScope.drawFrames(count: Int) = repeat(count) {
        mainClock.advanceTimeByFrame()
        Thread.sleep(FRAME_MILLIS)
    }

    /** Whether the line typed into is seen whole above [bottom]. */
    private fun AppTestScope.isLineWithin(bottom: Dp) = onAllNodes(typedField).fetchSemanticsNodes().singleOrNull()?.let {
        // Bounds are clipped to what is seen of a node, its position and size are not.
        it.boundsInRoot.height >= it.size.height && it.positionInRoot.y + it.size.height <= bottom.value
    } == true

    private fun AppTestScope.isWithActionsAboveKeyboard(): Boolean {
        val chord = (hasText(string(Res.string.song_editor_insert_chord)) or hasContentDescription(string(Res.string.song_editor_insert_chord))) and
            hasClickAction() and !inSheet
        return isLineWithin(keyboardTop.dp) && onAllNodes(chord).fetchSemanticsNodes().singleOrNull()?.let { it.positionInRoot.y + it.size.height <= keyboardTop } == true
    }

    private fun runKeyboardTest(song: String = SONG, block: AppTestScope.() -> Unit) = runAppTest(
        libraryFiles = mapOf(SONG_PATH to song.encodeToByteArray()),
        window = TestWindow.PHONE,
    ) {
        openVisual()
        block()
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
        const val LETTER_FRAMES = 8
        const val REST_FRAMES = 90
        const val FRAME_MILLIS = 16L
        val KEYBOARD_HEIGHT = 310.dp
        val TURNED_KEYBOARD_HEIGHT = 200.dp
        const val TITLE = "Campfire visual keyboard test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_keyboard.cho"
        const val LINES = 16

        fun lineOf(line: Int) = "[G]${chordlessLineOf(line)}"

        fun chordlessLineOf(line: Int) = "Paper boat number $line"

        val SONG = songOf(::lineOf)
        val CHORDLESS_SONG = songOf(::chordlessLineOf)

        private fun songOf(lineOf: (Int) -> String) = """
            {title: $TITLE}
            {artist: Campfire Tests}

            {start_of_verse}
        """.trimIndent() + "\n" + (1..LINES).joinToString("\n", transform = lineOf) + "\n{end_of_verse}\n"
    }
}
