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
import com.pandulapeter.campfire.presentation.resources.song_details_overrides_move
import com.pandulapeter.campfire.presentation.resources.song_details_sheet_music_chords
import com.pandulapeter.campfire.presentation.resources.song_details_transpose_up
import com.pandulapeter.campfire.presentation.resources.songs_lyrics_only
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.openPlayingSheet
import com.pandulapeter.campfire.screenshots.openSong
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** A song whose only music is a tune, transposed where it is read as a song with chords is. */
@OptIn(ExperimentalTestApi::class)
internal class TuneTranspositionTest {

    @Test
    fun `a tune is transposed from the Playing sheet and moved into its file`() = runAppTest(songs = listOf(SONG_FILE)) {
        onNode(hasText(string(Res.string.songs_lyrics_only), substring = true)).assertDoesNotExist()
        openSong(SONG_TITLE)
        waitForStaffOf("G, D")
        openPlayingSheet()
        repeat(2) { tap(hasContentDescription(string(Res.string.song_details_transpose_up))) }
        waitForStaffOf("A, E")
        tap(hasText(string(Res.string.song_details_overrides_move)) and hasClickAction())
        waitForLibrary { "%%transpose 2" in songText() }
        assertTrue("{key: A}" in songText(), songText())
        // Moved by the file alone now, rather than by the file and the reader.
        waitForStaffOf("A, E")
    }

    private fun AppTestScope.waitForStaffOf(chords: String) = waitUntil(timeoutMillis = RENDER_TIMEOUT_MILLIS) {
        val staff = hasContentDescription(text(Res.string.song_details_sheet_music_chords, chords), substring = true)
        onAllNodes(staff, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }

    private fun AppTestScope.songText() = File(songsFolder, SONG_FILE).readText()

    private companion object {
        const val SONG_FILE = "campfire_tests-a_tune.cho"
        const val SONG_TITLE = "A Tune"
        const val RENDER_TIMEOUT_MILLIS = 10_000L
    }
}
