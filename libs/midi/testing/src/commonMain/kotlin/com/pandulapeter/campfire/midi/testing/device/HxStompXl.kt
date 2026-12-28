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

/**
 * A Line 6 HX Stomp XL, by its manual (3.0): 128 presets picked by program change, four snapshots by controller 69, and
 * both controllers of a bank select "unused, but reserved".
 *
 * Its many other controllers (footswitches, the tuner, the tempo) are not in the model.
 *
 * @param channel From 0, the MIDI Base Channel being the first unless it is set otherwise.
 */
class HxStompXl(
    private val channel: Int = 0,
) : SimulatedDevice() {

    /** The preset it is on, counted from 0. */
    var preset = 0
        private set

    /** The snapshot of the preset it is on, counted from 0. A preset opens on the one it was saved with: here the first. */
    var snapshot = 0
        private set

    /** The preset as its display names it, from `01A` to `32D`. */
    val display get() = "${(preset / 4 + 1).toString().padStart(2, '0')}${'A' + preset % 4}"

    override fun onControlChange(channel: Int, controller: Int, value: Int, at: ComparableTimeMark) = when {
        channel != this.channel || controller == 0 || controller == 32 -> Answer.IGNORED
        controller == 69 && value in 0..3 -> {
            snapshot = value
            Answer.TAKEN
        }
        else -> Answer.UNEXPECTED
    }

    override fun onProgramChange(channel: Int, program: Int, at: ComparableTimeMark): Answer {
        if (channel != this.channel) return Answer.IGNORED
        preset = program
        snapshot = 0
        return Answer.TAKEN
    }
}
