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
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_text
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.koin.mp.KoinPlatform
import kotlin.test.Test

/** The first step back from the song editor while its backing plays stops it and stays; the next one leaves. */
@OptIn(ExperimentalTestApi::class)
internal class EditorBackStopTest {

    @Test
    fun `a step back from the editor stops its backing before a second one leaves`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        val textTab = (hasText(string(Res.string.backing_view_text)) or hasContentDescription(string(Res.string.backing_view_text))) and hasClickAction()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(textTab).fetchSemanticsNodes().isNotEmpty() }
        tap(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value is MetronomePlayback.Playing }

        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
        waitForIdle()
        onNode(textTab).assertExists("The step back that stopped the backing left the editor.")

        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(textTab).fetchSemanticsNodes().isEmpty() }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire editor back stop test"
        const val SONG_PATH = "songs/campfire_tests-editor_back_stop.cho"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}

            {start_of_grid: label="Intro"}
            | G | C |
            {end_of_grid}

            {start_of_verse}
            {x_campfire_over: Intro}
            [G]Sparks over the [C]water
            {end_of_verse}

        """.trimIndent()
    }
}
