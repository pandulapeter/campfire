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
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.metronome_stop
import com.pandulapeter.campfire.presentation.resources.song_details_backing_stop
import com.pandulapeter.campfire.presentation.resources.song_editor_preview
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.koin.mp.KoinPlatform
import kotlin.test.Test

/**
 * The song editor's Preview has the Visual pane's play and stop at its top end: it plays the song's backing from its
 * first bar as song details does, the first part's chip showing stop, and stops it again.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorPreviewTransportTest {

    @Test
    fun `the Preview’s play plays the song’s backing from the top and its stop stops it`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasText(string(Res.string.song_editor_preview)) and hasClickAction())
        val play = hasContentDescription(string(Res.string.metronome_start)) and hasClickAction()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(play).fetchSemanticsNodes().isNotEmpty() }
        // The editor's, over song details, whose dock has the click's.
        onAllNodes(play).onLast().performClick()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        // Played as song details plays it: the part heard shows stop on its chip too.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodes(hasContentDescription(string(Res.string.song_details_backing_stop)) and hasClickAction()).fetchSemanticsNodes().isNotEmpty()
        }
        onAllNodes(hasContentDescription(string(Res.string.metronome_stop)) and hasClickAction()).onLast().performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(play).fetchSemanticsNodes().isNotEmpty() }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire preview transport test"
        const val SONG_PATH = "songs/campfire_tests-editor_preview_transport.cho"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}

            {start_of_grid: label="Intro"}
            | G . . . | C . . . |
            {end_of_grid}

            {start_of_verse: Verse 1}
            [G]Amazing grace, how [C]sweet the sound
            {end_of_verse}
        """.trimIndent() + "\n"
    }
}
