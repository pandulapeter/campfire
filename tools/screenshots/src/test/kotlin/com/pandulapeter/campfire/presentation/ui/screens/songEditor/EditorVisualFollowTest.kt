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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.koin.mp.KoinPlatform
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The editor's Visual pane keeps the line its backing plays in view, as song details does, in a phone's window, never
 * the bars written elsewhere that the part is played over.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualFollowTest {

    @Test
    fun `the page brings the line played onto the screen while the backing plays`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openVisualPane()
        assertTrue(!isOnScreen(LAST_LINE), "The last verse was on the screen from the start.")
        tap(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        // The last verse's first bar, which it plays over the intro's first.
        metronome.beat(beatIndex = 0, accompanimentBar = GRID_BARS * VERSES)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isOnScreen(LAST_LINE) }
    }

    @Test
    fun `the page keeps to the part played over a hidden grid rather than to the grid written elsewhere`() = runAppTest(
        libraryFiles = mapOf(HIDDEN_SONG_PATH to HIDDEN_SONG.encodeToByteArray()),
    ) {
        openVisualPane(HIDDEN_TITLE)
        tap(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        // The break at the song's end, after every verse, brought onto the screen at its own place.
        metronome.beat(beatIndex = 0, accompanimentBar = GRID_BARS * VERSES)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isOnScreen(LAST_LINE) }
        waitForIdle()
        // The last verse, which lights the hidden riff's bars at the top of the page too.
        metronome.beat(beatIndex = 0, accompanimentBar = GRID_BARS * (VERSES - 1))
        waitForIdle()
        assertTrue(isOnScreen(LAST_LINE), "The page left the verse played for the hidden grid it is played over.")
    }

    @Test
    fun `the page stays at the line a chord is picked for while the backing plays on`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openVisualPane()
        tap(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        onNode(hasContentDescription(FIRST_LINE)).performScrollTo()
        waitForIdle()
        onNode(hasContentDescription(FIRST_LINE)).performTouchInput { click(Offset(CHORD_INSET, CHORD_INSET)) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        metronome.beat(beatIndex = 0, accompanimentBar = GRID_BARS * VERSES)
        waitForIdle()
        assertTrue(!isOnScreen(LAST_LINE), "The page left the line whose chord is being picked.")
    }

    /** Whether the line [line] is drawn whole inside the window. */
    private fun AppTestScope.isOnScreen(line: String) = onAllNodes(hasContentDescription(line)).fetchSemanticsNodes().any { node ->
        val bounds = node.boundsInRoot
        bounds.height > 0f && bounds.top >= 0f && bounds.bottom <= windowSize.height
    }

    private fun AppTestScope.openVisualPane(title: String = TITLE) {
        tap(hasText(title) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap((hasText(string(Res.string.backing_view_visual)) or hasContentDescription(string(Res.string.backing_view_visual))) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire visual follow test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_follow.cho"
        const val GRID_BARS = 2
        const val VERSES = 8
        const val CHORD_INSET = 4f
        const val FIRST_LINE = "[G]Paper boats number 1 on the [C]river"
        const val LAST_LINE = "[G]Embers in the [C]morning"
        val SONG = buildString {
            append("{title: $TITLE}\n{artist: Campfire Tests}\n\n{start_of_grid: label=\"Intro\"}\n| G . . . | C . . . |\n{end_of_grid}\n\n")
            repeat(VERSES - 1) { verse -> append("{start_of_verse}\n{x_campfire_over: Intro}\n[G]Paper boats number ${verse + 1} on the [C]river\n{end_of_verse}\n\n") }
            append("{start_of_verse}\n{x_campfire_over: Intro}\n$LAST_LINE\n{end_of_verse}\n")
        }
        const val HIDDEN_TITLE = "Campfire visual hidden follow test"
        const val HIDDEN_SONG_PATH = "songs/campfire_tests-editor_visual_hidden_follow.cho"

        /** A hidden riff at the top, every verse played over it, and a break of its own place at the end. */
        val HIDDEN_SONG = buildString {
            append("{title: $HIDDEN_TITLE}\n{artist: Campfire Tests}\n\n")
            append("{start_of_grid: label=\"Riff\"}\n{x_campfire_hidden}\n| G . . . | C . . . |\n{end_of_grid}\n\n")
            repeat(VERSES - 1) { verse ->
                append("{start_of_verse}\n{x_campfire_over: Riff}\n[G]Paper boats number ${verse + 1} on the [C]river\n{end_of_verse}\n\n")
            }
            append("{start_of_verse}\n{x_campfire_over: Riff}\n$LAST_LINE\n{end_of_verse}\n\n")
            append("{start_of_grid: label=\"Break\"}\n| Em . . . | D . . . |\n{end_of_grid}\n")
        }
    }
}
