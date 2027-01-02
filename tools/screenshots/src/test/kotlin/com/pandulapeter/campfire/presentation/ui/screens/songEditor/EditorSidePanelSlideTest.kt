/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The Visual pane's side panel on its way in, on a spring that overshoots. */
@OptIn(ExperimentalTestApi::class)
internal class EditorSidePanelSlideTest {

    @Test
    fun `the side panel never comes off the window’s edge as it slides in`() = runAppTest(
        libraryFiles = mapOf("songs/campfire_tests-editor_side_panel.cho" to SONG.encodeToByteArray()),
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
        extraPreferences = mapOf("areBackingTracksEnabled" to JsonPrimitive(false)),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        waitForIdle()
        fun edge() = captureWindow().toPixelMap().let { it[it.width - 1, it.height / 2] }
        val page = edge()
        mainClock.autoAdvance = false
        runOnUiThread { viewModel.preferencesController.setBackingTracksEnabled(true) }
        val edges = List(FRAMES) {
            mainClock.advanceTimeByFrame()
            runWithoutImplicitWait { edge() }
        }
        mainClock.autoAdvance = true
        waitForIdle()
        val panel = edge()
        assertTrue(panel != page, "The panel did not come.")
        assertEquals(setOf(panel), edges.dropWhile { it == page }.toSet(), "The panel came off the edge: $edges")
    }

    private companion object {
        const val FRAMES = 90
        const val TITLE = "Campfire side panel test"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}

            {start_of_verse}
            [G]Paper boat on the [D]river
            {end_of_verse}

        """.trimIndent()
    }
}
