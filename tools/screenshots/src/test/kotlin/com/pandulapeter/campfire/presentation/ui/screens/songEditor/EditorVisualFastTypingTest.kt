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
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsConfiguration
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
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Nothing typed into the editor's Visual pane is lost to what comes between two of its frames: letters faster than the
 * pane is drawn (a text expander, a keyboard committing word by word, a slow phone catching up) all reach the line they
 * are meant for, the one a first letter writes, the one Enter starts, and the one left as its last word is taken.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualFastTypingTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `letters typed into a new line between two frames are all kept`() = runFastTypingTest(SONG) {
        startTyping(PLAIN_LINE)
        typedLine().performTextInputSelection(TextRange(FIELD_WORDS_START + PLAIN_LINE.length))
        typedLine().performKeyInput { pressKey(Key.Enter) }
        typeWithinFrame("burst typed line")
        assertDrawn(hasContentDescription("burst typed line"))
        typedLine().performTextInput("!")
        save()
        assertEquals(listOf(VERSE_LINE, SECOND_LINE, PLAIN_LINE, "burst typed line!"), verseOf(songFile().readText()))
    }

    @Test
    fun `lines typed with their Enter between two frames are each a line`() = runFastTypingTest(SONG) {
        startTyping(PLAIN_LINE)
        typedLine().performTextInputSelection(TextRange(FIELD_WORDS_START + PLAIN_LINE.length))
        typeWithinFrame("\nfirst new\nsecond")
        assertDrawn(hasContentDescription("second"))
        typedLine().performTextInput("!")
        save()
        assertEquals(listOf(VERSE_LINE, SECOND_LINE, PLAIN_LINE, "first new", "second!"), verseOf(songFile().readText()))
    }

    @Test
    fun `a line emptied and typed again between two frames holds what was typed`() = runFastTypingTest(SONG) {
        startTyping(PLAIN_LINE)
        val field = typedLine().fetchSemanticsNode().config
        runOnIdle {
            assertTrue(field[SemanticsActions.SetText].action?.invoke(AnnotatedString("")) == true)
            field.insert("new")
        }
        assertDrawn(hasContentDescription("new"))
        save()
        assertEquals(listOf(VERSE_LINE, SECOND_LINE, "new"), verseOf(songFile().readText()))
    }

    @Test
    fun `a sheet closing over what its last key wrote is gone as soon as one that wrote nothing`() = runFastTypingTest(SONG) {
        startTyping(PLAIN_LINE)
        typedLine().performTextInputSelection(TextRange(FIELD_WORDS_START + PLAIN_LINE.length))
        openChordSheet()
        val unchanged = framesToClose { pressBack() }
        typedLine()
        openChordSheet()
        onNode(hasSetTextAction() and inSheet).performTextInput("Am")
        val written = framesToClose { onNode(hasSetTextAction() and inSheet).performKeyInput { pressKey(Key.Enter) } }
        // The keys pressed over a sheet still sliding out are the sheet's, so it holds the line's typing up for no longer.
        assertTrue(written <= unchanged + 1, "The sheet that added a chord took $written frames to close and the one that did not $unchanged.")
        typedLine().performTextInput("!")
        save()
        assertEquals("$PLAIN_LINE![Am]", verseOf(songFile().readText()).last())
    }

    private fun AppTestScope.openChordSheet() {
        typedLine().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.K) } }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasSetTextAction() and inSheet).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
    }

    /** The frames from [close] until nothing of the sheet is left. */
    private fun AppTestScope.framesToClose(close: () -> Unit): Int {
        mainClock.autoAdvance = false
        try {
            close()
            var frames = 0
            while (onAllNodes(inSheet).fetchSemanticsNodes().isNotEmpty()) {
                assertTrue(frames < MAX_CLOSING_FRAMES, "The sheet did not close.")
                mainClock.advanceTimeByFrame()
                frames++
            }
            return frames
        } finally {
            mainClock.autoAdvance = true
            waitForIdle()
        }
    }

    /** Types [text] a letter at a time into the line typed into, without a frame between the letters. */
    private fun AppTestScope.typeWithinFrame(text: String) {
        val field = typedLine().fetchSemanticsNode().config
        runOnIdle { field.insert(text) }
        waitForIdle()
    }

    private fun SemanticsConfiguration.insert(text: String) = text.forEach { letter ->
        assertTrue(this[SemanticsActions.InsertTextAtCursor].action?.invoke(AnnotatedString(letter.toString())) == true)
    }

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

    /** Saves the working text and waits for the song's file to hold it. */
    private fun AppTestScope.save() {
        val before = songFile().readText()
        tap(hasContentDescription(string(Res.string.save)) and hasClickAction() and isEnabled() and !inSheet)
        waitForLibrary { songFile().readText() != before }
    }

    private fun AppTestScope.songFile() = File(library, SONG_PATH)

    /** The lines between the verse's start and end. */
    private fun verseOf(text: String) = text.lines().dropWhile { it != "{start_of_verse}" }.drop(1).takeWhile { it != "{end_of_verse}" }

    private fun runFastTypingTest(song: String, block: AppTestScope.() -> Unit) = runAppTest(
        libraryFiles = mapOf(SONG_PATH to song.encodeToByteArray()),
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
        block()
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val CHORD_INSET = 4f
        const val MAX_CLOSING_FRAMES = 200

        /** The character the field of a line typed into holds before its words, which hears Backspace at their start. */
        const val FIELD_WORDS_START = 1
        const val TITLE = "Campfire fast typing test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_fast_typing.cho"
        const val VERSE_LINE = "[G]Paper boat on the river"
        const val SECOND_LINE = "[C]Drifting down to the sea"
        const val PLAIN_LINE = "Plain words"
        const val HEADER = "{title: $TITLE}\n{artist: Campfire Tests}\n\n"
        val SONG = "$HEADER{start_of_verse}\n$VERSE_LINE\n$SECOND_LINE\n$PLAIN_LINE\n{end_of_verse}\n"
    }
}
