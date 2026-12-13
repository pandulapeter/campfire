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

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_backing_heard_part
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play
import com.pandulapeter.campfire.presentation.resources.song_details_backing_stop
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.koin.mp.KoinPlatform
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A tab's backing on the song's screen, over Amazing Grace's picking pattern: the play chip on the tab's heading loops
 * the tab alone where the song does not play it, lighting the bar and the moment heard; where its file plays it at its
 * place, the chip plays the song from the tab, and the backing goes on into the verse after it.
 */
@OptIn(ExperimentalTestApi::class)
internal class SongTabBackingTest {

    @Test
    fun `a tab the song does not play loops alone from its chip and lights the moment heard`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to song(isPlayed = false).encodeToByteArray()),
    ) {
        openSong()
        val chip = tabChip()
        chip.performScrollTo()
        waitForIdle()
        val unlit = tabArea()
        chip.performClick()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        val accompaniment = (metronome.playback.value as MetronomePlayback.Playing).pattern.accompaniment!!
        assertEquals(TAB_BARS, accompaniment.bars, "The chip did not loop the tab's bars alone.")
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { heardPart() == text(Res.string.song_details_backing_heard_part, TAB_LABEL) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { tabArea() != unlit }
        val firstMoment = tabArea()
        // The bar heard stays the same: only the moment lit within it moves on with the beat.
        metronome.beat(beatIndex = 1, accompanimentBar = 0)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { tabArea() != firstMoment }
        onAllNodes(stopButton()).onLast().performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
    }

    @Test
    fun `a tab the song plays starts the song’s backing from its chip and the backing follows into the verse`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to song(isPlayed = true).encodeToByteArray()),
    ) {
        openSong()
        val chip = tabChip()
        chip.performScrollTo()
        waitForIdle()
        chip.performClick()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        val accompaniment = (metronome.playback.value as MetronomePlayback.Playing).pattern.accompaniment!!
        assertEquals(INTRO_BARS, accompaniment.startBar, "The chip did not start the song's backing at the tab.")
        assertTrue(accompaniment.bars > INTRO_BARS + TAB_BARS, "The song's backing did not go on after the tab.")
        metronome.beat(beatIndex = 0, accompanimentBar = INTRO_BARS)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { heardPart() == text(Res.string.song_details_backing_heard_part, TAB_LABEL) }
        metronome.beat(beatIndex = 0, accompanimentBar = INTRO_BARS + TAB_BARS)
        // A verse sung over a grid is named by that grid, and the intro's own bars were the loop's first sixteen.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { heardPart() == text(Res.string.song_details_backing_heard_part, INTRO_LABEL) }
        onAllNodes(stopButton()).onLast().performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
    }

    private fun AppTestScope.openSong() {
        tap(hasText(TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(playButton()).fetchSemanticsNodes().size >= 2 }
    }

    /** The play chip on the tab's heading: the one level with its label. */
    private fun AppTestScope.tabChip(): SemanticsNodeInteraction {
        val label = onNode(hasText(TAB_LABEL)).fetchSemanticsNode().boundsInRoot
        val chips = onAllNodes(playButton())
        val index = chips.fetchSemanticsNodes().indices.minBy { abs(chips[it].fetchSemanticsNode().boundsInRoot.center.y - label.center.y) }
        return chips[index]
    }

    /** The pixels under the tab's heading, where its staff is drawn, so that the heading's own fill is left out. */
    private fun AppTestScope.tabArea(): List<Int> {
        val label = onNode(hasText(TAB_LABEL)).fetchSemanticsNode().boundsInRoot
        val pixels = onAllNodes(isRoot()).onFirst().captureToImage().toPixelMap()
        val area = Rect(0f, label.bottom + 8f, pixels.width.toFloat(), minOf(pixels.height.toFloat(), label.bottom + 160f))
        return buildList {
            for (y in area.top.toInt() until area.bottom.toInt()) for (x in 0 until pixels.width) add(pixels.buffer[y * pixels.width + x])
        }
    }

    /** The part the dock's Stop names to a screen reader. */
    private fun AppTestScope.heardPart() =
        onAllNodes(stopButton()).fetchSemanticsNodes().lastOrNull()?.config?.getOrNull(SemanticsProperties.StateDescription)

    private fun AppTestScope.stopButton() = hasContentDescription(string(Res.string.song_details_backing_stop)) and hasClickAction()

    private fun AppTestScope.playButton() = hasContentDescription(string(Res.string.song_details_backing_play)) and hasClickAction()

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Amazing Grace"
        const val SONG_PATH = "songs/john_newton-amazing_grace.cho"
        const val TAB_LABEL = "Picking pattern"
        const val INTRO_LABEL = "Intro"
        const val INTRO_BARS = 16
        const val TAB_BARS = 6

        /**
         * The screenshot library's Amazing Grace, its picking pattern played in the song or not ([isPlayed]), and its first
         * verse sung over the intro's grid, so that the song's backing goes on after the tab.
         */
        fun song(isPlayed: Boolean) = """
            {title: $TITLE}
            {artist: John Newton}
            {key: G}
            {tempo: 80}
            {time: 3/4}

            {start_of_intro}
            {start_of_grid: label="$INTRO_LABEL"}
            | G . . | G7 . . | C . . | G . . |
            | G . . | G . . | D . . | D . . |
            | G . . | G7 . . | C . . | G . . |
            | Em . . | D . . | G . . | G . . |
            {end_of_grid}
            {end_of_intro}

            {start_of_tab: $TAB_LABEL}
            ${if (isPlayed) "{x_campfire_tab: play=\"true\"}" else ""}
              G             G7            C
            e|-------3-----|-------1-----|-------0-----|
            B|-----0---0---|-----0---0---|-----1---1---|
            G|---0-------0-|---0-------0-|---0-------0-|
            D|-------------|-------------|-------------|
            A|-------------|-------------|-3-----------|
            E|-3-----------|-3-----------|-------------|

              Em            D             G
            e|-------0-----|-------2-----|-------3-----|
            B|-----0---0---|-----3---3---|-----0---0---|
            G|---0-------0-|---2-------2-|---0-------0-|
            D|-------------|-0-----------|-------------|
            A|-------------|-------------|-------------|
            E|-0-----------|-------------|-3-----------|
            {end_of_tab}

            {start_of_verse}
            {x_campfire_over: $INTRO_LABEL}
            A[G]mazing [G7]grace, how [C]sweet the [G]sound
            That saved a wretch like [D]me.
            I [G]once was [G7]lost, but [C]now I'm [G]found;
            Was [Em]blind, but [D]now I [G]see.
            {end_of_verse}
        """.trimIndent().replace("\n\n  G", "\n  G") + "\n"
    }
}
