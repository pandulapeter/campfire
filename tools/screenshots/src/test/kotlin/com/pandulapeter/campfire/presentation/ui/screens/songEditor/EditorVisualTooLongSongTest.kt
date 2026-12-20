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
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_text
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_song_too_long
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** A file longer than the Visual pane draws: the pane says so, and Text holds and edits the whole of it. */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualTooLongSongTest {

    @Test
    fun `a song past what the Visual pane draws is named so there and edited whole in Text`() =
        runAppTest(libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray())) {
            tap(hasText(TITLE) and hasClickAction())
            tap(hasContentDescription(string(Res.string.songs_actions)))
            tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
            tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.visual_song_too_long))).fetchSemanticsNodes().isNotEmpty() }
            onNode(hasContentDescription("Line 1 of many")).assertDoesNotExist()

            tap(hasText(string(Res.string.backing_view_text)) and hasClickAction())
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
            onNode(hasSetTextAction()).performTextInput(TYPED)
            tap(hasContentDescription(string(Res.string.save)))
            waitForLibrary { TYPED in File(library, SONG_PATH).readText() }
            assertTrue(File(library, SONG_PATH).readText().replace(TYPED, "").trim() == SONG.trim(), "Saving changed more than was typed.")
        }

    private companion object {
        const val TIMEOUT_MILLIS = 60_000L
        const val TITLE = "Campfire too long test"
        const val SONG_PATH = "songs/campfire_tests-too_long.cho"
        const val TYPED = "Typed"
        val SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n\n" + (1..3_500).joinToString("\n") { "Line $it of many" } + "\n"
    }
}
