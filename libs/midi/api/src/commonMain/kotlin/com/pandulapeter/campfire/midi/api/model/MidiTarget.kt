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

/** An output as it was picked once, to be found again among those there are now. */
public data class MidiTarget(
    val name: String,
    val uniqueId: String? = null,
) {
    /**
     * [name] without what changes each time the device is plugged in: the number Windows may put before it, or before its
     * bracketed part ("MIDIOUT2 (2- Synth)"), and the code Android may put into it ("Synth#417 MIDI 1.0").
     */
    public val plainName: String get() = name.withoutNumber()

    /**
     * Those of [outputs] this can be: one where it is found, none where it is gone, and several where only the player can
     * tell which.
     *
     * Where the system knows its outputs for good, only the one picked will do: another of its name is another device, and
     * one picked without an identity is none of those that have one. Where it has names alone, the very name picked comes
     * first, so that picking one of two alike again settles which is meant.
     */
    public fun findIn(outputs: List<MidiOutput>): List<MidiOutput> = when (uniqueId) {
        null -> outputs.filter { it.uniqueId == null }.let { unknown ->
            unknown.filter { it.name == name }.ifEmpty { unknown.filter { it.name.withoutNumber() == plainName } }
        }
        else -> outputs.filter { it.uniqueId == uniqueId }
    }

    private fun String.withoutNumber() = replace(WINDOWS_NUMBER, "$1").replace(ANDROID_CODE, "")

    private companion object {
        private val WINDOWS_NUMBER = Regex("(^|\\()\\d+ ?- ")
        private val ANDROID_CODE = Regex("#\\d{3}(?= MIDI [12]\\.0)")
    }
}
