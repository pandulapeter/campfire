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
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextReplacement
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.field_problem_line_outside_style
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test

/**
 * A problem the editor's Text pane marks in its text names its reason in a tooltip where a mouse rests on it, and
 * nothing once the mouse leaves the field.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorProblemHoverTest {

    @Test
    fun `a mouse resting on a problem in the text names it in a tooltip`() = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        val reason = hasText(string(Res.string.field_problem_line_outside_style))
        val field = onNode(hasSetTextAction() and hasText(TITLE, substring = true))
        // Every line below the header is one the problem covers from end to end, so a point well inside the text rests on one.
        field.performMouseInput {
            enter(Offset(width * 0.1f, height * 0.4f))
            moveTo(Offset(width * 0.12f, height * 0.4f))
        }
        waitUntil(timeoutMillis = 10_000) { onAllNodes(reason).fetchSemanticsNodes().isNotEmpty() }

        field.performMouseInput { exit() }
        waitUntil(timeoutMillis = 10_000) { onAllNodes(reason).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun `a mouse lying still on the text names a problem as it comes and nothing once it is mended`() = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
        libraryFiles = mapOf(SONG_PATH to MENDED_SONG.encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        val reason = hasText(string(Res.string.field_problem_line_outside_style))
        val field = onNode(hasSetTextAction() and hasText(TITLE, substring = true))
        field.performMouseInput {
            enter(Offset(width * 0.1f, height * 0.4f))
            moveTo(Offset(width * 0.12f, height * 0.4f))
        }
        waitForIdle()

        field.performTextReplacement(SONG)
        waitUntil(timeoutMillis = 10_000) { onAllNodes(reason).fetchSemanticsNodes().isNotEmpty() }

        field.performTextReplacement(MENDED_SONG)
        waitUntil(timeoutMillis = 10_000) { onAllNodes(reason).fetchSemanticsNodes().isEmpty() }
    }

    private companion object {
        const val TITLE = "Campfire problem hover test"
        const val SONG_PATH = "songs/campfire_tests-editor_problem_hover.cho"
        val SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n" + "{x_campfire_track: kick: x . x . x . x . x . x . x . x . x . x . x . x .}\n".repeat(40)
        val MENDED_SONG = SONG.replace("{x_campfire_track: kick: x . x . x . x . x . x . x . x . x . x . x . x .}", "Words sung to nothing but a kick drum all the way along")
    }
}
