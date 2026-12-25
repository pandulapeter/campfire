/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.metronome

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The turns the play and stop mark takes, played to their ends or changed midway. */
internal class PlayStopTurnTest {

    @Test
    fun `every toggle from rest turns a quarter clockwise and ends upright`() {
        var pose = PlayStopPose.atRest(isPlaying = false)
        repeat(9) { toggle ->
            val isPlaying = toggle % 2 == 0
            val turn = PlayStopTurn.of(pose, isPlaying)
            assertEquals(90f, turn.to.turn - turn.from.turn)
            assertEquals(pose.turn.mod(180f), turn.from.turn.mod(180f), "The mark jumped as the turn began.")
            assertUpright(turn.to, isPlaying)
            pose = turn.at(1f)
        }
    }

    @Test
    fun `a change made midway goes on clockwise from where the mark is and ends upright`() {
        listOf(true, false).forEach { isPlaying ->
            listOf(0.1f, 0.5f, 0.9f).forEach { fraction ->
                val pose = PlayStopTurn.of(PlayStopPose.atRest(!isPlaying), isPlaying).at(fraction)
                val back = PlayStopTurn.of(pose, !isPlaying)
                assertEquals(pose, back.at(0f))
                assertTrue(back.to.turn > pose.turn, "The mark turned back.")
                assertUpright(back.to, !isPlaying)
            }
        }
    }

    @Test
    fun `a turn never leans back nor overshoots`() {
        val turn = PlayStopTurn.of(PlayStopPose.atRest(isPlaying = true), isPlaying = false)
        val turns = (0..20).map { turn.at(it / 20f).turn }
        assertEquals(turns.sorted(), turns)
        assertEquals(turn.from.turn, turns.first())
        assertEquals(turn.to.turn, turns.last())
    }

    /** The triangle stands upright a whole turn on alone, the bars half a turn on too. */
    private fun assertUpright(pose: PlayStopPose, isPlaying: Boolean) = if (isPlaying) {
        assertEquals(90f to 1f, pose.turn.mod(180f) to pose.morph)
    } else {
        assertEquals(0f to 0f, pose.turn.mod(360f) to pose.morph)
    }
}
