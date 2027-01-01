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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.song_editor_section_chorus
import com.pandulapeter.campfire.presentation.resources.song_editor_undo
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.resources.visual_section
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.fail

/**
 * Typing into a line of the editor's Visual pane hands the editor its keys back once it ends, and ends where an Undo
 * takes away the line it went on in, an empty line being typed into among them.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualTypingTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `after Escape ends the typing the editor’s Undo key takes the words back`() = runTypingTest {
        startTyping(VERSE_LINE)
        typedLine().performTextInput("Big ")
        assertDrawn(hasContentDescription("Big $VERSE_LINE"))
        typedLine().performKeyInput { pressKey(Key.Escape) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(typedField).fetchSemanticsNodes().isEmpty() }
        // Sent where the focus now is, as a keyboard's key goes.
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Z) } }
        assertDrawn(hasContentDescription(VERSE_LINE))
    }

    @Test
    fun `the editor’s keys are heard after its Undo button took back the only change`() = runTypingTest {
        startTyping(VERSE_LINE)
        typedLine().performTextInput("Big ")
        typedLine().performKeyInput { pressKey(Key.Escape) }
        assertDrawn(hasContentDescription("Big $VERSE_LINE"))
        // A press of the mouse, which leaves the focus on the button, as a finger does not.
        onNode(hasContentDescription(string(Res.string.song_editor_undo))).performMouseInput { click() }
        assertDrawn(hasContentDescription(VERSE_LINE))
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { withKeyDown(Key.ShiftLeft) { pressKey(Key.Z) } } }
        assertDrawn(hasContentDescription("Big $VERSE_LINE"))
    }

    @Test
    fun `a chord’s name typed in brackets becomes the chord and Undo gives its letters back`() = runTypingTest {
        startTyping(VERSE_LINE)
        typedLine().performTextInputSelection(TextRange(FIELD_WORDS_START + "Paper ".length))
        "[Am7]blue ".forEach { typedLine().performTextInput(it.toString()) }
        assertDrawn(hasContentDescription("[G]Paper [Am7]blue boat on the river"))
        typedLine().performKeyInput { pressKey(Key.Escape) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(typedField).fetchSemanticsNodes().isEmpty() }
        repeat(2) { onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Z) } } }
        assertDrawn(hasContentDescription("[G]Paper [Am7boat on the river"))
    }

    @Test
    fun `a line goes on being typed into where its first words make it a chord row`() = runTypingTest {
        startTyping(SECOND_LINE)
        typedLine().performTextInputSelection(TextRange(FIELD_WORDS_START + "Drifting down to the sea".length))
        typedLine().performKeyInput { pressKey(Key.Enter) }
        "[Am] - oh".forEach {
            typedLine().performTextInput(it.toString())
            waitForIdle()
        }
        assertDrawn(hasContentDescription("[Am] - oh"))
    }

    @Test
    fun `a touch on another line goes on typing there and keeps the letters typed next`() = runTypingTest {
        startTyping(VERSE_LINE)
        // Pressed and released on frames of their own, as a finger is: the row under the line typed into, gone at the
        // press, would move the next line from under the finger before its release.
        onNode(hasContentDescription(SECOND_LINE)).performTouchInput { down(Offset(CHORD_INSET, height - CHORD_INSET)) }
        waitForIdle()
        onRoot().performTouchInput { up() }
        typedLine().performTextInput("Slowly ")
        assertDrawn(hasContentDescription("Slowly $SECOND_LINE"))
        assertDrawn(hasContentDescription(VERSE_LINE))
    }

    @Test
    fun `Undo of a line split ends the typing rather than moving it into the next line`() = runTypingTest {
        startTyping(VERSE_LINE)
        typedLine().performTextInputSelection(TextRange(FIELD_WORDS_START + "Paper ".length))
        typedLine().performKeyInput { pressKey(Key.Enter) }
        assertDrawn(hasContentDescription("boat on the river"))
        typedLine()
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Z) } }
        assertDrawn(hasContentDescription(VERSE_LINE))
        waitForIdle()
        onAllNodes(typedField).fetchSemanticsNodes().singleOrNull()?.let { field ->
            fail("The line after the one split is typed into after Undo: ${field.config}")
        }
        assertDrawn(hasContentDescription(SECOND_LINE))
    }

    @Test
    fun `Undo of a section added while its empty line is typed into leaves the editor its keys`() = runTypingTest {
        startTyping(VERSE_LINE)
        typedLine().performTextInput("Big ")
        assertDrawn(hasContentDescription("Big $VERSE_LINE"))
        typedLine().performKeyInput { pressKey(Key.Escape) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(typedField).fetchSemanticsNodes().isEmpty() }
        onAllNodes(hasContentDescription(string(Res.string.visual_add_here)) and hasClickAction() and !inSheet and !inMenu).onLast().performScrollTo().performClick()
        waitForIdle()
        tap(hasText(string(Res.string.visual_section)) and hasClickAction() and inMenu)
        tap(hasText(string(Res.string.song_editor_section_chorus)) and hasClickAction() and inMenu)
        typedLine()
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Z) } }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(typedField).fetchSemanticsNodes().isEmpty() }
        // The second Undo is heard only where the focus went back to the editor as the empty line went.
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Z) } }
        assertDrawn(hasContentDescription(VERSE_LINE))
    }

    private val inMenu = hasAnyAncestor(isPopup())

    private val typedField = hasSetTextAction() and isFocused() and !inSheet

    /** Starts typing into the line drawn as [line], at the start of its words. */
    private fun AppTestScope.startTyping(line: String) {
        onNode(hasContentDescription(line)).performTouchInput { click(Offset(CHORD_INSET, height - CHORD_INSET)) }
        typedLine()
    }

    /** The line being typed into. */
    private fun AppTestScope.typedLine(): SemanticsNodeInteraction {
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(typedField).fetchSemanticsNodes().isNotEmpty() }
        return onNode(typedField)
    }

    private fun AppTestScope.assertDrawn(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(matcher and !inSheet).fetchSemanticsNodes().isNotEmpty() }

    private fun runTypingTest(block: AppTestScope.() -> Unit) = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
        assertDrawn(hasContentDescription(VERSE_LINE))
        block()
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val CHORD_INSET = 4f

        /** The character the field of a line typed into holds before its words, which hears Backspace at their start. */
        const val FIELD_WORDS_START = 1
        const val TITLE = "Campfire visual typing test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_typing.cho"
        const val VERSE_LINE = "[G]Paper boat on the river"
        const val SECOND_LINE = "[C]Drifting down to the sea"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}

            {start_of_verse}
            $VERSE_LINE
            $SECOND_LINE
            {end_of_verse}

        """.trimIndent()
    }
}
