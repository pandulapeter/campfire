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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.text.TextRange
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
import com.pandulapeter.campfire.presentation.resources.visual_edit_source
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import com.pandulapeter.campfire.screenshots.textLayout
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
    fun `flings up a long song leave the line typed into behind once the phone is turned`() = runKeyboardTest(LONG_SONG) {
        startTypingAtLongSongsEnd()
        resizeWindow(TestWindow.PHONE.height, TestWindow.PHONE.width)
        keyboardHeight = TURNED_KEYBOARD_HEIGHT
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isLineWithin(TestWindow.PHONE.width - TURNED_KEYBOARD_HEIGHT) }
        // Few enough for each to begin on a line: a press beside the lines ends the typing.
        assertScrolledAwayBy(FLINGS) {
            onRoot().performTouchInput { swipe(Offset(centerX, height * 0.3f), Offset(centerX, height * 0.5f), durationMillis = 40) }
        }
    }

    @Test
    fun `the wheel leaves the line typed into behind once the window is resized`() = runKeyboardTest(LONG_SONG) {
        startTypingAtLongSongsEnd(keyboard = 0.dp)
        resizeWindow(TestWindow.PHONE.height, TestWindow.PHONE.width)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isLineWithin(TestWindow.PHONE.width) }
        assertScrolledAwayBy(WHEEL_TURNS) {
            onRoot().performMouseInput {
                moveTo(center)
                scroll(-WHEEL_NOTCHES)
            }
        }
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

    @Test
    fun `the caret of a line taller than the room stays above the keyboard as it moves and as something is typed`() = runKeyboardTest(TALL_LINE_SONG) {
        startTyping(hasContentDescription(TALL_LINE))
        assertCaretFollowed(offsets = listOf(200, TALL_LINE.length, 100, 400, 0))
    }

    @Test
    fun `the caret of a tune taller than the room stays above the keyboard as it moves and as something is typed`() = runKeyboardTest(TALL_TUNE_SONG) {
        startTyping(typedAsWritten())
        assertCaretFollowed(offsets = listOf(TALL_TUNE.length / 2, TALL_TUNE.length, TALL_TUNE.length * 3 / 4, 40))
    }

    @Test
    fun `a caret deep in a line or a tune taller than the room is above the keyboard once the phone is turned and back`() {
        listOf(TALL_LINE_SONG to hasContentDescription(TALL_LINE), TALL_TUNE_SONG to null).forEach { (song, line) ->
            runKeyboardTest(song) {
                startTyping(line ?: typedAsWritten())
                val length = onNode(typedField).fetchSemanticsNode().textLayout.layoutInput.text.length
                listOf(length / 2, length * 3 / 4, length).forEach { offset ->
                    onNode(typedField).performTextInputSelection(TextRange(offset))
                    assertCaretInRoom("moved to $offset")
                    TURNS.forEach { (window, keyboard) ->
                        resizeWindow(window.width, window.height)
                        keyboardHeight = keyboard
                        assertCaretInRoom("at $offset once the window is ${window.height} tall")
                    }
                }
            }
        }
    }

    private fun AppTestScope.typedAsWritten(): SemanticsMatcher {
        val label = string(Res.string.visual_edit_source)
        return SemanticsMatcher("an item typed as written") { it.config.getOrNull(SemanticsActions.OnClick)?.label == label }
    }

    /** Moves the caret of the field typed into to each of the [offsets] and types there, on a phone upright, then on its side. */
    private fun AppTestScope.assertCaretFollowed(offsets: List<Int>) {
        assertCaretInRoom("as the typing starts")
        listOf(TestWindow.PHONE to KEYBOARD_HEIGHT, TestWindow.PHONE_ON_ITS_SIDE to TURNED_KEYBOARD_HEIGHT).forEach { (window, keyboard) ->
            resizeWindow(window.width, window.height)
            keyboardHeight = keyboard
            waitForIdle()
            assertCaretInRoom("in a window ${window.height} tall")
            offsets.forEach { offset ->
                onNode(typedField).performTextInputSelection(TextRange(offset))
                assertCaretInRoom("moved to $offset in a window ${window.height} tall")
                onNode(typedField).performTextInput("a")
                assertCaretInRoom("typing at $offset in a window ${window.height} tall")
            }
            assertSwipeLeftAlone()
            onNode(typedField).performTextInput("a")
            assertCaretInRoom("typing after a swipe in a window ${window.height} tall")
        }
    }

    /** Swipes the page down from under the caret, near the top of the room by now, and checks that it stays where that leaves it. */
    private fun AppTestScope.assertSwipeLeftAlone() {
        val before = caret()
        // Only one: a second would begin on what the first brings down over the field, and a press beside it ends the typing.
        onRoot().performTouchInput { swipe(Offset(centerX, before.bottom + 8f), Offset(centerX, windowSize.height - 8f), durationMillis = 200) }
        waitForIdle()
        val swiped = caret()
        mainClock.advanceTimeBy(REST_MILLIS)
        waitForIdle()
        assertTrue(swiped.top > before.top, "The swipe did not move the page: $before, then $swiped.")
        assertTrue(caret() == swiped, "The page moved by itself after a swipe: $swiped, then ${caret()}.")
    }

    private fun AppTestScope.startTyping(item: SemanticsMatcher) {
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(item).fetchSemanticsNodes().isNotEmpty() }
        onNode(item).performScrollTo()
        waitForIdle()
        onNode(item).performTouchInput { click(Offset(width / 2f, 30f)) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(typedField).fetchSemanticsNodes().isNotEmpty() }
        keyboardHeight = KEYBOARD_HEIGHT
        waitForIdle()
    }

    /** The caret in the window, wherever the page has it. */
    private fun AppTestScope.caret(): Rect {
        val node = onNode(typedField).fetchSemanticsNode()
        val layout = node.textLayout
        val offset = node.config[SemanticsProperties.TextSelectionRange].end.coerceAtMost(layout.layoutInput.text.length)
        return layout.getCursorRect(offset).translate(node.positionInRoot)
    }

    private fun AppTestScope.assertCaretInRoom(case: String) {
        waitForIdle()
        val top = onNode(typedField).fetchSemanticsNode().boundsInRoot.top
        val bottom = windowSize.height - keyboardHeight.value
        val caret = caret()
        assertTrue(caret.top >= top - 1f && caret.bottom <= bottom, "The caret is out of view $case: $caret, seen from $top to $bottom.")
    }

    private fun AppTestScope.startTypingAtLongSongsEnd(keyboard: Dp = KEYBOARD_HEIGHT) {
        // A part away from the screen is not composed, so the song's end is reached as a reader reaches it.
        val last = hasContentDescription(longLineOf(LONG_LINES))
        repeat(MAX_SCROLLS) {
            if (onAllNodes(last).fetchSemanticsNodes().isEmpty()) {
                onRoot().performTouchInput { swipe(Offset(centerX, height * 0.8f), Offset(centerX, height * 0.3f), durationMillis = 60) }
                waitForIdle()
            }
        }
        startTypingLowLine(::longLineOf, keyboard, LONG_LINES)
    }

    /** Checks that each [scroll] up the page, [times] in all, takes the line typed into further down, out of the window at last. */
    private fun AppTestScope.assertScrolledAwayBy(times: Int, scroll: () -> Unit) {
        fun top() = onNode(typedField).fetchSemanticsNode().positionInRoot.y
        val tops = mutableListOf(top())
        repeat(times) {
            scroll()
            waitForIdle()
            tops += top()
        }
        assertTrue(tops.zipWithNext().all { (before, after) -> after > before }, "The page went back to the line typed into: $tops.")
        assertTrue(tops.last() > TestWindow.PHONE.height.value, "The page was not scrolled away from the line typed into: $tops.")
    }

    /** Types into the lowest line drawn whole under where the keyboard will reach, then raises the keyboard. */
    private fun AppTestScope.startTypingLowLine(lineOf: (Int) -> String = ::lineOf, keyboard: Dp = KEYBOARD_HEIGHT, lines: Int = LINES) {
        // The style and tempo over the song can reach past the window on a phone: the song's end is brought up to its bottom.
        onAllNodes(hasContentDescription(lineOf(lines))).onFirst().performScrollTo()
        waitForIdle()
        val low = (1..lines).map { hasContentDescription(lineOf(it)) }.last { matcher ->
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
        const val REST_MILLIS = 1_000L
        val KEYBOARD_HEIGHT = 310.dp
        val TURNED_KEYBOARD_HEIGHT = 200.dp
        val TURNS = listOf(TestWindow.PHONE_ON_ITS_SIDE to TURNED_KEYBOARD_HEIGHT, TestWindow.PHONE to KEYBOARD_HEIGHT)
        const val TITLE = "Campfire visual keyboard test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_keyboard.cho"
        const val LINES = 16

        const val LONG_LINES = 160
        const val LINES_IN_VERSE = 8
        const val MAX_SCROLLS = 80
        const val FLINGS = 10
        const val WHEEL_TURNS = 25
        const val WHEEL_NOTCHES = 30f

        fun lineOf(line: Int) = "[G]${chordlessLineOf(line)}"

        fun chordlessLineOf(line: Int) = "Paper boat number $line"

        /** One wrapping onto another row on a phone held upright alone, so that turning the phone changes every verse's height. */
        fun longLineOf(line: Int) = "${lineOf(line)} drifting slowly down the river"

        val TALL_LINE = "Paper boats are drifting down the river ".repeat(14).trim()
        val TALL_LINE_SONG = songWith(TALL_LINE)
        val TALL_TUNE = "{start_of_abc}\nX:1\nT:Tall tune\nM:4/4\nL:1/4\nK:G\n" + (1..18).joinToString("") { "GABc|d2B2|\n" } + "{end_of_abc}"
        val TALL_TUNE_SONG = songWith(TALL_TUNE)

        /** [block] between two verses. */
        private fun songWith(block: String) = songOf(listOf(listOf(1), listOf(2), (3..12).toList())) { if (it == 2) "@" else lineOf(it) }
            .replace("{start_of_verse}\n@\n{end_of_verse}", if (block.startsWith("{")) block else "{start_of_verse}\n$block\n{end_of_verse}")

        val SONG = songOf(::lineOf)
        val CHORDLESS_SONG = songOf(::chordlessLineOf)

        val LONG_SONG = songOf((1..LONG_LINES).chunked(LINES_IN_VERSE), ::longLineOf)

        private fun songOf(lineOf: (Int) -> String) = songOf(listOf((1..LINES).toList()), lineOf)

        private fun songOf(verses: List<List<Int>>, lineOf: (Int) -> String) = """
            {title: $TITLE}
            {artist: Campfire Tests}

        """.trimIndent() + verses.joinToString("") { verse -> "\n{start_of_verse}\n" + verse.joinToString("\n", transform = lineOf) + "\n{end_of_verse}\n" }
    }
}
