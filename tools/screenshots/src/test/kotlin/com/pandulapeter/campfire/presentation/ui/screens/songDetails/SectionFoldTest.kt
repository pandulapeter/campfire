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
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_section_expand
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * A song's fold headers on song details, where a tap anywhere else steps the song: a tap on a header folds and unfolds it
 * at once, and turns no page. The header of the song's first section, on its first page, stands in for them all.
 */
@OptIn(ExperimentalTestApi::class)
internal class SectionFoldTest {

    @Test
    fun `a tap on a header folds it and a second one unfolds it`() = runAppTest(songs = listOf(LONG_SONG_FILE)) {
        openSong(LONG_SONG_TITLE)
        val header = hasText(INTRO) and hasClickAction()
        tap(header)
        waitForIdle()
        waitUntil { isIntroFolded() }
        tap(header)
        waitForIdle()
        waitUntil { !isIntroFolded() }
    }

    @Test
    fun `with the fold buttons off every section is whole and offers no fold, and a fold comes back with them`() =
        runAppTest(songs = listOf(LONG_SONG_FILE)) {
            openSong(LONG_SONG_TITLE)
            val header = hasText(INTRO) and hasClickAction()
            tap(header)
            waitForIdle()
            waitUntil { isIntroFolded() }
            runOnIdle { viewModel.preferencesController.setFoldButtonsShown(false) }
            waitUntil { !isIntroFolded() }
            assertTrue(onAllNodes(header, useUnmergedTree = true).fetchSemanticsNodes().isEmpty(), "A header offered a fold with the fold buttons off.")
            runOnIdle { viewModel.preferencesController.setFoldButtonsShown(true) }
            waitUntil { isIntroFolded() }
        }

    /** Whether a section's header offers to show it, which only a folded one does. */
    private fun AppTestScope.isIntroFolded() = onAllNodes(
        hasContentDescription(string(Res.string.song_details_section_expand), substring = true),
        useUnmergedTree = true,
    ).fetchSemanticsNodes().isNotEmpty()
}

private const val LONG_SONG_FILE = "campfire_tests-the_long_road_north.cho"
private const val LONG_SONG_TITLE = "The Long Road North"
/** The song's first section, a tab under a name of its own, which heads it as a section's header does. */
private const val INTRO = "Intro riff"
