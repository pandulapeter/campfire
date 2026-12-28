/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.midi.api.model

/**
 * One MIDI message, whole: its status byte and its data bytes, each 0 to 255. Channels are counted from 0 here, as on the
 * wire; what a player sees is one higher.
 */
public data class MidiMessage(val bytes: List<Int>) {

    init {
        require(bytes.isNotEmpty() && bytes.first() in 0x80..0xFF) { "A message starts with a status byte: $this" }
        require(bytes.all { it in 0..0xFF }) { "A byte is 0 to 255: $bytes" }
    }

    /** The bytes as the manuals and the MIDI monitors write them. */
    override fun toString(): String = bytes.joinToString(" ") { it.toString(16).uppercase().padStart(2, '0') }

    public companion object {
        /** The channels there are. */
        public val CHANNELS: IntRange = 0..15

        /** What a data byte can hold. */
        public val DATA: IntRange = 0..127

        private const val CONTROL_CHANGE = 0xB0
        private const val PROGRAM_CHANGE = 0xC0

        public fun controlChange(channel: Int, controller: Int, value: Int): MidiMessage =
            channelMessage(CONTROL_CHANGE, channel, controller, value)

        public fun programChange(channel: Int, program: Int): MidiMessage = channelMessage(PROGRAM_CHANGE, channel, program)

        private fun channelMessage(status: Int, channel: Int, vararg data: Int): MidiMessage {
            require(channel in CHANNELS) { "A channel is 0 to 15: $channel" }
            require(data.all { it in DATA }) { "A data byte is 0 to 127: ${data.toList()}" }
            return MidiMessage(listOf(status + channel) + data.toList())
        }
    }
}
