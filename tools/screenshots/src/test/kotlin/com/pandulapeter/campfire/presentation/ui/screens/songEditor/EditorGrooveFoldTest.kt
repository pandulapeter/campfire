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

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add_section
import com.pandulapeter.campfire.presentation.resources.backing_groove_and_tempo_hide
import com.pandulapeter.campfire.presentation.resources.backing_groove_and_tempo_show
import com.pandulapeter.campfire.presentation.resources.backing_groove_automatic
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.groove_starting_point
import com.pandulapeter.campfire.presentation.resources.metronome_tempo_slider
import com.pandulapeter.campfire.presentation.resources.song_details_tempo
import com.pandulapeter.campfire.presentation.resources.song_editor_transpose_text_up
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The editor's Visual pane opens with the groove and tempo folded into one row of pills (the groove, the time signature,
 * and the tempo), the song's words coming first; a pill unfolds today's Groove and Tempo parts in place, and the pill
 * left in its spot folds them again. The song's key is shown once, by the editor's own stepper.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorGrooveFoldTest {

    @Test
    fun `the folded row shows the groove the time signature and the tempo and unfolds the parts`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.backing_add_section))).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(3, onAllNodes(unfoldsGrooveAndTempo()).fetchSemanticsNodes().size, "The folded row is not three pills.")
        onNode(hasText("3/4") and unfoldsGrooveAndTempo()).assertExists("The folded row does not name the time signature.")
        onNode(hasText(string(Res.string.song_details_tempo, "96")) and unfoldsGrooveAndTempo()).assertExists("The folded row does not name the tempo.")
        assertNone(hasContentDescription(string(Res.string.metronome_tempo_slider)), "The tempo was unfolded from the start.")
        assertEquals(1, onAllNodes(hasContentDescription(string(Res.string.song_editor_transpose_text_up))).fetchSemanticsNodes().size, "The key was shown twice.")

        onNode(hasText(string(Res.string.backing_groove_automatic)) and unfoldsGrooveAndTempo())
            .assertExists("The folded row does not name the song's automatic groove.")

        unfoldGrooveAndTempo()
        onNode(hasContentDescription(string(Res.string.metronome_tempo_slider))).assertExists("Unfolding showed no tempo.")
        assertNone(unfoldsGrooveAndTempo(), "The folded row stayed beside the parts.")
        val startingPoint = string(Res.string.groove_starting_point)
        val groovePill = hasText(string(Res.string.backing_groove_automatic)) and
            SemanticsMatcher("opens the starting points") { it.config.getOrNull(SemanticsActions.OnClick)?.label == startingPoint }
        tap(groovePill)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(startingPoint) and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty() }
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasAnyAncestor(isDialog())).fetchSemanticsNodes().isEmpty() }

        tap(foldsGrooveAndTempo())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.metronome_tempo_slider))).fetchSemanticsNodes().isEmpty() }
        assertEquals(3, onAllNodes(unfoldsGrooveAndTempo()).fetchSemanticsNodes().size, "Folding did not bring the row back.")
    }

    private fun AppTestScope.assertNone(matcher: SemanticsMatcher, message: String) =
        assertTrue(onAllNodes(matcher).fetchSemanticsNodes().isEmpty(), message)

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire groove fold test"
        const val SONG_PATH = "songs/campfire_tests-editor_groove_fold.cho"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {tempo: 96}
            {time: 3/4}

            {start_of_grid: label="Verse"}
            | G . . | C . . |
            {end_of_grid}

            [G]Down by the [C]water
        """.trimIndent() + "\n"
    }
}

/** A pill of the editor's folded groove and tempo row, whose press is said as showing them. */
internal fun AppTestScope.unfoldsGrooveAndTempo() = SemanticsMatcher("shows the groove and tempo") {
    it.config.getOrNull(SemanticsActions.OnClick)?.label == string(Res.string.backing_groove_and_tempo_show)
}

/** The pill left in the folded row's spot while the groove and tempo are shown, whose press is said as hiding them. */
private fun AppTestScope.foldsGrooveAndTempo() = SemanticsMatcher("hides the groove and tempo") {
    it.config.getOrNull(SemanticsActions.OnClick)?.label == string(Res.string.backing_groove_and_tempo_hide)
}

/**
 * Unfolds the editor's Visual pane's Groove and Tempo parts from the row they start folded into: what a test reaching
 * into either part does first.
 */
internal fun AppTestScope.unfoldGrooveAndTempo() {
    onAllNodes(unfoldsGrooveAndTempo())[0].performTouchInput { click() }
    waitUntil(timeoutMillis = 10_000L) { onAllNodes(unfoldsGrooveAndTempo()).fetchSemanticsNodes().isEmpty() }
}
