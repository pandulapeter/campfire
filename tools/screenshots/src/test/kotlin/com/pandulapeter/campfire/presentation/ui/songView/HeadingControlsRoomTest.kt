/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play
import com.pandulapeter.campfire.presentation.resources.song_details_grid_collapse
import com.pandulapeter.campfire.presentation.resources.song_details_section_collapse
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.openSong
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Headings too long for their column at the largest text: the heading wraps, and the controls beside it (the backing's
 * play chip, the fold chevron) keep their size rather than being squeezed by it.
 */
@OptIn(ExperimentalTestApi::class)
internal class HeadingControlsRoomTest {

    @Test
    fun `a long heading wraps and leaves the controls beside it their size`() = runAppTest(
        window = TALL_PHONE,
        fontScale = FONT_SCALE,
        songLayout = SongLayout.CONTINUOUS,
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openSong(TITLE)
        assertControlsKeepTheirSize(hasContentDescription(string(Res.string.song_details_backing_play)) and hasClickAction(), count = 4)
        assertControlsKeepTheirSize(hasText(string(Res.string.song_details_section_collapse)), count = 4)
        assertControlsKeepTheirSize(hasText(string(Res.string.song_details_grid_collapse)), count = 1)
    }

    /** Every one of the [count] controls [matcher] finds is at least as wide as it is tall, as each is at any text size. */
    private fun AppTestScope.assertControlsKeepTheirSize(matcher: SemanticsMatcher, count: Int) {
        val nodes = onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes()
        assertEquals(count, nodes.size, "Not every heading's control is on screen.")
        nodes.forEach { node ->
            val size = node.size
            assertTrue(size.width >= size.height, "A control beside a long heading is squeezed to $size.")
        }
    }

    private companion object {
        const val TITLE = "Campfire heading room test"
        const val SONG_PATH = "songs/campfire_tests-heading_room.cho"
        const val FONT_SCALE = 2f
        const val INTRO = "The long instrumental introduction before anybody sings"

        /** A grid with a section of its own, one sharing a verse (its own fold row), and verses sung over the intro. */
        val SONG = """
            {title: $TITLE}
            {key: G}

            {start_of_grid: label="$INTRO"}
            | G . . . | C . . . | D . . . | G . . . |
            {end_of_grid}

            {start_of_verse: label="The first verse, which has a very long name indeed"}
            {x_campfire_over: $INTRO}
            [G]Lanterns along the [C]harbour wall
            [D]glowing until the [G]morning call
            {end_of_verse}

            {start_of_verse: label="The second verse, which has a very long name too"}
            {x_campfire_over: $INTRO}
            [G]Lanterns along the [C]harbour wall
            [D]glowing until the [G]morning call
            {end_of_verse}

            {start_of_verse}
            [G]Lanterns along the [C]harbour wall
            {start_of_grid: label="A grid in the middle of the verse with a long name"}
            | G . . . | C . . . |
            {end_of_grid}
            [D]glowing until the [G]morning call
            {end_of_verse}

        """.trimIndent()
    }
}

/** Tall enough for the whole song to be on screen at once, a column as wide as a phone's. */
private val TALL_PHONE = TestWindow(width = 360.dp, height = 2_400.dp)
