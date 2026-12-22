/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.runtime.MonotonicFrameClock
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayState
import com.pandulapeter.campfire.presentation.ui.backing.SungHeard
import com.pandulapeter.campfire.presentation.ui.backing.SungWordPlace
import com.pandulapeter.campfire.presentation.ui.backing.SungWords
import com.pandulapeter.campfire.presentation.ui.songView.model.SungLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest

/** A chorus and its recall are the same lines drawn twice, and only the drawing of the play heard is lit. */
class BackingFollowerTest {

    private val line = SungLine(ordinal = 0, line = 0)
    private val words = SungWords(from = SungWordPlace(line = 0, chord = 0, position = 0), until = null, color = null)

    // The chorus is drawn in the section 1 and recalled in the section 3.
    private val order = SongPlayOrder(gridLineSections = emptyMap(), sungLineSections = mapOf(line to listOf(1, 3)), heard = emptyList(), tabSections = emptyMap(), tuneSections = emptyMap())

    @Test
    fun `the chorus written is lit alone while it is heard`() = runTest { assertEquals(listOf(1f, 0f), lightsWhileHeard(occurrence = 0)) }

    @Test
    fun `the recall is lit alone while it is heard`() = runTest { assertEquals(listOf(0f, 1f), lightsWhileHeard(occurrence = 1)) }

    @Test
    fun `words first drawn while they are heard are lit at once in the play heard alone`() {
        val follower = BackingFollower(backingHearing(occurrence = 1))
        val lights = listOf(1, 3).map { follower.sungWordsOf(PlayedPart.Sung(it, line), SungText(LENGTH), order).alphaOf(words) }
        assertEquals(listOf(0f, 1f), lights)
    }

    /** How lit the chord is in the chorus and in its recall, once the light is on, the words checked to be lit alike. */
    private suspend fun TestScope.lightsWhileHeard(occurrence: Int): List<Float> {
        val follower = BackingFollower(backingHearing(occurrence))
        follower.order = order
        val places = listOf(1, 3).map { PlayedPart.Sung(it, line) }
        val chordLights = places.map(follower::sungChordOf)
        val wordLights = places.map { follower.sungWordsOf(it, SungText(LENGTH), order) }
        backgroundScope.launch(VirtualFrameClock(this)) { follower.follow() }
        advanceTimeBy(1_000)
        return chordLights.map { it.alphaOf(0) }.also { assertEquals(it, wordLights.map { light -> light.alphaOf(words) }) }
    }

    private fun backingHearing(occurrence: Int) = GridBacking(
        playStateOf = { BackingPlayState.Stopped },
        heardBars = emptyList(),
        hearing = BackingHearingOf(beat = { null }, sung = { SungHeard(sung = 0, occurrence = occurrence, line = 0, chord = 0, words = words) }),
        progressOf = { _, _ -> null },
        styleOf = { null },
        isPressedBySpace = { false },
        isPlayable = { true },
        onPlayStop = {},
        onStyleSelected = null,
    )

    /** Draws a frame every 16 ms of the test's own time, for the lights' crossfades. */
    private class VirtualFrameClock(private val scope: TestScope) : MonotonicFrameClock {
        override suspend fun <R> withFrameNanos(onFrame: (frameTimeNanos: Long) -> R): R {
            delay(16)
            return onFrame(scope.currentTime * 1_000_000)
        }
    }

    private companion object {
        const val LENGTH = 12
    }
}
