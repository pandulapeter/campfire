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

/** Why an output could not be opened or sent to. */
public sealed interface MidiFailure {

    /** The device is not there, or no longer. */
    public data object Missing : MidiFailure

    /** Another program holds the output, where the system lets only one do so. */
    public data object InUse : MidiFailure

    /** The user has not let the app use MIDI, as [MidiListing.NotAllowed]. */
    public data object NotAllowed : MidiFailure

    /** Anything else, [code] being the system's own error, or [Int.MIN_VALUE] where it gave none. */
    public data class Refused(val code: Int) : MidiFailure
}
