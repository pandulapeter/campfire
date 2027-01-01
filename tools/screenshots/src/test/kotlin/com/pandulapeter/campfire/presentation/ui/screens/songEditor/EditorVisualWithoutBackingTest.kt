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
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_bar
import com.pandulapeter.campfire.presentation.resources.backing_chart
import com.pandulapeter.campfire.presentation.resources.backing_style
import com.pandulapeter.campfire.presentation.resources.backing_hidden_note
import com.pandulapeter.campfire.presentation.resources.backing_section_edit
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.duplicate
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.metronome_tempo_slider
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.setlists_move_up
import com.pandulapeter.campfire.presentation.resources.song_editor_section_solo
import com.pandulapeter.campfire.presentation.resources.song_editor_transpose_text_up
import com.pandulapeter.campfire.presentation.resources.song_details_tempo_increase
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.resources.visual_bars
import com.pandulapeter.campfire.presentation.resources.visual_note
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.pickerChord
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * With the Backing tracks switched off the editor still offers Visual, the song edited as it is drawn, but nothing of the
 * backing: no transport, style, or tempo, no Chart heading or second key, no grid hidden from the song,
 * and a section's sheet holds no backing; a part moved over the hidden grid passes it.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualWithoutBackingTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `the visual pane edits chords and a part’s tempo with no style while the backing tracks are off`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
        extraPreferences = mapOf("areBackingTracksEnabled" to JsonPrimitive(false)),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        assertDrawn(hasContentDescription(VERSE_LINE))
        waitForIdle()
        assertNoneShown(inSheet, "A sheet was offered over the Visual pane.")
        assertNoneShown(pencilOf(HIDDEN), "The grid hidden from the song was drawn.")
        assertNoneShown(hasText(string(Res.string.backing_hidden_note)), "A hidden grid's note was shown.")
        assertNoneShown(hasText(string(Res.string.backing_style), substring = true), "The style was shown.")
        assertNoneShown(hasContentDescription(string(Res.string.metronome_tempo_slider)), "The tempo was shown.")
        assertNoneShown(hasContentDescription(string(Res.string.metronome_start)), "Play was offered.")
        assertNoneShown(hasText(string(Res.string.backing_chart)), "The Chart heading stood over the song alone.")
        val keySteps = onAllNodes(hasContentDescription(string(Res.string.song_editor_transpose_text_up))).fetchSemanticsNodes()
        assertEquals(1, keySteps.size, "The key was shown twice.")

        // A section's sheet keeps its own editing, its tempo among it, and offers nothing of what plays under it.
        openSectionSheet(VERSE)
        assertNoneShown(hasText(string(Res.string.backing_style)) and inSheet, "The section's sheet offered a style.")
        val faster = hasContentDescription(string(Res.string.song_details_tempo_increase)) and hasClickAction() and inSheet
        onNode(faster).performScrollTo()
        tap(faster)
        closeSheet()

        // The chorus moved up once passes the hidden grid as well as the verse, the place it is drawn in.
        openSectionSheet(CHORUS)
        tap(hasText(string(Res.string.setlists_move_up)) and hasClickAction() and inSheet)
        closeSheet()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { top(pencilOf(CHORUS)) < top(pencilOf(VERSE)) }

        // A chord is picked in place: G at the line's start becomes A, and Save writes it.
        onNode(hasContentDescription(VERSE_LINE)).performTouchInput { click(Offset(CHORD_INSET, CHORD_INSET)) }
        tap(pickerChord("A") and inSheet)
        closeSheet()
        assertDrawn(hasContentDescription("[A]$VERSE_WORDS"))
        val saveButton = hasContentDescription(string(Res.string.save)) and hasClickAction() and !inSheet
        tap(saveButton)
        val file = File(library, SONG_PATH)
        waitForLibrary { "[A]$VERSE_WORDS" in file.readText() }
        waitForEditorSaved()
        val saved = file.readText()
        assertTrue(saved.indexOf("{start_of_chorus") < saved.indexOf("{start_of_verse"), saved)
        assertTrue(saved.indexOf("{start_of_verse") < saved.indexOf("{start_of_grid"), saved)
        assertEquals(1, saved.split("{start_of_grid").size - 1, saved)
        assertTrue(Regex("\\{tempo: \\d+\\}").containsMatchIn(saved), saved)

        // Bars are added at the song's end and given a chord all the same, being read on the song's page too.
        onAllNodes(hasContentDescription(string(Res.string.visual_add_here)) and hasClickAction() and !inSheet).onLast().performScrollTo().performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.visual_note))).fetchSemanticsNodes().isNotEmpty() }
        tap(hasText(string(Res.string.visual_bars)) and hasClickAction())
        tap(hasText(string(Res.string.song_editor_section_solo)) and hasClickAction())
        assertDrawn(pencilOf(string(Res.string.song_editor_section_solo)))
        // The bars come empty: the first of them, numbered after the two of the hidden grid, is given its chord.
        val emptyBar = hasContentDescription(string(Res.string.backing_bar, 3))
        tap(emptyBar and hasClickAction() and !inSheet)
        tap(pickerChord("D") and inSheet)
        closeSheet()
        tap(saveButton)
        waitForLibrary { file.readText().split("{start_of_grid").size == 3 && "| D |" in file.readText() }
    }

    private fun AppTestScope.pencilOf(title: String) = hasContentDescription(text(Res.string.backing_section_edit, title)) and hasClickAction()

    private fun AppTestScope.openSectionSheet(title: String) {
        tap(pencilOf(title))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.duplicate)) and inSheet).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun AppTestScope.top(matcher: SemanticsMatcher) = onNode(matcher).fetchSemanticsNode().boundsInRoot.top

    private fun AppTestScope.assertNoneShown(matcher: SemanticsMatcher, message: String) =
        assertTrue(onAllNodes(matcher).fetchSemanticsNodes().isEmpty(), message)

    private fun AppTestScope.closeSheet() {
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
    }

    private fun AppTestScope.assertDrawn(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(matcher and !inSheet).fetchSemanticsNodes().isNotEmpty() }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val CHORD_INSET = 4f
        const val TITLE = "Campfire visual without backing test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_without_backing.cho"
        const val VERSE = "Paper"
        const val CHORUS = "Ember"
        const val HIDDEN = "Hidden intro"
        const val VERSE_WORDS = "Paper boat on the river"
        const val VERSE_LINE = "[G]$VERSE_WORDS"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}

            {start_of_verse: $VERSE}
            $VERSE_LINE
            {end_of_verse}

            {start_of_grid: label="$HIDDEN"}
            {x_campfire_hidden}
            | Am | F |
            {end_of_grid}

            {start_of_chorus: $CHORUS}
            [Am]Hold on to the [F]ember
            {end_of_chorus}

        """.trimIndent()
    }
}
