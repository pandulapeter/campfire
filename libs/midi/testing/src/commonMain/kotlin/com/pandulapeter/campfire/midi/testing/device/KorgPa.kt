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
 * A Korg Pa arranger and its SongBook, by the Pa1000's manual ("Choosing the SongBook Entries via MIDI"): on the channel
 * set to Control, controllers 99 = 2 and 98 = 64 name the SongBook, then 6 carries an entry's thousands and hundreds and
 * 38 its tens and units. The SongBook stays named until something else is, so an entry can follow another without it.
 *
 * Unproven, as no Pa has been at hand: that an entry is opened by the 38 alone, and that a mode without the SongBook
 * takes no notice at all.
 *
 * @param controlChannel From 0. The "Tablet" MIDI preset makes it the sixteenth.
 */
class KorgPa(
    private val controlChannel: Int = 15,
) : SimulatedDevice() {

    /** Whether the keyboard is in Style Play or Song Play mode, the two that have the SongBook. */
    var isInPlayMode = true

    /** The SongBook entry that is open, null before any. */
    var songBookEntry: Int? = null
        private set

    private var parameterCoarse: Int? = null
    private var parameterFine: Int? = null
    private var hundreds: Int? = null

    override fun onControlChange(channel: Int, controller: Int, value: Int, at: ComparableTimeMark): Answer {
        if (channel != controlChannel || !isInPlayMode) return Answer.IGNORED
        when (controller) {
            99 -> {
                parameterCoarse = value
                hundreds = null
            }
            98 -> {
                parameterFine = value
                hundreds = null
            }
            6 -> {
                if (!isSongBookNamed || value > 99) return Answer.UNEXPECTED
                hundreds = value
            }
            38 -> {
                if (!isSongBookNamed || value > 99) return Answer.UNEXPECTED
                songBookEntry = (hundreds ?: return Answer.UNEXPECTED) * 100 + value
                hundreds = null
            }
            else -> return Answer.UNEXPECTED
        }
        return Answer.TAKEN
    }

    /** On the Control channel it picks a Style or a Keyboard Set, which this model does not have. */
    override fun onProgramChange(channel: Int, program: Int, at: ComparableTimeMark) =
        if (channel == controlChannel) Answer.UNEXPECTED else Answer.IGNORED

    private val isSongBookNamed get() = parameterCoarse == 2 && parameterFine == 64
}
