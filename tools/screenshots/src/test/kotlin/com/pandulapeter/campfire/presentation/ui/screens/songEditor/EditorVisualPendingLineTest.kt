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
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.resources.visual_type_the_words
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
 * A line of the editor's Visual pane exists only on the screen until its first character is typed: a new song's verse
 * is typed into from nothing, Enter at a section's last line starts a line that typing fills, and a line whose words are
 * all taken leaves the text rather than a blank line, its section filled again from its empty row.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualPendingLineTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `a new song’s first line is typed on Visual and saved`() = runPendingLineTest(NEW_SONG) {
        tap(emptyRow())
        typedLine().performTextInput("Hello")
        assertDrawn(hasContentDescription("Hello"))
        typedLine().performTextInput(" there")
        assertDrawn(hasContentDescription("Hello there"))
        save()
        assertEquals(listOf("Hello there"), verseOf(songFile().readText()))
    }

    @Test
    fun `Enter at the end of a section’s last line starts a line typing fills`() = runPendingLineTest(SONG) {
        startTyping(PLAIN_LINE)
        typedLine().performTextInputSelection(TextRange(FIELD_WORDS_START + PLAIN_LINE.length))
        typedLine().performKeyInput { pressKey(Key.Enter) }
        typedLine().performTextInput("Third line")
        assertDrawn(hasContentDescription("Third line"))
        save()
        assertEquals(listOf(VERSE_LINE, SECOND_LINE, PLAIN_LINE, "Third line"), verseOf(songFile().readText()))
    }

    @Test
    fun `Backspace on a new line goes on typing at the end of the line above`() = runPendingLineTest(SONG) {
        startTyping(PLAIN_LINE)
        typedLine().performTextInputSelection(TextRange(FIELD_WORDS_START + PLAIN_LINE.length))
        typedLine().performKeyInput { pressKey(Key.Enter) }
        typedLine().performKeyInput { pressKey(Key.Backspace) }
        typedLine().performTextInput("!")
        assertDrawn(hasContentDescription("$PLAIN_LINE!"))
        save()
        assertEquals(listOf(VERSE_LINE, SECOND_LINE, "$PLAIN_LINE!"), verseOf(songFile().readText()))
    }

    @Test
    fun `a line emptied and left leaves no blank line in the text`() = runPendingLineTest(SONG) {
        startTyping(PLAIN_LINE)
        typedLine().performTextReplacement("")
        typedLine().performKeyInput { pressKey(Key.Escape) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(typedField).fetchSemanticsNodes().isEmpty() }
        save()
        assertEquals(listOf(VERSE_LINE, SECOND_LINE), verseOf(songFile().readText()))
    }

    @Test
    fun `a section emptied is filled again from its empty row`() = runPendingLineTest(ONE_LINE_SONG) {
        startTyping(PLAIN_LINE)
        typedLine().performTextReplacement("")
        typedLine().performKeyInput { pressKey(Key.Escape) }
        assertDrawn(emptyRow())
        tap(emptyRow())
        typedLine().performTextInput("New words")
        assertDrawn(hasContentDescription("New words"))
        save()
        assertEquals(listOf("New words"), verseOf(songFile().readText()))
    }

    @Test
    fun `a paragraph’s first line emptied stays above the comment under it as it is typed again`() = runPendingLineTest(COMMENTED_SONG) {
        startTyping(PLAIN_LINE)
        typedLine().performTextReplacement("")
        assertTrue(typedLine().fetchSemanticsNode().boundsInRoot.top < commentTop())
        typedLine().performTextInput("New words")
        assertDrawn(hasContentDescription("New words"))
        assertTrue(typedLine().fetchSemanticsNode().boundsInRoot.top < commentTop())
        save()
        assertTrue("New words\n{comment: $COMMENT}\n$SECOND_LINE" in songFile().readText())
    }

    private fun AppTestScope.commentTop() = onNode(hasText(COMMENT) and !inSheet).fetchSemanticsNode().boundsInRoot.top

    private val typedField = hasSetTextAction() and isFocused() and !inSheet

    private fun AppTestScope.emptyRow() = hasText(string(Res.string.visual_type_the_words)) and hasClickAction() and !inSheet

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

    private fun runPendingLineTest(song: String, block: AppTestScope.() -> Unit) = runAppTest(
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

        /** The character the field of a line typed into holds before its words, which hears Backspace at their start. */
        const val FIELD_WORDS_START = 1
        const val TITLE = "Campfire pending line test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_pending_line.cho"
        const val VERSE_LINE = "[G]Paper boat on the river"
        const val SECOND_LINE = "[C]Drifting down to the sea"
        const val PLAIN_LINE = "Plain words"
        const val COMMENT = "Softly now"
        const val HEADER = "{title: $TITLE}\n{artist: Campfire Tests}\n\n"
        val SONG = "$HEADER{start_of_verse}\n$VERSE_LINE\n$SECOND_LINE\n$PLAIN_LINE\n{end_of_verse}\n"
        val ONE_LINE_SONG = "$HEADER{start_of_verse}\n$PLAIN_LINE\n{end_of_verse}\n"
        val COMMENTED_SONG = "$HEADER$PLAIN_LINE\n{comment: $COMMENT}\n$SECOND_LINE\n"

        /** As the app writes a new song. */
        val NEW_SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n{key: }\n{capo: 0}\n{tempo: 120}\n{time: 4/4}\n\n{start_of_verse}\n\n{end_of_verse}\n"
    }
}
