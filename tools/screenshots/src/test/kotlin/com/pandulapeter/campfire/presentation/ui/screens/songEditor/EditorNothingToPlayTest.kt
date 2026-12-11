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

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add_everywhere_suggestion
import com.pandulapeter.campfire.presentation.resources.backing_nothing_to_play
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test

/** Play pressed in the editor's Visual pane over a song with chords and no chart says there is nothing to play yet. */
@OptIn(ExperimentalTestApi::class)
internal class EditorNothingToPlayTest {

    @Test
    fun `Play over a song with no chart says there is nothing to play and offers Play again`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodes(hasText(string(Res.string.backing_add_everywhere_suggestion), substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        val play = hasContentDescription(string(Res.string.metronome_start)) and hasClickAction()
        tap(play)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.backing_nothing_to_play))).fetchSemanticsNodes().isNotEmpty() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(play).fetchSemanticsNodes().isNotEmpty() }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire nothing to play test"
        const val SONG_PATH = "songs/campfire_tests-editor_nothing_to_play.cho"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}

            {start_of_verse}
            [G]Paper boats on the [C]river
            {end_of_verse}
        """.trimIndent() + "\n"
    }
}
