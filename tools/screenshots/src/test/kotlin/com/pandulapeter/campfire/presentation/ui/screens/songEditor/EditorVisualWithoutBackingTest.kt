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
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add_section
import com.pandulapeter.campfire.presentation.resources.backing_chart
import com.pandulapeter.campfire.presentation.resources.backing_groove
import com.pandulapeter.campfire.presentation.resources.backing_section_edit
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.duplicate
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.metronome_tempo_slider
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * With the Backing tracks switched off the editor still offers Visual, the song edited as it is drawn, but nothing of the
 * backing: no transport, groove, or tempo, no Chart from chords, no Add section, and a section's sheet holds no backing.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualWithoutBackingTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `the visual pane edits chords with no groove or tempo while the backing tracks are off`() = runAppTest(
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
        // A song with chords and no grid is offered Chart from chords only with the backing, which it would write.
        assertNoneShown(inSheet, "A sheet was offered over the Visual pane.")
        assertNoneShown(hasText(string(Res.string.backing_groove), substring = true), "The groove was shown.")
        assertNoneShown(hasContentDescription(string(Res.string.metronome_tempo_slider)), "The tempo was shown.")
        assertNoneShown(hasContentDescription(string(Res.string.metronome_start)), "Play was offered.")
        assertNoneShown(hasText(string(Res.string.backing_add_section)), "Add section was offered.")
        onNode(hasText(string(Res.string.backing_chart))).assertExists("The chart was not shown.")

        // A section's sheet keeps its own editing and offers nothing of what plays under it.
        tap(hasContentDescription(text(Res.string.backing_section_edit, VERSE)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.duplicate)) and inSheet).fetchSemanticsNodes().isNotEmpty() }
        assertNoneShown(hasText(string(Res.string.backing_groove)) and inSheet, "The section's sheet offered a groove.")
        closeSheet()

        // A chord is picked in place: G at the line's start becomes A, and Save writes it.
        onNode(hasContentDescription(VERSE_LINE)).performTouchInput { click(Offset(CHORD_INSET, CHORD_INSET)) }
        tap(hasText("A") and hasClickAction() and inSheet)
        closeSheet()
        assertDrawn(hasContentDescription("[A]$VERSE_WORDS"))
        val saveButton = hasContentDescription(string(Res.string.save)) and hasClickAction() and !inSheet
        tap(saveButton)
        val file = File(library, SONG_PATH)
        waitForLibrary { "[A]$VERSE_WORDS" in file.readText() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(saveButton and isEnabled()).fetchSemanticsNodes().isEmpty() }
        assertTrue("{start_of_grid" !in file.readText(), "A grid was written.")
    }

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
        const val VERSE_WORDS = "Paper boat on the river"
        const val VERSE_LINE = "[G]$VERSE_WORDS"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}

            {start_of_verse: $VERSE}
            $VERSE_LINE
            {end_of_verse}

            {start_of_chorus: Ember}
            [Am]Hold on to the [F]ember
            {end_of_chorus}

        """.trimIndent()
    }
}
