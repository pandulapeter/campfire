/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.autoScroll

import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.ui.metronome.SongTiming
import com.pandulapeter.campfire.presentation.ui.songView.SongRows
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes

internal class AutoScrollTrackTest {

    @Test
    fun `a line moves at its own height per line time - however tall it is drawn`() {
        val track = trackOf(tops = listOf(0, 100, 300), bottoms = listOf(100, 300, 400), playedLines = listOf(1, 1, 1))!!
        assertEquals(25f, track.speedAt(position = 50f, secondsPerLine = 4.0))
        assertEquals(50f, track.speedAt(position = 150f, secondsPerLine = 4.0))
        assertEquals(3.0, track.lineCount)
    }

    @Test
    fun `what plays no line is passed at the speed the song averages over its lines`() {
        val track = trackOf(tops = listOf(0, 200, 300), bottoms = listOf(200, 300, 500), playedLines = listOf(0, 1, 1))!!
        // The lines span 100 and 200 pixels: 150 a line, over 3 seconds.
        assertEquals(50f, track.speedAt(position = 10f, secondsPerLine = 3.0))
        assertEquals(2.0, track.lineCount)
    }

    @Test
    fun `a position above the first line is played at the first one’s speed`() {
        val track = trackOf(tops = listOf(100, 200), bottoms = listOf(200, 300), playedLines = listOf(2, 1))!!
        assertEquals(25f, track.speedAt(position = 0f, secondsPerLine = 2.0))
    }

    @Test
    fun `through the lead-in the line played moves down over the lines at the song’s top at their speed`() {
        val track = trackOf(tops = listOf(100, 200, 400), bottoms = listOf(200, 400, 500), playedLines = listOf(1, 1, 1))!!
        assertEquals(100f, track.leadInPosition(seconds = 0.0, secondsPerLine = 4.0))
        assertEquals(150f, track.leadInPosition(seconds = 2.0, secondsPerLine = 4.0))
        assertEquals(300f, track.leadInPosition(seconds = 6.0, secondsPerLine = 4.0))
    }

    @Test
    fun `a chunk of no height plays none of its lines`() {
        val track = trackOf(tops = listOf(0, 100, 100), bottoms = listOf(100, 100, 200), playedLines = listOf(1, 3, 1))!!
        assertEquals(2.0, track.lineCount)
        assertEquals(25f, track.speedAt(position = 150f, secondsPerLine = 4.0))
    }

    @Test
    fun `a stretch is timed by the speed of every chunk it crosses - past either end at the speed of the end’s chunk`() {
        val track = trackOf(tops = listOf(0, 100, 300), bottoms = listOf(100, 300, 400), playedLines = listOf(1, 1, 1))!!
        // 50 pixels at 25 a second, then 100 at 50 a second.
        assertEquals(4.0, track.secondsBetween(from = 50f, to = 200f, secondsPerLine = 4.0))
        // 100 pixels before the first chunk at its 25 a second, and 100 past the last at its 25 a second.
        assertEquals(4.0, track.secondsBetween(from = -100f, to = 0f, secondsPerLine = 4.0))
        assertEquals(4.0, track.secondsBetween(from = 400f, to = 500f, secondsPerLine = 4.0))
        assertEquals(0.0, track.secondsBetween(from = 200f, to = 100f, secondsPerLine = 4.0))
    }

    @Test
    fun `the lead-in plays the lines from the first one to the reading line - none where the first starts below it`() {
        // A title of no played line above lines of 100 and 200 pixels: 100 pixels at 25 a second, then 50 at 50 a second.
        val track = trackOf(tops = listOf(0, 60, 160), bottoms = listOf(60, 160, 360), playedLines = listOf(0, 1, 1))!!
        assertEquals(5.0, track.leadInSeconds(readingLine = 210f, secondsPerLine = 4.0))
        assertEquals(0.0, track.leadInSeconds(readingLine = 40f, secondsPerLine = 4.0))
    }

    @Test
    fun `a song with no line to play has no track`() {
        assertNull(trackOf(tops = listOf(0), bottoms = listOf(100), playedLines = listOf(0)))
        assertNull(AutoScrollTrack.of(SongRows()))
    }

    @Test
    fun `a song with no line to play passes a screen height in a line’s time`() {
        val rows = SongRows(lineTops = listOf(0, 1000, 2000), lineBottoms = listOf(1000, 2000, 3000), lineSections = listOf(0, 1, 2), playedLines = listOf(0, 0, 0))
        val track = AutoScrollTrack.of(rows, screenHeight = { 1000 })!!
        assertEquals(3.0, track.lineCount)
        assertEquals(250f, track.speedAt(position = 333f, secondsPerLine = 4.0))
    }

