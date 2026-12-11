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

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_text
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.metronome_stop
import com.pandulapeter.campfire.presentation.resources.song_details_backing_stop
import com.pandulapeter.campfire.presentation.resources.song_editor_preview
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
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The song editor's Preview's floating play button plays the song's backing from its first bar as song details does,
 * the first part's chip showing stop, and Space stops it again, the button showing play. Whatever plays goes on between
 * the Preview and Visual, each showing the part heard whichever pane started it, and stops with Text.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorPreviewPlayTest {

    @Test
    fun `the Preview’s play button plays the song’s backing from the top and Space stops it`() = runAppTest(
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
        val accompaniment = (metronome.playback.value as MetronomePlayback.Playing).pattern.accompaniment!!
        assertEquals(0, accompaniment.startBar, "Play did not start the backing at the song's first bar.")
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        // Played as song details plays it: the part heard shows stop on its chip.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(stopChip()).fetchSemanticsNodes().isNotEmpty() }
        pressSpace()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(stopChip()).fetchSemanticsNodes().isEmpty() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(play).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `the backing plays on through every pane and stops from Text`() = runAppTest(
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
        onAllNodes(play).onLast().performClick()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value is MetronomePlayback.Playing }
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        waitForIdle()
        assertTrue(metronome.playback.value is MetronomePlayback.Playing, "Visual picked, the Preview's backing stopped.")
        tap(hasText(string(Res.string.song_editor_preview)) and hasClickAction())
        waitForIdle()
        assertTrue(metronome.playback.value is MetronomePlayback.Playing, "The Preview picked again, the backing stopped.")
        tap(hasText(string(Res.string.backing_view_text)) and hasClickAction())
        waitForIdle()
        assertTrue(metronome.playback.value is MetronomePlayback.Playing, "Text picked, the backing stopped.")
        // The one play and stop is over the Text pane too.
        onAllNodes(hasContentDescription(string(Res.string.metronome_stop)) and hasClickAction()).onLast().performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
    }

    @Test
    fun `the part heard shows stop in the Preview while Visual’s backing plays`() = assertPreviewFollowsVisual(notation = "standard")

    @Test
    fun `the part heard shows stop in the Preview while Visual’s backing plays in German notation`() = assertPreviewFollowsVisual(notation = "german")

    @Test
    fun `the part heard shows stop in the Preview while Visual’s backing plays in Latin notation`() = assertPreviewFollowsVisual(notation = "latin")

    @Test
    fun `the part heard shows stop on Visual while the Preview’s backing plays`() = assertVisualFollowsPreview(notation = "standard")

    @Test
    fun `the part heard shows stop on Visual while the Preview’s backing plays in German notation`() = assertVisualFollowsPreview(notation = "german")

    @Test
    fun `the part heard shows stop on Visual while the Preview’s backing plays in Latin notation`() = assertVisualFollowsPreview(notation = "latin")

    private fun assertPreviewFollowsVisual(notation: String) = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
        extraPreferences = mapOf("notation" to JsonPrimitive(notation)),
    ) {
        openEditor()
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        val metronome = play()
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(stopChip()).fetchSemanticsNodes().isNotEmpty() }
        tap(hasText(string(Res.string.song_editor_preview)) and hasClickAction())
        // The verse's first bar, sung over the intro: its chip shows stop in the Preview too.
        metronome.beat(beatIndex = 0, accompanimentBar = GRID_BARS)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(stopChip()).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun assertVisualFollowsPreview(notation: String) = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
        extraPreferences = mapOf("notation" to JsonPrimitive(notation)),
    ) {
        openEditor()
        tap(hasText(string(Res.string.song_editor_preview)) and hasClickAction())
        val metronome = play()
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(stopChip()).fetchSemanticsNodes().isNotEmpty() }
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        metronome.beat(beatIndex = 0, accompanimentBar = GRID_BARS)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(stopChip()).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun AppTestScope.openEditor() {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
    }

    /** Presses the editor's play button, over song details' dock with the click's, and waits for the backing. */
    private fun AppTestScope.play(): SilentMetronome {
        val play = hasContentDescription(string(Res.string.metronome_start)) and hasClickAction()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(play).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(play).onLast().performClick()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        return metronome
    }

    // The app's own root: the button's tooltip, shown after the click, is a root of its own.
    private fun AppTestScope.pressSpace() = onAllNodes(isRoot()).onFirst().performKeyInput { pressKey(Key.Spacebar) }

    private fun AppTestScope.stopChip() = hasContentDescription(string(Res.string.song_details_backing_stop)) and hasClickAction()

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val GRID_BARS = 2
        const val TITLE = "Campfire preview play test"
        const val SONG_PATH = "songs/campfire_tests-editor_preview_play.cho"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}

            {start_of_grid: label="Intro"}
            | B . . . | Bb . . . |
            {end_of_grid}

            {start_of_verse: Verse 1}
            {x_campfire_over: Intro}
            [B]Amazing grace, how [Bb]sweet the sound
            {end_of_verse}
        """.trimIndent() + "\n"
    }
}
