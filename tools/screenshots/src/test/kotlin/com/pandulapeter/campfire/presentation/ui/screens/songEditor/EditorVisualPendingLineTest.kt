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
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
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
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_chord
import com.pandulapeter.campfire.presentation.resources.song_file_remove
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.resources.visual_type_the_words
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.pickerChord
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.suggestedChord
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A line of the editor's Visual pane exists only on the screen until its first character is typed: a new song's verse
 * is typed into from nothing, Enter at a section's last line starts a line that typing fills, and a line whose words are
 * all taken leaves the text rather than a blank line, its section filled again from its empty row. Chord under the empty line
 * starts it with a chord instead, for a row of chords alone.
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

    /** Both have the room of a chord row over them, though neither holds a chord. */
    @Test
    fun `the words typed into an empty section stand where its hint stood`() = runPendingLineTest(NEW_SONG) {
        assertDrawn(emptyRow())
        val hint = onNode(emptyRow()).fetchSemanticsNode().boundsInRoot
        tap(emptyRow())
        val field = typedLine().fetchSemanticsNode().boundsInRoot
        assertEquals(hint.top, field.top, 1f)
        assertEquals(hint.height, field.height, 1f)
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

    @Test
    fun `a row of chords is made over a song’s first line with Chord alone`() = runPendingLineTest(SONG) {
        startLineOver(VERSE_LINE)
        tap(chordAction())
        tap(suggestedChord("C") and inSheet)
        waitForSheetClosed()
        assertDrawn(hasContentDescription("[C]"))
        // Typing goes on in the line written, so the next chord is one press away.
        typedLine()
        tap(chordAction())
        tap(suggestedChord("G") and inSheet)
        waitForSheetClosed()
        save()
        val verse = verseOf(songFile().readText())
        assertEquals(listOf("C", "G"), Regex("\\[(.+?)]").findAll(verse.first()).map { it.groupValues[1] }.toList())
        assertEquals(listOf(VERSE_LINE, SECOND_LINE, PLAIN_LINE), verse.drop(1))
    }

    @Test
    fun `words typed after a line’s first chord are sung from it`() = runPendingLineTest(SONG) {
        startLineOver(VERSE_LINE)
        tap(chordAction())
        tap(suggestedChord("C") and inSheet)
        waitForSheetClosed()
        typedLine().performTextInput("Hello")
        typedLine().performTextInput(" there")
        save()
        assertEquals(listOf("[C]Hello there", VERSE_LINE, SECOND_LINE, PLAIN_LINE), verseOf(songFile().readText()))
    }

    @Test
    fun `a press beside the chords of a line of chords alone types its words and one on a chord opens it`() = runPendingLineTest(CHORDS_SONG) {
        onNode(hasContentDescription("[G]")).performTouchInput { click(Offset(CHORD_INSET, CHORD_INSET)) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.song_file_remove)) and inSheet).fetchSemanticsNodes().isNotEmpty() }
        pressBack()
        waitForSheetClosed()
        onNode(hasContentDescription("[G]")).performTouchInput { click(Offset(width / 2f, height / 2f)) }
        typedLine().performTextInput("Hello")
        assertDrawn(hasContentDescription("[G]Hello"))
        save()
        assertEquals(listOf("[G]Hello", PLAIN_LINE), verseOf(songFile().readText()))
    }

    @Test
    fun `the caret of a line of chords alone stands under the chord its words go after`() = runPendingLineTest(CHORD_ROW_SONG) {
        onNode(hasContentDescription("[G][C]")).performTouchInput { click(Offset(width / 2f, height / 2f)) }
        typedLine()
        val before = caretLeft()
        typedLine().performTextInput("i")
        val after = caretLeft()
        // The letter's own width apart, both under the second chord.
        assertTrue(before > CHORD_INSET && after - before in 1..LETTER_WIDTH, "The caret went from $before to $after as a letter was typed.")
    }

    @Test
    fun `brackets typed into an empty line are seen until they make a chord`() = runPendingLineTest(SONG) {
        startLineOver(VERSE_LINE)
        typedLine().performTextInput("[")
        assertDrawn(hasContentDescription("["))
        typedLine().performTextInput("G")
        assertDrawn(hasContentDescription("[G"))
        typedLine().performTextInput("]")
        assertDrawn(hasContentDescription("[G]"))
        save()
        assertEquals(listOf("[G]", VERSE_LINE, SECOND_LINE, PLAIN_LINE), verseOf(songFile().readText()))
    }

    @Test
    fun `a pair of brackets filled in afterwards makes the chord as the line is left`() = runPendingLineTest(SONG) {
        startLineOver(VERSE_LINE)
        typedLine().performTextInput("[]")
        typedLine().performTextInputSelection(TextRange(FIELD_WORDS_START + 1))
        typedLine().performTextInput("Am")
        typedLine().performTextInput("7")
        assertDrawn(hasContentDescription("[Am7]"))
        typedLine().performKeyInput { pressKey(Key.Escape) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(typedField).fetchSemanticsNodes().isEmpty() }
        save()
        assertEquals(listOf("[Am7]", VERSE_LINE, SECOND_LINE, PLAIN_LINE), verseOf(songFile().readText()))
    }

    @Test
    fun `brackets filled in make the chord as another line is pressed`() = runPendingLineTest(SONG) {
        startTyping(PLAIN_LINE)
        typeChordIntoBrackets(at = "Plain ".length)
        onNode(hasContentDescription(SECOND_LINE)).performTouchInput { click(Offset(CHORD_INSET, height - CHORD_INSET)) }
        assertDrawn(hasContentDescription("Plain [Am7]words"))
        typeChordIntoBrackets(at = 0)
        onNode(hasContentDescription(VERSE_LINE)).performTouchInput { click(Offset(CHORD_INSET, height - CHORD_INSET)) }
        save()
        assertEquals(listOf(VERSE_LINE, "[Am7][C]Drifting down to the sea", "Plain [Am7]words"), verseOf(songFile().readText()))
    }

    @Test
    fun `a chord pressed beside brackets filled in is the one opened`() = runPendingLineTest(TWO_CHORDS_SONG) {
        startTyping("Paper boat [C]home")
        typeChordIntoBrackets(at = 0)
        val chordLeft = letterLeft("[Am7]Paper boat ")
        onNode(typedField).performMouseInput {
            moveTo(Offset(chordLeft + CHORD_INSET, CHORD_INSET))
            press()
            advanceEventTime(PRESS_MILLIS)
            release()
            exit()
        }
        tap(pickerChord("D") and inSheet)
        pressBack()
        waitForSheetClosed()
        save()
        assertEquals(listOf("&#91;Am7&#93;Paper boat [D]home"), verseOf(songFile().readText()))
    }

    @Test
    fun `a chord sheet closed with nothing picked goes on typing in the empty line`() = runPendingLineTest(SONG) {
        startLineOver(VERSE_LINE)
        tap(chordAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isNotEmpty() }
        assertNothingTypedInto()
        pressBack()
        waitForSheetClosed()
        typedLine().performTextInput("New first")
        assertDrawn(hasContentDescription("New first"))
        save()
        assertEquals(listOf("New first", VERSE_LINE, SECOND_LINE, PLAIN_LINE), verseOf(songFile().readText()))
    }

    @Test
    fun `the only chord of a line removed again leaves no blank line`() = runPendingLineTest(SONG) {
        startLineOver(VERSE_LINE)
        tap(chordAction())
        tap(pickerChord("D") and inSheet)
        assertDrawn(hasContentDescription("[D]"))
        // The empty line is the one written, never drawn beside it.
        assertNothingTypedInto()
        tap(hasContentDescription(string(Res.string.song_file_remove)) and hasClickAction() and inSheet)
        waitForSheetClosed()
        // Nor does typing move on to the line that took its place.
        assertNothingTypedInto()
        startTyping(PLAIN_LINE)
        typedLine().performTextReplacement("Other words")
        save()
        assertEquals(listOf(VERSE_LINE, SECOND_LINE, "Other words"), verseOf(songFile().readText()))
    }

    @Test
    fun `a section with no line is opened with a chord`() = runPendingLineTest(NEW_SONG) {
        tap(emptyRow())
        typedLine()
        tap(chordAction())
        tap(suggestedChord("G") and inSheet)
        waitForSheetClosed()
        save()
        assertEquals(listOf("[G]"), verseOf(songFile().readText()))
    }

    /** Enter at the start of the line drawn as [line], which starts an empty one over it. */
    private fun AppTestScope.startLineOver(line: String) {
        startTyping(line)
        typedLine().performTextInputSelection(TextRange(FIELD_WORDS_START))
        typedLine().performKeyInput { pressKey(Key.Enter) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.visual_add)) and hasClickAction() and !inSheet).fetchSemanticsNodes().isEmpty() }
    }

    /** How far from the line's start the caret is drawn: the one column of its words' row filled from top to bottom, as the caret blinks on. */
    private fun AppTestScope.caretLeft(): Int {
        repeat(BLINK_STEPS) {
            val bounds = typedLine().fetchSemanticsNode().boundsInRoot
            val bottom = bounds.bottom.toInt() - CARET_BOTTOM
            val pixels = captureWindow().toPixelMap(startX = bounds.left.toInt(), startY = bottom - CARET_HEIGHT, width = bounds.width.toInt(), height = CARET_HEIGHT)
            val background = pixels[pixels.width - 1, 0]
            (0 until pixels.width).firstOrNull { x -> (0 until CARET_HEIGHT).all { y -> pixels[x, y] != background } }?.let { return it }
            mainClock.advanceTimeBy(BLINK_STEP_MILLIS)
        }
        error("No caret was drawn.")
    }

    /** Brackets typed [at] a letter of the line typed into, a chord's name then typed between them, where the caret stays. */
    private fun AppTestScope.typeChordIntoBrackets(at: Int) {
        typedLine().performTextInputSelection(TextRange(FIELD_WORDS_START + at))
        typedLine().performTextInput("[]")
        typedLine().performTextInputSelection(TextRange(FIELD_WORDS_START + at + 1))
        typedLine().performTextInput("Am7")
        waitForIdle()
    }

    /** How far from its start the letter after [words] stands in the line typed into. */
    private fun AppTestScope.letterLeft(words: String): Float {
        val layouts = mutableListOf<TextLayoutResult>()
        val _ = typedLine().fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.single().getHorizontalPosition(FIELD_WORDS_START + words.length, usePrimaryDirection = true)
    }

    private fun AppTestScope.chordAction() = hasText(string(Res.string.song_editor_insert_chord)) and hasClickAction() and !inSheet

    private fun AppTestScope.waitForSheetClosed() = waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }

    private fun AppTestScope.assertNothingTypedInto() {
        waitForIdle()
        onAllNodes(hasSetTextAction() and !inSheet).assertCountEquals(0)
        onAllNodes(chordAction()).assertCountEquals(0)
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
        const val LETTER_WIDTH = 10
        const val CARET_HEIGHT = 10
        const val CARET_BOTTOM = 8
        const val PRESS_MILLIS = 200L
        const val BLINK_STEPS = 20
        const val BLINK_STEP_MILLIS = 100L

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
        val TWO_CHORDS_SONG = "$HEADER{start_of_verse}\nPaper boat [C]home\n{end_of_verse}\n"
        val CHORDS_SONG = "$HEADER{start_of_verse}\n[G]\n$PLAIN_LINE\n{end_of_verse}\n"
        val CHORD_ROW_SONG = "$HEADER{start_of_verse}\n[G][C]\n$PLAIN_LINE\n{end_of_verse}\n"
        val ONE_LINE_SONG = "$HEADER{start_of_verse}\n$PLAIN_LINE\n{end_of_verse}\n"
        val COMMENTED_SONG = "$HEADER$PLAIN_LINE\n{comment: $COMMENT}\n$SECOND_LINE\n"

        /** As the app writes a new song. */
        val NEW_SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n{key: }\n{capo: 0}\n{tempo: 120}\n{time: 4/4}\n\n{start_of_verse}\n\n{end_of_verse}\n"
    }
}
