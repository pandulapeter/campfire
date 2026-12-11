/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performClick
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_groove_for_part
import com.pandulapeter.campfire.presentation.resources.song_details_backing_groove
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play
import com.pandulapeter.campfire.presentation.resources.song_details_grid_numbered
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A section of two grids the backing plays, as an intro of a riff after its opening bars: each grid is headed by a row of
 * its own, named by its label or its place, with its play and groove chips, while the section's heading leaves the chips to
 * them until it is folded; the sheet a groove chip opens names the part. With the backing tracks off, no row is added.
 */
@OptIn(ExperimentalTestApi::class)
internal class SongSectionGridsBackingTest {

    @Test
    fun `each grid of a section is played and grooved from a row of its own`() = runAppTest(libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray())) {
        openSong()
        assertEquals(2, onAllNodes(playButton()).fetchSemanticsNodes().size, "The section's grids were not each offered a play button.")
        assertEquals(2, onAllNodes(grooveChip(INTRO_GROOVE) or grooveChip(MAIN_GROOVE)).fetchSemanticsNodes().size, "The grids were not each offered a groove.")
        assertEquals(1, onAllNodes(hasText(text(Res.string.song_details_grid_numbered, INTRO, "1"))).fetchSemanticsNodes().size, "The unnamed grid was not named by its place.")
        assertEquals(1, onAllNodes(hasText(RIFF)).fetchSemanticsNodes().size, "The riff was not named by its label.")
    }

    @Test
    fun `the sheet of a grid's groove names the grid`() = runAppTest(libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray())) {
        openSong()
        onAllNodes(grooveChip(MAIN_GROOVE))[0].performClick()
        val title = hasText(text(Res.string.backing_groove_for_part, RIFF)) and hasAnyAncestor(isDialog())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(title).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `a folded section keeps one play button on its heading`() = runAppTest(libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray())) {
        openSong()
        tap(hasText(INTRO) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodes(hasText(RIFF)).fetchSemanticsNodes().isEmpty() && onAllNodes(playButton()).fetchSemanticsNodes().size == 1
        }
        assertEquals(0, onAllNodes(grooveChip(INTRO_GROOVE) or grooveChip(MAIN_GROOVE)).fetchSemanticsNodes().size, "The folded heading offered a groove.")
    }

    @Test
    fun `with the backing tracks off a section of grids adds no rows`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        extraPreferences = mapOf("areBackingTracksEnabled" to JsonPrimitive(false)),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(INTRO)).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        assertEquals(0, onAllNodes(hasText(text(Res.string.song_details_grid_numbered, INTRO, "1"))).fetchSemanticsNodes().size, "A grid was headed with the backing tracks off.")
        assertEquals(0, onAllNodes(playButton()).fetchSemanticsNodes().size, "A play button was offered with the backing tracks off.")
    }

    private fun AppTestScope.openSong() {
        tap(hasText(TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(playButton()).fetchSemanticsNodes().size >= 2 }
    }

    private fun AppTestScope.playButton() = hasContentDescription(string(Res.string.song_details_backing_play)) and hasClickAction()

    private fun AppTestScope.grooveChip(groove: String) = hasContentDescription(text(Res.string.song_details_backing_groove, groove)) and hasClickAction()

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire section grids backing test"
        const val SONG_PATH = "songs/campfire_tests-section_grids_backing.cho"
        const val INTRO = "Intro"
        const val RIFF = "Riff"
        const val INTRO_GROOVE = "Intro groove"
        const val MAIN_GROOVE = "Main groove"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {time: 4/4}
            {x_campfire_groove: $MAIN_GROOVE}
            {x_campfire_start_of_groove: label="$INTRO_GROOVE"}
            {x_campfire_track: guitar: x - x - x ~ x x}
            {x_campfire_end_of_groove}
            {x_campfire_start_of_groove: label="$MAIN_GROOVE"}
            {x_campfire_track: kick: x . . . x . . .}
            {x_campfire_end_of_groove}

            {start_of_intro: $INTRO}
            {start_of_grid}
            {x_campfire_groove: $INTRO_GROOVE}
            | G . . . | D . . . |
            {end_of_grid}
            {start_of_grid: $RIFF}
            | G . . C | D . . G |
            {end_of_grid}
            {end_of_intro}
        """.trimIndent() + "\n"
    }
}
