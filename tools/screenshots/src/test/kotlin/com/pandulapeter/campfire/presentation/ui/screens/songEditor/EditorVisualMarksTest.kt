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
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_bar_more
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_chord
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_chord
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.resources.visual_delete_line
import com.pandulapeter.campfire.presentation.resources.visual_words
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The lyric chord sheet's annotations and marks on the editor's Visual pane: a chord row holding marks is selected
 * with no caret by a press away from its chords, its Chord offering the row's marks at the place pressed, one tapped
 * written after the row's last token and the sheet closed, its More deleting it; words typed behind the Words chip are
 * written as an annotation where the place was.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualMarksTest {

    private val inSheet = hasAnyAncestor(isDialog())
    private val inMenu = hasAnyAncestor(isPopup())

    @Test
    fun `a mark picked at a chord row’s end is written after its last token`() = runMarksTest {
        selectRowAt { width - ROW_END_INSET }
        tap(lineAction(Res.string.song_editor_insert_chord))
        waitForAddChord()
        tap(hasText("%") and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        assertDrawn(hasContentDescription("$CHORD_ROW %"))
    }

    @Test
    fun `a second mark picked as the sheet closes after the first is not written`() = runMarksTest {
        selectRowAt { width - ROW_END_INSET }
        tap(lineAction(Res.string.song_editor_insert_chord))
        waitForAddChord()
        waitForIdle()
        whileClosing(close = { onNode(hasText("%") and hasClickAction() and inSheet).performSemanticsAction(SemanticsActions.OnClick) }) {
            onNode(hasText("N.C.") and hasClickAction() and inSheet).performSemanticsAction(SemanticsActions.OnClick)
        }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        assertDrawn(hasContentDescription("$CHORD_ROW %"))
    }

    @Test
    fun `a chord row holding marks is selected with no caret and deleted from More`() = runMarksTest {
        selectRowAt { width - ROW_END_INSET }
        assertTrue(onAllNodes(hasSetTextAction() and !inSheet).fetchSemanticsNodes().isEmpty(), "A row of marks was typed into.")
        tap(lineAction(Res.string.backing_bar_more))
        tap(hasText(string(Res.string.visual_delete_line)) and hasClickAction() and inMenu)
        tap(hasContentDescription(string(Res.string.save)) and hasClickAction() and isEnabled() and !inSheet)
        waitForLibrary { CHORD_ROW !in File(library, SONG_PATH).readText() }
        assertTrue(WORDS in File(library, SONG_PATH).readText())
    }

    @Test
    fun `words typed behind the Words chip are written as an annotation`() = runMarksTest {
        onNode(hasContentDescription(WORDS)).performScrollTo()
        onNode(hasContentDescription(WORDS)).performTouchInput { click(Offset(CHORD_INSET, CHORD_INSET)) }
        waitForAddChord()
        tap(hasText(string(Res.string.visual_words)) and hasClickAction() and inSheet)
        val field = hasSetTextAction() and inSheet
        onNode(field).performScrollTo()
        onNode(field).performTextInput("softly")
        onNode(field).performKeyInput { pressKey(Key.Enter) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        // An annotation is drawn as a chord is, its words in the chord row.
        assertDrawn(hasContentDescription("[softly]$WORDS"))
    }

    /** Selects the chord row by a press on its chord row [x] from its start, away from its chords and marks. */
    private fun AppTestScope.selectRowAt(x: TouchInjectionScope.() -> Float) {
        onNode(hasContentDescription(CHORD_ROW)).performScrollTo()
        onNode(hasContentDescription(CHORD_ROW)).performTouchInput { click(Offset(x(), CHORD_INSET)) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(lineAction(Res.string.backing_bar_more)).fetchSemanticsNodes().isNotEmpty() }
    }

    /** An action under the line selected, named in words or, where the row has no room for its name, by its icon. */
    private fun AppTestScope.lineAction(label: StringResource) =
        (hasText(string(label)) or hasContentDescription(string(label))) and hasClickAction() and !inSheet and !inMenu

    private fun AppTestScope.waitForAddChord() = waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        onAllNodes(hasText(string(Res.string.visual_add_chord)) and inSheet).fetchSemanticsNodes().isNotEmpty()
    }

    private fun AppTestScope.assertDrawn(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(matcher and !inSheet).fetchSemanticsNodes().isNotEmpty() }

    private fun runMarksTest(block: AppTestScope.() -> Unit) = runAppTest(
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
        assertDrawn(hasContentDescription(CHORD_ROW))
        block()
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val CHORD_INSET = 4f
        const val ROW_END_INSET = 24f
        const val TITLE = "Campfire marks test"
        const val SONG_PATH = "songs/campfire_tests-editor_marks.cho"
        const val CHORD_ROW = "[G] [C] x2"
        const val WORDS = "Lanterns on the water"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}

            {start_of_verse}
            $CHORD_ROW
            $WORDS
            {end_of_verse}

        """.trimIndent()
    }
}
