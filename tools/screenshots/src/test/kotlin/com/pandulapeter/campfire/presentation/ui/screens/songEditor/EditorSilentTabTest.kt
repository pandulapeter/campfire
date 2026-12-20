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
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import com.pandulapeter.campfire.presentation.localization.isolated
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.field_problem_tab_without_bar_lines
import com.pandulapeter.campfire.presentation.resources.field_problem_unreadable_tab_bar
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.tab_silent
import com.pandulapeter.campfire.presentation.resources.tab_silent_reasons
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertEquals

/** What the song editor's Visual pane says of a tab pasted from a page that the backing cannot play, wholly or in part. */
@OptIn(ExperimentalTestApi::class)
internal class EditorSilentTabTest {

    @Test
    fun `a song whose only tab has no bar lines says so in its play chip’s place`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to songOf(List(6) { "eBGDAE"[it] + "|--0-----2-----3-----0-----2-----3--" })),
    ) {
        openVisualPane()
        assertEquals(1, onAllNodes(hasText(string(Res.string.tab_silent)), useUnmergedTree = true).fetchSemanticsNodes().size)
        assertEquals(0, onAllNodes(hasContentDescription(string(Res.string.song_details_backing_play)) and hasClickAction()).fetchSemanticsNodes().size)
        assertExplained(string(Res.string.field_problem_tab_without_bar_lines))
    }

    @Test
    fun `a tab that plays in part names the bar that stays silent`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to songOf(List(6) { "eBGDAE"[it] + "|-1-2-3-4-|-1-2-3-4-|--7--|" })),
    ) {
        openVisualPane()
        assertEquals(0, onAllNodes(hasText(string(Res.string.tab_silent)), useUnmergedTree = true).fetchSemanticsNodes().size)
        assertExplained("Bar ${"3".isolated()}", string(Res.string.field_problem_unreadable_tab_bar))
    }

    private fun AppTestScope.assertExplained(vararg texts: String) {
        tap(hasContentDescription(string(Res.string.tab_silent_reasons)) and hasClickAction())
        texts.forEach { expected ->
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
                onAllNodes(hasAnyAncestor(isDialog()) and hasText(expected, substring = true)).fetchSemanticsNodes().isNotEmpty()
            }
        }
    }

    private fun AppTestScope.openVisualPane() {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap((hasText(string(Res.string.backing_view_visual)) or hasContentDescription(string(Res.string.backing_view_visual))) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire silent tab test"
        const val SONG_PATH = "songs/campfire_tests-editor_silent_tab.cho"

        fun songOf(staff: List<String>) =
            "{title: $TITLE}\n{artist: Campfire Tests}\n\n{start_of_tab: Riff}\n${staff.joinToString("\n")}\n{end_of_tab}\n".encodeToByteArray()
    }
}
