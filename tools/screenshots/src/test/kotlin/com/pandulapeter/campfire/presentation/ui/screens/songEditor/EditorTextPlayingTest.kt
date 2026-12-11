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

import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_text
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.metronome_stop
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonPrimitive
import org.koin.mp.KoinPlatform
import kotlin.test.Test
import kotlin.test.assertNotEquals

/**
 * The song editor's Text pane lights what the backing plays, the grid bar heard at its own place and then the line sung
 * over it, in every notation the field may be written in: chords spelled apart from the file's (B as H, B♭ as Sib) still
 * match the grid they are sung over.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorTextPlayingTest {

    @Test
    fun `the Text pane lights the bar and the line heard in the standard notation`() = assertLit(notation = "standard")

    @Test
    fun `the Text pane lights the bar and the line heard in German notation`() = assertLit(notation = "german")

    @Test
    fun `the Text pane lights the bar and the line heard in Latin notation`() = assertLit(notation = "latin")

    @Test
    fun `the Text pane lights the bar and the line heard in Nashville notation`() = assertLit(notation = "nashville")

    @Test
    fun `the Text pane lights the bar and the line heard in Roman notation`() = assertLit(notation = "roman")

    @Test
    fun `the Text pane lights the bar and the line heard in Sargam notation`() = assertLit(notation = "sargam")

    private fun assertLit(notation: String) = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
        extraPreferences = mapOf("notation" to JsonPrimitive(notation)),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasText(string(Res.string.backing_view_text)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        val unlit = fieldPixels()

        tap(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { fieldPixels() != unlit }
        val barLit = fieldPixels()
        // The verse's first bar, sung over the intro's first: its line is lit in place of the grid's bar.
        metronome.beat(beatIndex = 0, accompanimentBar = GRID_BARS)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { fieldPixels().let { it != barLit && it != unlit } }
        waitForIdle()
        assertNotEquals(unlit, fieldPixels(), "Nothing is lit in $notation notation while a line is sung.")
        tap(hasContentDescription(string(Res.string.metronome_stop)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { fieldPixels() == unlit }
    }

    private fun AppTestScope.fieldPixels() = onNode(hasSetTextAction()).captureToImage().toPixelMap().let { pixels ->
        IntArray(pixels.width * pixels.height) { pixels.buffer[it] }.toList()
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire text playing test"
        const val SONG_PATH = "songs/campfire_tests-editor_text_playing.cho"
        const val GRID_BARS = 2
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {key: E}

            {start_of_grid: label="Ember intro"}
            | B | Bb |
            {end_of_grid}

            {start_of_verse}
            {x_campfire_over: Ember intro}
            [B]Paper boats on the [Bb]river
            {end_of_verse}

        """.trimIndent()
    }
}
