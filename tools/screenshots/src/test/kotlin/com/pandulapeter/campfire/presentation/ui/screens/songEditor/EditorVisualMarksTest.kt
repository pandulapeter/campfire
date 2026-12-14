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
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add_section
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_chord
import com.pandulapeter.campfire.presentation.resources.visual_words
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test

/**
 * The lyric chord sheet's annotations and marks on the editor's Visual pane: a place on a chord row offers the row's
 * marks, one tapped written after the row's last token and the sheet closed; words typed behind the Words chip are
 * written as an annotation where the place was.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualMarksTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `a mark picked at a chord row’s end is written after its last token`() = runMarksTest {
        onNode(hasContentDescription(CHORD_ROW)).performScrollTo()
        onNode(hasContentDescription(CHORD_ROW)).performTouchInput { click(Offset(width - ROW_END_INSET, CHORD_INSET)) }
        waitForAddChord()
        tap(hasText("%") and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        assertDrawn(hasContentDescription("$CHORD_ROW %"))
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
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.backing_add_section))).fetchSemanticsNodes().isNotEmpty() }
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
