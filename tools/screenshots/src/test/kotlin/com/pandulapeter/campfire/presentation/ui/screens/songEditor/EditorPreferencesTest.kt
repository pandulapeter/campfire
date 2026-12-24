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
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import com.pandulapeter.campfire.data.model.preferences.ChordDistance
import com.pandulapeter.campfire.data.model.preferences.LineSpacing
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.audience_screen
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.settings_chord_change_lines
import com.pandulapeter.campfire.presentation.resources.settings_chords
import com.pandulapeter.campfire.presentation.resources.settings_general
import com.pandulapeter.campfire.presentation.resources.settings_chord_distance
import com.pandulapeter.campfire.presentation.resources.settings_line_spacing
import com.pandulapeter.campfire.presentation.resources.settings_preferences
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The editor's Preferences change how its Visual pane draws the song, and offer nothing that would change its text. */
@OptIn(ExperimentalTestApi::class)
internal class EditorPreferencesTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `the visual pane follows the line spacing and the chord change lines set in the editor’s preferences`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.PHONE,
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap((hasText(string(Res.string.backing_view_visual)) or hasContentDescription(string(Res.string.backing_view_visual))) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        val height = lineHeight()
        val unmarked = marginPixels()

        runOnIdle { viewModel.audienceController.onTargetsChanged(emptyList()) }
        openPreferences()
        assertTrue(onAllNodes(hasContentDescription(string(Res.string.settings_general)) and inSheet).fetchSemanticsNodes().isNotEmpty())
        assertFalse(onAllNodes(hasContentDescription(string(Res.string.settings_chords)) and inSheet).fetchSemanticsNodes().isNotEmpty(), "The notation can be changed under the editor.")
        assertTrue(onAllNodes(hasText(string(Res.string.audience_screen)) and inSheet).fetchSemanticsNodes().isEmpty(), "The editor sets up a screen it never shows its song on.")
        tap(hasText(string(Res.string.settings_chord_change_lines)) and inSheet)
        pressBack()
        waitForIdle()
        assertTrue(lineHeight() == height, "The change lines moved the line.")
        assertFalse(marginPixels().contentEquals(unmarked), "No change line was drawn before the first letter.")

        openPreferences()
        setSlider(Res.string.settings_chord_distance, ChordDistance.MAX)
        pressBack()
        waitForIdle()
        assertTrue(lineHeight() > height, "The chords are no further from the words.")
        openPreferences()
        setSlider(Res.string.settings_chord_distance, ChordDistance.MIN)

        setSlider(Res.string.settings_line_spacing, LineSpacing.MIN)
        pressBack()
        waitForIdle()
        assertTrue(lineHeight() < height, "The lines are no closer.")

        openPreferences()
        setSlider(Res.string.settings_line_spacing, LineSpacing.MAX)
        pressBack()
        waitForIdle()
        assertTrue(lineHeight() > height, "The lines are no further apart.")
    }

    private fun AppTestScope.openPreferences() {
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.settings_preferences)) and hasClickAction())
        waitForIdle()
    }

    private fun AppTestScope.setSlider(title: StringResource, step: Int) {
        onNode(hasContentDescription(string(title)) and inSheet).performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { setProgress -> assertTrue(setProgress(step.toFloat())) }
        waitForIdle()
    }

    private fun AppTestScope.lineBounds() = onNode(hasContentDescription(FIRST_LINE)).fetchSemanticsNode().boundsInRoot

    private fun AppTestScope.lineHeight() = lineBounds().height

    /** The page's margin right before the line, where the change line of a chord on its first letter stands. */
    private fun AppTestScope.marginPixels(): IntArray {
        val bounds = lineBounds()
        val height = bounds.height.toInt()
        return IntArray(MARGIN * height).also { captureWindow().readPixels(it, bounds.left.toInt() - MARGIN, bounds.top.toInt(), MARGIN, height) }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val MARGIN = 3
        const val TITLE = "Campfire editor preferences test"
        const val SONG_PATH = "songs/campfire_tests-editor_preferences.cho"
        const val FIRST_LINE = "[G]Paper boat on the [D]river"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}

            {start_of_verse}
            $FIRST_LINE
            [Em]Lanterns on the [C]water
            {end_of_verse}

        """.trimIndent()
    }
}
