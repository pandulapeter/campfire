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
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.performScrollTo
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.song_details_backing_stop
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.koin.mp.KoinPlatform
import kotlin.test.Test
import kotlin.test.assertFalse

/**
 * The editor's Visual pane follows the backing as song details does: the line sung lit once the backing is started from a
 * pane opened while stopped, the part heard showing stop, and what was played dimmed.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualPlayingTest {

    @Test
    fun `a line sung over a grid is lit once the backing plays from a pane opened while stopped`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
        val line = hasContentDescription(VERSE_LINE)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(line).fetchSemanticsNodes().isNotEmpty() }
        onNode(line).performScrollTo()
        val unlit = pixelsOf(line)

        tap(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        // The verse's first bar, which it sings over the intro's first.
        metronome.beat(beatIndex = 0, accompanimentBar = GRID_BARS)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { pixelsOf(line) != unlit }
    }

    @Test
    fun `the part heard shows stop and a part played is dimmed as on song details while the transport plays`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
        val line = hasContentDescription(VERSE_LINE)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(line).fetchSemanticsNodes().isNotEmpty() }
        onNode(line).performScrollTo()
        val stop = hasContentDescription(string(Res.string.song_details_backing_stop)) and hasClickAction()

        tap(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        // The verse's first bar: its play chip, not pressed, shows stop as the part heard, as song details' does.
        metronome.beat(beatIndex = 0, accompanimentBar = GRID_BARS)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(stop).fetchSemanticsNodes().size == 1 }
        val sung = pixelsOf(line)
        // The second verse's first bar: the first one, sung, is dimmed.
        metronome.beat(beatIndex = 0, accompanimentBar = GRID_BARS * 2)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(stop).fetchSemanticsNodes().size == 1 && pixelsOf(line) != sung }
    }

    @Test
    fun `the page goes to each part as it starts to be heard and back to one heard again`() = runAppTest(
        libraryFiles = mapOf(LONG_SONG_PATH to LONG_SONG.encodeToByteArray()),
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        tap(hasText(LONG_TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        val first = hasContentDescription("[G]Verse 1 on the [C]river")
        val last = hasContentDescription("[G]Verse $LONG_SONG_VERSES on the [C]river")
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isShown(first) }
        assertFalse(isShown(last), "The last part was on the screen from the start.")

        tap(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        repeat(2) {
            metronome.beat(beatIndex = 0, accompanimentBar = GRID_BARS * LONG_SONG_VERSES)
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isShown(last) }
            metronome.beat(beatIndex = 0, accompanimentBar = GRID_BARS)
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isShown(first) }
        }
    }

    /** Whether a node [matcher] matches is on the screen: a part far from it is not composed at all. */
    private fun AppTestScope.isShown(matcher: SemanticsMatcher) = onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() && onNode(matcher).isDisplayed()

    private fun AppTestScope.pixelsOf(matcher: SemanticsMatcher) = onNode(matcher).captureToImage().toPixelMap().let { pixels ->
        IntArray(pixels.width * pixels.height) { pixels.buffer[it] }.toList()
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire visual playing test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_playing.cho"
        const val INTRO = "Ember intro"
        const val GRID_BARS = 2
        const val VERSE_LINE = "[G]Paper boats on the [C]river"
        const val LONG_TITLE = "Campfire visual following test"
        const val LONG_SONG_PATH = "songs/campfire_tests-editor_visual_following.cho"
        const val LONG_SONG_VERSES = 12
        val LONG_SONG = "{title: $LONG_TITLE}\n{artist: Campfire Tests}\n\n" +
            "{start_of_grid: label=\"$INTRO\"}\n| G . . . | C . . . |\n{end_of_grid}\n" +
            (1..LONG_SONG_VERSES).joinToString("") { "\n{start_of_verse}\n{x_campfire_over: $INTRO}\n[G]Verse $it on the [C]river\n{end_of_verse}\n" }
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}

            {start_of_grid: label="$INTRO"}
            | G . . . | C . . . |
            {end_of_grid}

            {start_of_verse}
            {x_campfire_over: $INTRO}
            $VERSE_LINE
            {end_of_verse}

            {start_of_verse}
            {x_campfire_over: $INTRO}
            [G]Lanterns on the [C]water
            {end_of_verse}

        """.trimIndent()
    }
}
