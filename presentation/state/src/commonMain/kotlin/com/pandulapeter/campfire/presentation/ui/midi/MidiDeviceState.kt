/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.midi

import com.pandulapeter.campfire.data.model.preferences.MidiDeviceOutput
import com.pandulapeter.campfire.midi.api.model.MidiFailure
import com.pandulapeter.campfire.midi.api.model.MidiListing
import com.pandulapeter.campfire.midi.api.model.MidiSending

/** What is said of a device that has an output here. Never that a sound was received: MIDI has no answer. */
enum class MidiDeviceState {
    CONNECTED,
    SENT,
    NOT_CONNECTED,

    /** Several outputs can be the one picked, and only the player can tell which. */
    AMBIGUOUS,

    /** Another program holds the output. */
    IN_USE,
    NOT_ANSWERING,

    /** The user has not let the app use MIDI, or not yet, which a browser wants asked. */
    NOT_ALLOWED,
    REFUSED,
}

/** What kept a sound from its device, null where nothing did. */
internal val MidiSending.problem: MidiDeviceState?
    get() = when (this) {
        MidiSending.Sent, MidiSending.Superseded -> null
        MidiSending.Ambiguous -> MidiDeviceState.AMBIGUOUS
        MidiSending.NotAnswering -> MidiDeviceState.NOT_ANSWERING
        is MidiSending.Failed -> when (failure) {
            MidiFailure.Missing -> MidiDeviceState.NOT_CONNECTED
            MidiFailure.InUse -> MidiDeviceState.IN_USE
            MidiFailure.NotAllowed -> MidiDeviceState.NOT_ALLOWED
            is MidiFailure.Refused -> MidiDeviceState.REFUSED
        }
    }

/**
 * How the device on [output] stands, by the outputs there are now ([listing]) before what came of the last sound
 * ([lastSending]), since a device is plugged in and unplugged between two sounds. Null while neither is known.
 */
fun midiDeviceStateOf(output: MidiDeviceOutput, listing: MidiListing?, lastSending: MidiSending?): MidiDeviceState? {
    val ofLastSending = if (lastSending == MidiSending.Sent) MidiDeviceState.SENT else lastSending?.problem
    return when (listing) {
        null -> ofLastSending
        MidiListing.NotAllowed -> MidiDeviceState.NOT_ALLOWED
        is MidiListing.Unavailable -> MidiDeviceState.NOT_ANSWERING
        is MidiListing.Found -> when (output.target.findIn(listing.outputs).size) {
            0 -> MidiDeviceState.NOT_CONNECTED
            1 -> ofLastSending.takeUnless { it == MidiDeviceState.NOT_CONNECTED || it == MidiDeviceState.AMBIGUOUS || it == MidiDeviceState.NOT_ALLOWED } ?: MidiDeviceState.CONNECTED
            else -> MidiDeviceState.AMBIGUOUS
        }
    }
}
