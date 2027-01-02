/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.midi.api.selection

import com.pandulapeter.campfire.midi.api.model.MidiMessage
import com.pandulapeter.campfire.midi.api.model.MidiStep
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * How a device is told which of its sounds to use: a general form of message, never a brand, with the options that fit it
 * to one. What a player types for a sound is a list of numbers, each place in it having the meaning the form gives it.
 */
public sealed class SoundSelection {

    /** What each number may be, in the order they are typed. */
    public abstract val ranges: List<IntRange>

    /**
     * The messages picking the sound of [values] on [channel] (0 to 15), or null where a number is missing or out of its
     * range: half a selection would leave the device on a sound nobody asked for. Numbers past those of [ranges] belong to
     * a later version, and are left alone.
     */
    public fun stepsFor(channel: Int, values: List<Int?>): List<MidiStep>? {
        val numbers = ranges.mapIndexed { index, range -> values.getOrNull(index)?.takeIf { it in range } ?: return null }
        return stepsOf(channel, numbers)
    }

    /** [stepsFor] once [numbers] are known to be one for each of [ranges]. */
    protected abstract fun stepsOf(channel: Int, numbers: List<Int>): List<MidiStep>

    /**
     * A program change: the program, then the bank where the device has them.
     *
     * @param firstProgram What the device calls its first program, 0 or 1.
     */
    public data class Program(
        val firstProgram: Int = 0,
        val bank: Bank? = null,
    ) : SoundSelection() {

        override val ranges: List<IntRange>
            get() = listOfNotNull(numberedFrom(firstProgram), bank?.let { numberedFrom(it.firstBank) })

        override fun stepsOf(channel: Int, numbers: List<Int>): List<MidiStep> {
            val bankSteps = bank?.messages(channel, numbers[1] - bank.firstBank).orEmpty().map(::MidiStep)
            val program = MidiMessage.programChange(channel, numbers[0] - firstProgram)
            return bankSteps + MidiStep(program, pauseBefore = if (bankSteps.isEmpty()) Duration.ZERO else PAUSE_AFTER_BANK)
        }

        private fun numberedFrom(first: Int) = MidiMessage.DATA.first + first..MidiMessage.DATA.last + first

        private companion object {
            /** Older devices miss a program sent right after its bank, and nobody notices the wait as a song opens. */
            private val PAUSE_AFTER_BANK = 100.milliseconds
        }
    }

    /**
     * Which of a bank select's two controllers carries the bank's number.
     *
     * @param isCoarse Whether the number is sent as controller 0 rather than 32.
     * @param other What the other controller is always sent as, null where it is not sent.
     * @param firstBank What the device calls its first bank, 0 or 1.
     */
    public data class Bank(
        val isCoarse: Boolean,
        val other: Int? = null,
        val firstBank: Int = 0,
    ) {
        internal fun messages(channel: Int, number: Int) = listOf(
            COARSE_CONTROLLER to if (isCoarse) number else other,
            FINE_CONTROLLER to if (isCoarse) other else number,
        ).mapNotNull { (controller, value) -> value?.let { MidiMessage.controlChange(channel, controller, it) } }

        private companion object {
            private const val COARSE_CONTROLLER = 0
            private const val FINE_CONTROLLER = 32
        }
    }

    /**
     * One number written into a numbered parameter of the device (an NRPN): the parameter is named first, always, since
     * another program may have named a different one meanwhile.
     *
     * @param splitBy How many values each half of the number counts: 100 where the device reads its two halves as digits,
     *   128 where it uses all a byte holds.
     */
    public data class Parameter(
        val coarse: Int,
        val fine: Int,
        val splitBy: Int,
    ) : SoundSelection() {

        override val ranges: List<IntRange>
            get() = listOf(0 until splitBy * splitBy)

        override fun stepsOf(channel: Int, numbers: List<Int>): List<MidiStep> = listOf(
            PARAMETER_COARSE_CONTROLLER to coarse,
            PARAMETER_FINE_CONTROLLER to fine,
            VALUE_COARSE_CONTROLLER to numbers.single() / splitBy,
            VALUE_FINE_CONTROLLER to numbers.single() % splitBy,
        ).mapIndexed { index, (controller, value) ->
            MidiStep(MidiMessage.controlChange(channel, controller, value), pauseBefore = if (index == 0) Duration.ZERO else PAUSE_BETWEEN)
        }

        public companion object {
            /** An entry of the SongBook of Korg's Pa arrangers, by the Pa1000's manual ("Choosing the SongBook Entries via MIDI"). */
            public val KORG_PA_SONG_BOOK: Parameter = Parameter(coarse = 2, fine = 64, splitBy = 100)

            /** What a Pa1000 is known to follow. Nobody notices the three of them as a song opens. */
            private val PAUSE_BETWEEN = 45.milliseconds

            private const val PARAMETER_COARSE_CONTROLLER = 99
            private const val PARAMETER_FINE_CONTROLLER = 98
            private const val VALUE_COARSE_CONTROLLER = 6
            private const val VALUE_FINE_CONTROLLER = 38
        }
    }
}
