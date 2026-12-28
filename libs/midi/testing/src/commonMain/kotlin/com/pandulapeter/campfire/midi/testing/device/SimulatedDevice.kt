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
 * A MIDI device as its manual describes it: it takes the bytes of one message at a time and shows which sound it is on.
 *
 * It reads plain bytes and shares no code with the app's own messages, or a mistake there would be read back as right. It
 * knows nothing of the output it hangs on either, so the same device can stand behind a virtual port of the system.
 */
abstract class SimulatedDevice {

    private val _ignored = mutableListOf<String>()
    private val _unexpected = mutableListOf<String>()

    /** Messages the manual says the device takes no notice of, in hexadecimal. */
    val ignored: List<String> get() = _ignored

    /**
     * Messages this device does not know what the real one would do with, in hexadecimal: nothing the app sends on purpose
     * should be here, so [com.pandulapeter.campfire.midi.testing.SimulatedMidiPorts.verify] fails for one.
     */
    val unexpected: List<String> get() = _unexpected

    /** Takes one whole message, arriving at [at]. */
    fun receive(bytes: List<Int>, at: ComparableTimeMark) {
        val status = bytes.firstOrNull() ?: 0
        val data = bytes.drop(1)
        val answer = when {
            data.any { it !in 0..0x7F } -> Answer.UNEXPECTED
            status in 0xB0..0xBF && data.size == 2 -> onControlChange(channel = status - 0xB0, controller = data[0], value = data[1], at = at)
            status in 0xC0..0xCF && data.size == 1 -> onProgramChange(channel = status - 0xC0, program = data[0], at = at)
            else -> Answer.UNEXPECTED
        }
        when (answer) {
            Answer.TAKEN -> Unit
            Answer.IGNORED -> _ignored += bytes.inHexadecimal()
            Answer.UNEXPECTED -> _unexpected += bytes.inHexadecimal()
        }
    }

    protected abstract fun onControlChange(channel: Int, controller: Int, value: Int, at: ComparableTimeMark): Answer

    protected abstract fun onProgramChange(channel: Int, program: Int, at: ComparableTimeMark): Answer

    /** What became of a message: whether it did something, was left alone as the manual says, or is not in the model. */
    protected enum class Answer {
        TAKEN,
        IGNORED,
        UNEXPECTED,
    }
}

internal fun List<Int>.inHexadecimal() = joinToString(" ") { it.toString(16).uppercase().padStart(2, '0') }
