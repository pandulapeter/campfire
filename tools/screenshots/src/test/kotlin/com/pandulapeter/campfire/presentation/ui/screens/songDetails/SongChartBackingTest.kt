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

import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_groove_automatic
import com.pandulapeter.campfire.presentation.resources.song_details_backing_groove
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.koin.mp.KoinPlatform
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The backing of a song written as a chart: a grid row over each sung line, bars of two beats among bars of four, a named
 * grid, and a chorus that is a grid on a card. Every grid plays in the song's order, each heading offers it (the lyric
 * paragraph's for its lone rows, the card's title for its grid), the bar heard is lit in a lone row too, and a groove
 * picked on the paragraph is written to each of its rows.
 */
@OptIn(ExperimentalTestApi::class)
internal class SongChartBackingTest {

    @Test
    fun `every grid of a chart plays from any heading and its short bars are short`() = runAppTest(libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray())) {
        openSong()
        // The named grid's, the lyric paragraph's for its two rows, and the chorus card's.
        assertEquals(3, onAllNodes(playButton()).fetchSemanticsNodes().size, "A heading over the chart's grids offered no play button.")
        onAllNodes(playButton())[1].performClick()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        val accompaniment = (metronome.playback.value as MetronomePlayback.Playing).pattern.accompaniment!!
        assertEquals(9, accompaniment.bars, "The engine was not handed every grid's bars.")
        assertEquals(mapOf(2 to 2, 6 to 2), accompaniment.shortBars, "A two-beat bar was not played as two beats.")
        // The first lone row's two bars, under the paragraph's lyrics.
        metronome.beat(beatIndex = 0, accompanimentBar = 3)
        waitForIdle()
        val firstBarLit = screen()
        metronome.beat(beatIndex = 0, accompanimentBar = 4)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { screen() != firstBarLit }
    }

    @Test
    fun `a groove picked on a lyric paragraph is written to each of its grid rows`() = runAppTest(libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray())) {
        openSong()
        assertEquals(3, onAllNodes(grooveChip()).fetchSemanticsNodes().size, "A heading over the chart's grids offered no groove.")
        onAllNodes(grooveChip())[1].performClick()
        val folk = hasText(FOLK) and hasClickAction() and hasAnyAncestor(isDialog())
        onNode(folk).performScrollTo()
        tap(folk)
        waitForLibrary { ChordProGridSections.groovesOf(songFile().readText()) == listOf(null, FOLK_ID, FOLK_ID, null) }
    }

    private fun AppTestScope.openSong() {
        tap(hasText(TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(playButton()).fetchSemanticsNodes().size >= 3 }
    }

    private fun AppTestScope.playButton() = hasContentDescription(string(Res.string.song_details_backing_play)) and hasClickAction()

    private fun AppTestScope.grooveChip() =
        hasContentDescription(text(Res.string.song_details_backing_groove, string(Res.string.backing_groove_automatic))) and hasClickAction()

    /** The app's window, the first root: a press leaves the play button's tooltip up as a root of its own. */
    private fun AppTestScope.screen() = onAllNodes(isRoot()).onFirst().captureToImage().toPixelMap().let { pixels ->
        IntArray(pixels.width * pixels.height) { pixels.buffer[it] }.toList()
    }

    private fun AppTestScope.songFile() = File(library, SONG_PATH)

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire chart backing test"
        const val SONG_PATH = "songs/campfire_tests-chart_backing.cho"
        const val FOLK = "Folk"
        const val FOLK_ID = "folk"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {time: 4/4}

            {start_of_grid: label="Intro"}
            | F . . . | Am . . . | G . |
            {end_of_grid}

            {start_of_grid}
            | C . . . | Dm . . . |
            {end_of_grid}
            Lanterns drifting down the lane
            {start_of_grid}
            | Dm . Am . | G . |
            {end_of_grid}
            Paper folded in the rain

            {start_of_chorus}
            {start_of_grid}
            | F . . . | G . . . |
            {end_of_grid}
            {end_of_chorus}
        """.trimIndent() + "\n"
    }
}
