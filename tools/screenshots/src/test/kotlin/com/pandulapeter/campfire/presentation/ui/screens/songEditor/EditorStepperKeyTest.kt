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
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test

/** The editor's transposition stepper names the key a song's chords are in where the song names none. */
@OptIn(ExperimentalTestApi::class)
internal class EditorStepperKeyTest {

    @Test
    fun `a song naming no key shows the key of its chords on the stepper`() = runAppTest(libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray())) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        waitUntil(timeoutMillis = 10_000L) { onAllNodes(hasText("D")).fetchSemanticsNodes().isNotEmpty() }
    }

    private companion object {
        const val TITLE = "Campfire stepper key test"
        const val SONG_PATH = "songs/campfire_tests-editor_stepper_key.cho"
        const val SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n\n{start_of_verse}\n[D]Paper boat [G]on the [A]river [D]home\n" +
            "[Bm]Drifting [G]down to the [A]sea and [D]back\n{end_of_verse}\n"
    }
}
