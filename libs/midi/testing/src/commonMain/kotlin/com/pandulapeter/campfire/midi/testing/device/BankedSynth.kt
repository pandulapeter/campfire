/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.midi.testing.device

import kotlin.time.ComparableTimeMark
import kotlin.time.Duration

/**
 * A synth of no brand with banks of programs: a bank select waits for the next program change, which takes the program
 * from the bank last selected.
 *
 * @param channel From 0, or null for a device that listens on all of them.
 * @param bankSettling How long after a bank select a program is missed, as older devices are reported to.
 */
class BankedSynth(
    private val channel: Int? = 0,
    private val bankSettling: Duration = Duration.ZERO,
) : SimulatedDevice() {

    /** The sound it is on, null before any was picked. */
    var sound: Sound? = null
        private set

    private var bankCoarse = 0
    private var bankFine = 0
    private var bankSelectedAt: ComparableTimeMark? = null

    override fun onControlChange(channel: Int, controller: Int, value: Int, at: ComparableTimeMark): Answer {
        if (!isHeard(channel)) return Answer.IGNORED
        when (controller) {
            0 -> bankCoarse = value
            32 -> bankFine = value
            else -> return Answer.UNEXPECTED
        }
        bankSelectedAt = at
        return Answer.TAKEN
    }

    override fun onProgramChange(channel: Int, program: Int, at: ComparableTimeMark): Answer {
        val isSettling = bankSelectedAt?.let { at - it < bankSettling } ?: false
        if (!isHeard(channel) || isSettling) return Answer.IGNORED
        sound = Sound(bankCoarse = bankCoarse, bankFine = bankFine, program = program)
        return Answer.TAKEN
    }

    private fun isHeard(channel: Int) = this.channel == null || this.channel == channel

    /** A program and the two halves of its bank's number, all as sent, from 0. */
    data class Sound(val bankCoarse: Int, val bankFine: Int, val program: Int)
}
