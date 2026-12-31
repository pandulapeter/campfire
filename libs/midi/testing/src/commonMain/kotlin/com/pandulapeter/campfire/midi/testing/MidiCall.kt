/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.midi.testing

/** What was asked of the system's MIDI, in order. Each is kept as it is made, whatever comes of it. */
sealed interface MidiCall {

    data object Listed : MidiCall

    data object AccessRequested : MidiCall

    data class Opened(val output: String) : MidiCall

    /** @param message In hexadecimal, as a MIDI monitor shows it. */
    data class Sent(val output: String, val message: String) : MidiCall

    data class Closed(val output: String) : MidiCall
}
