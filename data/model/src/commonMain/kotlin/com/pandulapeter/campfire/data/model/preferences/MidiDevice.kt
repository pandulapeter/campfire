/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.preferences

/**
 * A MIDI device as the player set it up: what it is called and how it is told which of its sounds to use, never the
 * messages themselves, so that a mistake in a kind is put right for everybody by an update.
 *
 * Removed, its songs keep their [UserPreferences.midiNumbers]: in a folder shared with others one player would otherwise
 * take every song's from the rest, and another computer's edit may still bring the device back.
 *
 * @param name The player's own, at first that of the output it was found at.
 * @param channel Counted from 0, one less than what the player sees.
 * @param kindId The [Kind]'s id. One this version does not know is kept as it is and sends nothing.
 * @param firstProgram What the device calls its first program, 0 or 1. Read by the kinds that have programs.
 * @param firstBank What the device calls its first bank, 0 or 1. Read by the kinds that have banks.
 */
data class MidiDevice(
    val name: String,
    val channel: Int = 0,
    val kindId: String = Kind.PROGRAM.id,
    val firstProgram: Int = 0,
    val firstBank: Int = 0,
) {
    val kind get() = Kind.entries.firstOrNull { it.id == kindId }

    /**
     * How a device picks its sound, each a preset the player chooses by name, and what the places of a song's numbers mean:
     * the program, and then the bank where there is one. They are kept as the player typed them, null for a place left out,
     * with whatever a later version has past the places read here.
     *
     * What a released kind sends never changes but to
     * mend it: anything else is a kind of its own.
     */
    enum class Kind(val id: String) {
        PROGRAM("program"),
        BANK_AND_PROGRAM("bankAndProgram"),
        KORG_PA_SONG_BOOK("korgPaSongBook"),
    }

    companion object {
        val CHANNELS = 0..15

        /** What the first of a device's programs or banks can be called. */
        val FIRST_NUMBERS = 0..1
    }
}
