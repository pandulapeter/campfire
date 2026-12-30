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
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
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
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_section_edit
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_details_attachment_remove
import com.pandulapeter.campfire.presentation.resources.song_editor_section_verse
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.resources.visual_chord_move_left
import com.pandulapeter.campfire.presentation.resources.visual_chord_move_right
import com.pandulapeter.campfire.presentation.resources.visual_add_section_below
import com.pandulapeter.campfire.presentation.resources.visual_edit_words
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.ensureActionsFit
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The Visual pane's lines for a screen reader and a keyboard: a line's press types into its words and its actions move
 * and remove its chords a word at a time, left and right as a right-to-left line is drawn; Up and Down at a line's edge go on typing in the line above or below, across
 * parts; and a part's pencil is a full touch target.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualAccessibilityTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `a line read by a screen reader types into its words when pressed`() = runAccessibilityTest {
        val line = onNode(hasContentDescription(VERSE_LINE))
        assertEquals(string(Res.string.visual_edit_words), line.fetchSemanticsNode().config[SemanticsActions.OnClick].label)
        line.performSemanticsAction(SemanticsActions.OnClick)
        assertTrue("Paper boat" in typedLine().fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
    }

    @Test
    fun `a line of more chords than Android has actions for is still one a screen reader can read`() = listOf(8, 16, 40).forEach { chords ->
        runAccessibilityTest(song = "{title: $TITLE}\n\n{start_of_verse}\n" + (1..chords).joinToString(" ") { "[G]la" } + "\n{end_of_verse}\n") {
            ensureActionsFit()
            assertTrue(onAllNodes(hasContentDescription("[G]la [G]la", substring = true)).fetchSemanticsNodes().isNotEmpty(), "$chords chords: no line was read.")
        }
    }

    @Test
    fun `a chord is moved a word on and removed through the line's actions`() = runAccessibilityTest {
        customAction(VERSE_LINE, text(Res.string.visual_chord_move_right, "G"))
        save()
        assertTrue("\nPaper [G]boat on the river\n" in songFile().readText(), songFile().readText())
        customAction("Paper [G]boat on the river", text(Res.string.song_details_attachment_remove, "G"))
        save()
        assertTrue("\nPaper boat on the river\n" in songFile().readText(), songFile().readText())
    }

    @Test
    fun `a chord in a right to left line moves a word on to the left as soon as the line is drawn`() = runAccessibilityTest(HEBREW_SONG) {
        customAction(HEBREW_LINE, text(Res.string.visual_chord_move_left, "G"))
        save()
        assertTrue("\nשלום [G]עולם\n" in songFile().readText(), songFile().readText())
    }

    @Test
    fun `Up and Down at a line's edge go on typing in the line above or below across parts`() = runAccessibilityTest {
        onNode(hasContentDescription(SECOND_LINE)).performTouchInput { click(Offset(CHORD_INSET, height - CHORD_INSET)) }
        typedLine().performKeyInput { pressKey(Key.DirectionDown) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { typedWords().contains("Sing it loud") }
        typedLine().performKeyInput { pressKey(Key.DirectionUp) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { typedWords().contains("Drifting down") }
        typedLine().performKeyInput { pressKey(Key.DirectionUp) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { typedWords().contains("Paper boat") }
    }

    @Test
    fun `the typed chord field keeps the keyboard after a root is picked at a desktop`() = runAccessibilityTest {
        onNode(hasContentDescription(VERSE_LINE)).performTouchInput { click(Offset(width / 2f, CHORD_INSET)) }
        val field = hasSetTextAction() and inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(field and isFocused()).fetchSemanticsNodes().isNotEmpty() }
        onNode(chipNamed("E") and inSheet).performTouchInput { click() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(field and isFocused()).fetchSemanticsNodes().isNotEmpty() }
    }

    /** A chip whose name is [name], read without the direction isolates a chord's name is set in. */
    private fun chipNamed(name: String) = SemanticsMatcher("named $name") { node ->
        node.config.getOrNull(SemanticsProperties.Text)?.any { text -> text.text.filterNot { it in ISOLATES } == name } == true
    }

    @Test
    fun `a part's pencil is a full touch target`() = runAccessibilityTest {
        val verse = string(Res.string.song_editor_section_verse)
        val pencil = hasContentDescription(text(Res.string.backing_section_edit, verse)) and hasClickAction() and !inSheet
        // Past the compact ripple's edge, inside the 48 dp a touch target takes (in the pane's own dp, which the desktop's
        // interface size scales).
        onNode(pencil).performTouchInput { click(Offset(centerX, height + PAST_RIPPLE_DP * density)) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.visual_add_section_below)) and inSheet).fetchSemanticsNodes().isNotEmpty() }
    }

    private val typedField = hasSetTextAction() and isFocused() and !inSheet

    private fun AppTestScope.typedLine(): SemanticsNodeInteraction {
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(typedField).fetchSemanticsNodes().isNotEmpty() }
        return onNode(typedField)
    }

    private fun AppTestScope.typedWords() = onAllNodes(typedField).fetchSemanticsNodes().firstOrNull()?.config?.getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()

    private fun AppTestScope.customAction(line: String, label: String) {
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(line)).fetchSemanticsNodes().isNotEmpty() }
        val actions = onNode(hasContentDescription(line)).fetchSemanticsNode().config[SemanticsActions.CustomActions]
        val action = actions.single { it.label == label }
        runOnIdle { action.action() }
    }

    private fun AppTestScope.save() {
        val before = songFile().readText()
        tap(hasContentDescription(string(Res.string.save)) and hasClickAction() and isEnabled() and !inSheet)
        waitForLibrary { songFile().readText() != before }
    }

    private fun AppTestScope.songFile() = File(library, SONG_PATH)

    private fun runAccessibilityTest(song: String = SONG, block: AppTestScope.() -> Unit) = runAppTest(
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
        const val PAST_RIPPLE_DP = 2f
        const val ISOLATES = "\u2066\u2067\u2068\u2069"
        const val TITLE = "Campfire visual accessibility test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_accessibility.cho"
        const val VERSE_LINE = "[G]Paper boat on the river"
        const val SECOND_LINE = "[C]Drifting down"
        val SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n\n" +
            "{start_of_verse}\n$VERSE_LINE\n$SECOND_LINE\n{end_of_verse}\n\n" +
            "{start_of_chorus}\n[D]Sing it loud\n{end_of_chorus}\n"
        const val HEBREW_LINE = "[G]שלום עולם"
        val HEBREW_SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n\n{start_of_verse}\n$HEBREW_LINE\n{end_of_verse}\n"
    }
}