    @Test
    fun `rows with no height or no screen measured give no track`() {
        val flat = SongRows(lineTops = listOf(0, 0), lineBottoms = listOf(0, 0), lineSections = listOf(0, 1), playedLines = listOf(0, 0))
        assertNull(AutoScrollTrack.of(flat, screenHeight = { 1000 }))
        val pictures = SongRows(lineTops = listOf(0, 1000), lineBottoms = listOf(1000, 2000), lineSections = listOf(0, 1), playedLines = listOf(0, 0))
        assertNull(AutoScrollTrack.of(pictures, screenHeight = { 0 }))
    }

    @Test
    fun `a song’s own duration is shared out over its lines and without one two bars a line are played at its tempo`() {
        assertEquals(5.0, ownSecondsPerLine(duration = 3.minutes, lineCount = 36.0, bpm = 120, beatsPerBar = 4))
        assertEquals(4.0, ownSecondsPerLine(duration = null, lineCount = 36.0, bpm = 120, beatsPerBar = 4))
        assertEquals(6.0, ownSecondsPerLine(duration = null, lineCount = 36.0, bpm = 60, beatsPerBar = 3))
    }

    @Test
    fun `a line after a change of tempo or time takes two of its own bars`() {
        // Four lines of 100 pixels, the last two after a change to half the tempo.
        val rows = SongRows(
            lineTops = listOf(0, 100, 200, 300),
            lineBottoms = listOf(100, 200, 300, 400),
            lineSections = listOf(0, 1, 3, 4),
            playedLines = listOf(1, 1, 1, 1),
        )
        val pace = SongAutoScroller.OwnPace(bpm = 120, beatsPerBar = 4)
        val slower = SongTiming(index = 0, bpm = 60, timeSignature = TimeSignature.COMMON_TIME)
        val track = AutoScrollTrack.of(rows, stretchWeights = listOf(2 to pace.weightOf(slower)))!!
        assertEquals(25f, track.speedAt(position = 150f, secondsPerLine = 4.0))
        assertEquals(12.5f, track.speedAt(position = 250f, secondsPerLine = 4.0))
        assertEquals(4.0 + 4.0 + 8.0 + 8.0, track.secondsBetween(from = 0f, to = 400f, secondsPerLine = 4.0))
        // A duration of the whole song is shared out by how long each line plays: the slow lines take twice the fast ones'.
        assertEquals(6.0, track.lineCount)
        assertEquals(10.0, pace.copy(duration = 1.minutes).secondsPerLine(track.lineCount))
    }

    @Test
    fun `a stretch is weighed by its bar against the opening’s`() {
        val pace = SongAutoScroller.OwnPace(bpm = 120, beatsPerBar = 4)
        assertEquals(1.5, pace.weightOf(SongTiming(index = 0, bpm = 120, timeSignature = TimeSignature(beats = 6, unit = 8))))
        assertEquals(0.5, pace.weightOf(SongTiming(index = 0, bpm = 240, timeSignature = TimeSignature.COMMON_TIME)))
        // A song that names no tempo keeps its pace through a change of time.
        assertEquals(0.75, pace.weightOf(SongTiming(index = 0, bpm = null, timeSignature = TimeSignature(beats = 3, unit = 4))))
    }

    @Test
    fun `a faster speed shortens every line by as much`() {
        assertEquals(2.0, secondsPerLineAt(ownSecondsPerLine = 4.0, speedPercent = 200))
        assertEquals(4.0, secondsPerLineAt(ownSecondsPerLine = 4.0, speedPercent = SongLayout.DEFAULT_AUTO_SCROLL_SPEED))
    }

    @Test
    fun `the slider’s ends are the range’s and its middle the song’s own pace and a speed near that snaps to it`() {
        assertEquals(SongLayout.AUTO_SCROLL_SPEED_RANGE.first, autoScrollSpeedAt(0f))
        assertEquals(SongLayout.AUTO_SCROLL_SPEED_RANGE.last, autoScrollSpeedAt(1f))
        assertEquals(SongLayout.DEFAULT_AUTO_SCROLL_SPEED, autoScrollSpeedAt(0.5f))
        assertEquals(SongLayout.DEFAULT_AUTO_SCROLL_SPEED, autoScrollSpeedAt(autoScrollSpeedFraction(102)))
        assertEquals(150, autoScrollSpeedAt(autoScrollSpeedFraction(150)))
    }

    private fun trackOf(tops: List<Int>, bottoms: List<Int>, playedLines: List<Int>) = AutoScrollTrack.of(
        SongRows(lineTops = tops, lineBottoms = bottoms, lineSections = tops.indices.toList(), playedLines = playedLines),
    )
}
