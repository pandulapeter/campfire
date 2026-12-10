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
import com.pandulapeter.campfire.presentation.resources.backing_add_section
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_hint
import com.pandulapeter.campfire.presentation.resources.visual_hint_dismiss
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

/** The hint over the editor's Visual pane: shown until its close button dismisses it, which this device remembers. */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualHintTest {

    @Test
    fun `the hint shows until dismissed and stays dismissed after a restart`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.PHONE,
    ) {
        openVisual()
        val hint = hasText(string(Res.string.visual_hint))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hint).fetchSemanticsNodes().isNotEmpty() }
        tap(hasContentDescription(string(Res.string.visual_hint_dismiss)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hint).fetchSemanticsNodes().isEmpty() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { storedPreferences()["isVisualHintDismissed"]?.jsonPrimitive?.content == "true" }
        restart()
        openVisual()
        assertEquals(0, onAllNodes(hint).fetchSemanticsNodes().size)
    }

    private fun AppTestScope.openVisual() {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        if (onAllNodes(hasText(string(Res.string.backing_add_section))).fetchSemanticsNodes().isEmpty()) {
            tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.backing_add_section))).fetchSemanticsNodes().isNotEmpty() }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire visual hint test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_hint.cho"
        const val SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n\n{start_of_verse}\n[G]Paper boat on the river\n{end_of_verse}\n"
    }
}
