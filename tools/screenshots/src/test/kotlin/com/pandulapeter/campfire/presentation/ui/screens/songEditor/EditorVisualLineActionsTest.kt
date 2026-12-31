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
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_bar_more
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.setlists_move_up
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme_color_red
import com.pandulapeter.campfire.presentation.resources.song_editor_format_bold
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_chord
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_text_color
import com.pandulapeter.campfire.presentation.resources.song_editor_section_chorus
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_chord
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.resources.visual_delete_line
import com.pandulapeter.campfire.presentation.resources.visual_duplicate_line
import com.pandulapeter.campfire.presentation.resources.visual_new_section_here
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The actions under the line typed into on the editor's Visual pane: Chord adds a chord at the caret, typing going on
 * in the line once its sheet closes (Ctrl + K opens it too, on the chord already at the caret where there is one); More's New section from here cuts the part before the line
 * (Ctrl + Enter into one of the part's own kind); More's Delete line takes the line with its chords, typing going on in
 * the line above; Move up and Move down (Ctrl + Shift + Up and Down) move the line, into the next part at its part's
 * edge, typing going on in it; a line written over several is typed into as it reads, written on one line; and More's
 * Bold (Ctrl + B, I, and U too) sets the words selected, else the line, and its Text color wraps the line in a colour.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualLineActionsTest {

    private val inSheet = hasAnyAncestor(isDialog())
    private val inMenu = hasAnyAncestor(isPopup())

    @Test
    fun `Chord adds a chord at the caret and typing goes on once its sheet closes`() = runLineActionsTest {
        startTyping(PLAIN_LINE)
        typedLine().performTextInputSelection(TextRange(FIELD_WORDS_START + "Plain ".length))
        tap(action(Res.string.song_editor_insert_chord))
        pickTypedChord("D")
        assertDrawn(hasContentDescription("Plain [D]words"))
        typedLine()
        save()
        assertEquals(listOf(VERSE_LINE, SECOND_LINE, "Plain [D]words"), linesOf(songFile().readText(), "verse"))
    }

    @Test
    fun `Ctrl + K opens the chord sheet at the caret`() = runLineActionsTest {
        startTyping(PLAIN_LINE)
        typedLine().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.K) } }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.visual_add_chord)) and inSheet).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `Ctrl + K at a chord opens that chord which is renamed rather than joined by another`() = runLineActionsTest {
        startTyping(SECOND_LINE)
        typedLine().performTextInputSelection(TextRange(FIELD_WORDS_START))
        typedLine().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.K) } }
        pickTypedChord("Dm")
        typedLine()
        save()
        assertEquals(listOf(VERSE_LINE, "[Dm]Drifting down to the sea", PLAIN_LINE), linesOf(songFile().readText(), "verse"))
    }

    @Test
    fun `Tab goes on in the next line and Shift + Tab in the one before and neither writes white space`() = runLineActionsTest {
        startTyping(SECOND_LINE)
        typedLine().performKeyInput { pressKey(Key.Tab) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(typedField and hasText(PLAIN_LINE, substring = true)).fetchSemanticsNodes().isNotEmpty() }
        typedLine().performTextInput("So ")
        typedLine().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) } }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(typedField and hasText("Drifting", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        typedLine().performTextInput("Now ")
        save()
        assertEquals(listOf(VERSE_LINE, "Now $SECOND_LINE", "So $PLAIN_LINE"), linesOf(songFile().readText(), "verse"))
    }

    @Test
    fun `Tab in the song’s last line leaves it as it was`() = runLineActionsTest {
        startTyping(PLAIN_LINE)
        typedLine().performKeyInput { pressKey(Key.Tab) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(typedField).fetchSemanticsNodes().isEmpty() }
        assertDrawn(hasContentDescription(PLAIN_LINE))
    }

    @Test
    fun `Escape closes the line’s menu first and only the next one ends the typing`() = runLineActionsTest {
        startTyping(SECOND_LINE)
        val entry = openLineMenu()
        typedLine().performKeyInput { pressKey(Key.Escape) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(entry).fetchSemanticsNodes().isEmpty() }
        waitForIdle()
        assertEquals(1, onAllNodes(typedField).fetchSemanticsNodes().size, "Escape ended the typing under the open menu.")
        typedLine().performKeyInput { pressKey(Key.Escape) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(typedField).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun `a press outside the line’s menu only closes the menu`() = runLineActionsTest {
        startTyping(SECOND_LINE)
        val entry = openLineMenu()
        // Below the song, where nothing is drawn: a press there ends the typing once no menu is up.
        onAllNodes(isRoot()).onFirst().performTouchInput { click(Offset(centerX, bottom - 4f)) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(entry).fetchSemanticsNodes().isEmpty() }
        waitForIdle()
        assertEquals(1, onAllNodes(typedField).fetchSemanticsNodes().size, "The press closing the menu ended the typing.")
    }

    /** Opens the More menu of the line typed into, answering its Delete line entry. */
    private fun AppTestScope.openLineMenu(): SemanticsMatcher {
        tap(action(Res.string.backing_bar_more))
        val entry = hasText(string(Res.string.visual_delete_line)) and hasClickAction() and inMenu
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(entry).fetchSemanticsNodes().isNotEmpty() }
        return entry
    }

    @Test
    fun `New section from here cuts the part before the line typed into`() = runLineActionsTest {
        startTyping(SECOND_LINE)
        tap(action(Res.string.backing_bar_more))
        tap(hasText(string(Res.string.visual_new_section_here)) and hasClickAction() and inMenu)
        tap(hasText(string(Res.string.song_editor_section_chorus)) and hasClickAction() and inMenu)
        typedLine()
        save()
        val text = songFile().readText()
        assertEquals(listOf(VERSE_LINE), linesOf(text, "verse"))
        assertEquals(listOf(SECOND_LINE, PLAIN_LINE), linesOf(text, "chorus"))
    }

    @Test
    fun `Delete line takes the line with its chords and typing goes on above`() = runLineActionsTest {
        startTyping(SECOND_LINE)
        tap(action(Res.string.backing_bar_more))
        tap(hasText(string(Res.string.visual_delete_line)) and hasClickAction() and inMenu)
        typedLine()
        save()
        assertEquals(listOf(VERSE_LINE, PLAIN_LINE), linesOf(songFile().readText(), "verse"))
    }

    @Test
    fun `Duplicate line writes the line again under it and typing goes on in the copy`() = runLineActionsTest {
        startTyping(SECOND_LINE)
        tap(action(Res.string.backing_bar_more))
        tap(hasText(string(Res.string.visual_duplicate_line)) and hasClickAction() and inMenu)
        // Drawn twice before anything is typed, so that what follows goes into the copy.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(SECOND_LINE) and !inSheet and !inMenu).fetchSemanticsNodes().size == 2 }
        typedLine().performTextInput("Now ")
        save()
        assertEquals(listOf(VERSE_LINE, SECOND_LINE, "Now $SECOND_LINE", PLAIN_LINE), linesOf(songFile().readText(), "verse"))
    }

    @Test
    fun `Move up passes the line above with its chords and typing goes on in it`() = runLineActionsTest {
        startTyping(SECOND_LINE)
        tap(hasContentDescription(string(Res.string.setlists_move_up)) and hasClickAction() and !inSheet and !inMenu)
        typedLine().performTextInput("Now ")
        save()
        assertEquals(listOf("Now [C]Drifting down to the sea", VERSE_LINE, PLAIN_LINE), linesOf(songFile().readText(), "verse"))
    }

    @Test
    fun `Ctrl + Shift + Down moves a part’s last line into the next part`() = runLineActionsTest(TWO_PARTS) {
        startTyping(PLAIN_LINE)
        typedLine().performKeyInput { withKeyDown(Key.CtrlLeft) { withKeyDown(Key.ShiftLeft) { pressKey(Key.DirectionDown) } } }
        typedLine()
        save()
        val text = songFile().readText()
        assertEquals(listOf(VERSE_LINE, SECOND_LINE), linesOf(text, "verse"))
        assertEquals(listOf(PLAIN_LINE, CHORUS_LINE), linesOf(text, "chorus"))
    }

    @Test
    fun `Ctrl + Enter cuts the part before the line typed into into one of its own kind`() = runLineActionsTest {
        startTyping(SECOND_LINE)
        typedLine().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Enter) } }
        typedLine()
        save()
        val text = songFile().readText()
        assertEquals(listOf(VERSE_LINE), linesOf(text, "verse"))
        assertEquals(listOf(SECOND_LINE, PLAIN_LINE), linesOf(text.substringAfter("{end_of_verse}"), "verse"))
    }

    @Test
    fun `a line written over several is typed into as it reads and written on one line`() = runLineActionsTest(CONTINUED) {
        startTyping("[G]Paper boat on the river")
        typedLine().performTextInput("Now ")
        save()
        assertEquals(listOf("Now [G]Paper boat on the river", SECOND_LINE), linesOf(songFile().readText(), "verse"))
    }

    @Test
    fun `More’s Bold sets the words selected and Ctrl + I with nothing selected the whole line`() = runLineActionsTest {
        startTyping(PLAIN_LINE)
        typedLine().performTextInputSelection(TextRange(FIELD_WORDS_START + "Plain ".length, FIELD_WORDS_START + PLAIN_LINE.length))
        tap(action(Res.string.backing_bar_more))
        tap(hasText(string(Res.string.song_editor_format_bold)) and hasClickAction() and inMenu)
        typedLine().performTextInputSelection(TextRange(FIELD_WORDS_START))
        typedLine().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.I) } }
        save()
        assertEquals(listOf(VERSE_LINE, SECOND_LINE, "<i>Plain <b>words</b></i>"), linesOf(songFile().readText(), "verse"))
    }

    @Test
    fun `More’s Text color wraps the line in the colour picked`() = runLineActionsTest {
        startTyping(SECOND_LINE)
        tap(action(Res.string.backing_bar_more))
        tap(hasText(string(Res.string.song_editor_insert_text_color)) and hasClickAction() and inMenu)
        tap(hasText(string(Res.string.settings_user_interface_theme_color_red)) and hasClickAction() and inMenu)
        typedLine()
        save()
        assertEquals(listOf(VERSE_LINE, "{textcolour: red}", SECOND_LINE, "{textcolour}", PLAIN_LINE), linesOf(songFile().readText(), "verse"))
    }

    private val typedField = hasSetTextAction() and isFocused() and !inSheet

    /** An action under the line, named in words or, where the row has no room for its name, by its icon. */
    private fun AppTestScope.action(label: StringResource) =
        (hasText(string(label)) or hasContentDescription(string(label))) and hasClickAction() and !inSheet and !inMenu

    /** Writes [name] through the chord sheet's typed name, Enter writing it and closing the sheet. */
    private fun AppTestScope.pickTypedChord(name: String) {
        val field = hasSetTextAction() and inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(field).fetchSemanticsNodes().isNotEmpty() }
        onNode(field).performScrollTo()
        onNode(field).performTextReplacement(name)
        onNode(field).performKeyInput { pressKey(Key.Enter) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
    }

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

    /** The lines of the [environment] section of [text]. */
    private fun linesOf(text: String, environment: String) =
        text.lines().dropWhile { it != "{start_of_$environment}" }.drop(1).takeWhile { it != "{end_of_$environment}" }

    private fun runLineActionsTest(song: String = SONG, block: AppTestScope.() -> Unit) = runAppTest(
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
        const val TITLE = "Campfire line actions test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_line_actions.cho"
        const val VERSE_LINE = "[G]Paper boat on the river"
        const val SECOND_LINE = "[C]Drifting down to the sea"
        const val PLAIN_LINE = "Plain words"
        val SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n\n{start_of_verse}\n$VERSE_LINE\n$SECOND_LINE\n$PLAIN_LINE\n{end_of_verse}\n"
        const val CHORUS_LINE = "[D]Sing it loud"
        val TWO_PARTS = "$SONG\n{start_of_chorus}\n$CHORUS_LINE\n{end_of_chorus}\n"
        val CONTINUED = "{title: $TITLE}\n{artist: Campfire Tests}\n\n{start_of_verse}\n[G]Paper boat \\\n    on the river\n$SECOND_LINE\n{end_of_verse}\n"
    }
}
