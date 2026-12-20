/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songInfo

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_duration
import com.pandulapeter.campfire.presentation.resources.song_details_duration_backing
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
internal class SongInfoBackingDurationTest {

    /** Four bars of the intro and four of the verse at 120 in 4/4, then two bars of 3/4 at 60: 16 s + 6 s. */
    @Test
    fun `a song writing no duration shows its backing’s length under a label of its own`() = runAppTest(songs = listOf(SONG)) {
        tap(hasText(TITLE) and hasClickAction())
        tap(hasText(TITLE, substring = true) and hasClickAction())
        waitUntil(timeoutMillis = 10_000) { onAllNodes(hasText(string(Res.string.song_details_duration_backing))).fetchSemanticsNodes().size == 1 }
        waitUntil(timeoutMillis = 10_000) { onAllNodes(hasText("0:22")).fetchSemanticsNodes().size == 1 }
        // The file's own label is the editor's field, which stays empty: the length is never taken for the file's.
        waitUntil(timeoutMillis = 10_000) { onAllNodes(hasText(string(Res.string.song_details_duration))).fetchSemanticsNodes().isEmpty() }
    }

    private companion object {
        const val SONG = "campfire_tests-a_song_with_a_backing.cho"
        const val TITLE = "A Song with a Backing"
    }
}
