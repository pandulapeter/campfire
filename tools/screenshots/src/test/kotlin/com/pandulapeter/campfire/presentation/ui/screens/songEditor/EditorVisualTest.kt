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
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_section_edit
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.duplicate
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.setlists_move_up
import com.pandulapeter.campfire.presentation.resources.song_editor_section_chorus
import com.pandulapeter.campfire.presentation.resources.song_file_remove
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_chord
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.resources.visual_add_line
import com.pandulapeter.campfire.presentation.resources.visual_part_repeated
import com.pandulapeter.campfire.presentation.resources.visual_section_repeat
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.pickerChord
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The editor's Visual pane edits the song as it is drawn: a chord picked, added between letters, dragged along its line,
 * and removed; a section renamed, duplicated, recalled, moved with its tempo, and removed; a line added. Each is one
 * step of the editor's Undo, which takes it back.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `a chord is picked added moved and removed in place and each is undone`() = runVisualTest {
        val verseLine = hasContentDescription(VERSE_LINE)
        // A chord is picked: G at the line's start becomes A.
        onNode(verseLine).performTouchInput { click(Offset(CHORD_INSET, CHORD_INSET)) }
        tap(pickerChord("A") and inSheet)
        closeSheet()
        assertDrawn(hasContentDescription("[A]$VERSE_WORDS"))
        undo()
        assertDrawn(verseLine)

        // A chord is added on the chord row, over the words' last part.
        onNode(verseLine).performTouchInput { click(Offset(width * 0.8f, CHORD_INSET)) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.visual_add_chord)) and inSheet).fetchSemanticsNodes().isNotEmpty() }
        tap(pickerChord("C") and inSheet)
        closeSheet()
        assertDrawn(SemanticsMatcher("two chords") { node -> lineDescriptionOf(node).count { it == '[' } == 2 })
        undo()
        assertDrawn(verseLine)

        // A chord is dragged along its line, landing over a later syllable.
        onNode(verseLine).performTouchInput {
            down(Offset(CHORD_INSET, CHORD_INSET))
            (1..DRAG_STEPS).forEach { step -> moveTo(Offset(CHORD_INSET + (DROP_X - CHORD_INSET) * step / DRAG_STEPS, CHORD_INSET)) }
            up()
        }
        assertDrawn(SemanticsMatcher("the chord moved on") { node -> lineDescriptionOf(node).let { it.startsWith("Paper") && "[G]" in it } })
        undo()
        assertDrawn(verseLine)

        // A chord is removed.
        onNode(verseLine).performTouchInput { click(Offset(CHORD_INSET, CHORD_INSET)) }
        tap(hasContentDescription(string(Res.string.song_file_remove)) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        assertDrawn(hasText(VERSE_WORDS))
        undo()
        assertDrawn(verseLine)
    }

    @Test
    fun `words are typed into a line in place and Enter splits it and Backspace joins it and each is undone`() = runVisualTest {
        // Words typed before the chord's syllable leave the chord over it, and a run of typing is one undo step.
        onNode(hasContentDescription(VERSE_LINE)).performTouchInput { click(Offset(CHORD_INSET, height - CHORD_INSET)) }
        typedLine().performTextInput("Bi")
        typedLine().performTextInput("g ")
        assertDrawn(hasContentDescription("Big $VERSE_LINE"))
        undo()
        assertDrawn(hasContentDescription(VERSE_LINE))

        // Enter splits the line at the caret, the chord staying with its letters.
        typedLine().performTextInputSelection(TextRange(FIELD_WORDS_START + "Paper ".length))
        typedLine().performKeyInput { pressKey(Key.Enter) }
        assertDrawn(hasContentDescription("[G]Paper "))
        assertDrawn(hasContentDescription("boat on the river"))

        // Backspace at the start of the new line joins it back.
        typedLine().performTextInputSelection(TextRange(FIELD_WORDS_START))
        typedLine().performKeyInput { pressKey(Key.Backspace) }
        assertDrawn(hasContentDescription(VERSE_LINE))
        undo()
        assertDrawn(hasContentDescription("boat on the river"))
        undo()
        assertDrawn(hasContentDescription(VERSE_LINE))
    }

    @Test
    fun `one Backspace joins a line whose start the arrows took the caret to`() = runVisualTest {
        onNode(hasContentDescription(VERSE_LINE)).performTouchInput { click(Offset(CHORD_INSET, height - CHORD_INSET)) }
        typedLine().performTextInputSelection(TextRange(FIELD_WORDS_START + "Paper ".length))
        typedLine().performKeyInput { pressKey(Key.Enter) }
        assertDrawn(hasContentDescription("boat on the river"))
        typedLine().performKeyInput { repeat(2) { pressKey(Key.DirectionRight) } }
        typedLine().performKeyInput { repeat(2) { pressKey(Key.DirectionLeft) } }
        waitForIdle()
        typedLine().performKeyInput { pressKey(Key.Backspace) }
        assertDrawn(hasContentDescription(VERSE_LINE))
    }

    /** The line being typed into. */
    private fun AppTestScope.typedLine(): SemanticsNodeInteraction {
        val field = hasSetTextAction() and isFocused() and !inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(field).fetchSemanticsNodes().isNotEmpty() }
        return onNode(field)
    }

    @Test
    fun `a section is renamed duplicated recalled and removed in place and each is undone`() = runVisualTest {
        openSectionSheet(VERSE)
        onNode(hasSetTextAction() and hasText(VERSE) and inSheet).performTextReplacement(RENAMED_VERSE)
        closeSheet()
        assertDrawn(pencilOf(RENAMED_VERSE))
        undo()
        assertDrawn(pencilOf(VERSE))

        openSectionSheet(CHORUS)
        tapScrolled(hasText(string(Res.string.duplicate)) and hasClickAction() and inSheet)
        // It closes by itself, as the copy lands under it.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        assertEquals(2, onAllNodes(pencilOf(CHORUS)).fetchSemanticsNodes().size, "The chorus was not duplicated.")
        undo()
        assertEquals(1, onAllNodes(pencilOf(CHORUS)).fetchSemanticsNodes().size, "Undo did not take the copy away.")

        openSectionSheet(CHORUS)
        tapScrolled(hasText(string(Res.string.visual_section_repeat)) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        val recall = text(Res.string.visual_part_repeated, string(Res.string.song_editor_section_chorus))
        assertDrawn(pencilOf(recall))
        undo()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(pencilOf(recall)).fetchSemanticsNodes().isEmpty() }

        openSectionSheet(CHORUS)
        tap(hasContentDescription(string(Res.string.song_file_remove)) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(pencilOf(CHORUS)).fetchSemanticsNodes().isEmpty() }
        undo()
        assertDrawn(pencilOf(CHORUS))
    }

    @Test
    fun `a section moved takes its tempo with it and Undo puts it back`() = runVisualTest {
        moveChorusUp()
        assertTrue(top(pencilOf(CHORUS)) < top(pencilOf(VERSE)), "The chorus was not moved up.")
        undo()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { top(pencilOf(VERSE)) < top(pencilOf(CHORUS)) }

        moveChorusUp()
        save()
        val moved = songFile().readText()
        // The chorus opens the song now, so its tempo is the header's, and the verse keeps the one it was sung in.
        assertTrue(moved.indexOf("{tempo: 120}") in 0 until moved.indexOf("{start_of_chorus"), moved)
        assertTrue(moved.indexOf("{start_of_chorus") < moved.indexOf("{start_of_verse"), moved)
        assertTrue("{tempo: 90}\n{start_of_verse" in moved, moved)
    }

    private fun AppTestScope.moveChorusUp() {
        openSectionSheet(CHORUS)
        tapScrolled(hasText(string(Res.string.setlists_move_up)) and hasClickAction() and inSheet)
        closeSheet()
    }

    private fun AppTestScope.top(matcher: SemanticsMatcher) = onNode(matcher).fetchSemanticsNode().boundsInRoot.top

    @Test
    fun `a line is added under a section and Undo takes it away`() = runVisualTest {
        val addLine = hasText(string(Res.string.visual_add_line)) and hasClickAction() and !inSheet
        onAllNodes(addLine)[0].performScrollTo()
        onAllNodes(addLine)[0].performTouchInput { click() }
        // Typed straight into the song, no sheet asking for the words first.
        val field = hasSetTextAction() and isFocused() and !inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(field).fetchSemanticsNodes().isNotEmpty() }
        onNode(field).performTextInput(NEW_LINE)
        onNode(field).performKeyInput { pressKey(Key.Escape) }
        assertDrawn(hasContentDescription(NEW_LINE))
        undo()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(NEW_LINE)).fetchSemanticsNodes().isEmpty() }
    }

    private fun runVisualTest(block: AppTestScope.() -> Unit) = runAppTest(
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

    private fun AppTestScope.pencilOf(title: String) = hasContentDescription(text(Res.string.backing_section_edit, title)) and hasClickAction()

    private fun AppTestScope.openSectionSheet(title: String) {
        onAllNodes(pencilOf(title))[0].performScrollTo()
        onAllNodes(pencilOf(title))[0].performTouchInput { click() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.duplicate)) and inSheet).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun AppTestScope.tapScrolled(matcher: SemanticsMatcher) {
        onNode(matcher).performScrollTo()
        tap(matcher)
    }

    private fun AppTestScope.closeSheet() {
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
    }

    private fun AppTestScope.assertDrawn(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(matcher and !inSheet).fetchSemanticsNodes().isNotEmpty() }

    /** The editor's Undo, by its shortcut, reaching every window root as a keyboard would whichever holds the focus. */
    private fun AppTestScope.undo() {
        onAllNodes(isRoot()).fetchSemanticsNodes().indices.forEach { root ->
            onAllNodes(isRoot())[root].performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Z) } }
        }
        waitForIdle()
    }

    /** Saves the working text and waits for the song's file to hold it. */
    private fun AppTestScope.save() {
        val before = songFile().readText()
        val saveButton = hasContentDescription(string(Res.string.save)) and hasClickAction() and !inSheet
        tap(saveButton)
        waitForLibrary { songFile().readText() != before }
        waitForEditorSaved()
    }

    private fun AppTestScope.songFile() = File(library, SONG_PATH)

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val CHORD_INSET = 4f

        /** The character the field of a line typed into holds before its words, which hears Backspace at their start. */
        const val FIELD_WORDS_START = 1

        /** Over the verse's second word, well inside its words at any font. */
        const val DROP_X = 60f
        const val DRAG_STEPS = 10
        const val TITLE = "Campfire visual test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual.cho"
        const val VERSE = "Paper"
        const val RENAMED_VERSE = "Harbour"
        const val CHORUS = "Ember"
        const val VERSE_WORDS = "Paper boat on the river"
        const val VERSE_LINE = "[G]$VERSE_WORDS"
        const val NEW_LINE = "Down to the sea"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {tempo: 90}

            {start_of_verse: $VERSE}
            $VERSE_LINE
            {end_of_verse}

            {tempo: 120}
            {start_of_chorus: $CHORUS}
            [Am]Hold on to the [F]ember
            {end_of_chorus}

        """.trimIndent()

        fun lineDescriptionOf(node: SemanticsNode) =
            node.config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull().orEmpty()
                .takeIf { "Paper" in it }.orEmpty()
    }
}
