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

import com.pandulapeter.campfire.presentation.resources.midi_access_refused
import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.presentation.localization.pluralTextResource
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.midi_devices_not_reached
import com.pandulapeter.campfire.presentation.resources.midi_state_ambiguous
import com.pandulapeter.campfire.presentation.resources.midi_state_connected
import com.pandulapeter.campfire.presentation.resources.midi_state_in_use
import com.pandulapeter.campfire.presentation.resources.midi_state_not_allowed
import com.pandulapeter.campfire.presentation.resources.midi_state_not_answering
import com.pandulapeter.campfire.presentation.resources.midi_state_not_connected
import com.pandulapeter.campfire.presentation.resources.midi_state_refused
import com.pandulapeter.campfire.presentation.resources.midi_state_sent
import com.pandulapeter.campfire.presentation.localization.grouped
import com.pandulapeter.campfire.presentation.localization.joinIsolated
import com.pandulapeter.campfire.presentation.ui.messages.Message

/** What a device's row and the message about it say of how it stands. */
@Composable
fun MidiDeviceState.text() = stringResource(
    when (this) {
        MidiDeviceState.CONNECTED -> Res.string.midi_state_connected
        MidiDeviceState.SENT -> Res.string.midi_state_sent
        MidiDeviceState.NOT_CONNECTED -> Res.string.midi_state_not_connected
        MidiDeviceState.AMBIGUOUS -> Res.string.midi_state_ambiguous
        MidiDeviceState.IN_USE -> Res.string.midi_state_in_use
        MidiDeviceState.NOT_ANSWERING -> Res.string.midi_state_not_answering
        MidiDeviceState.NOT_ALLOWED -> Res.string.midi_state_not_allowed
        MidiDeviceState.REFUSED -> Res.string.midi_state_refused
    }
)

/** One device by its name with what kept the sound from it, and several by their number alone, being read on stage. */
@Composable
internal fun midiNotReachedText(message: Message.MidiDevicesNotReached): String {
    if (message.isRefused) return stringResource(Res.string.midi_access_refused)
    val (name, state) = message.devices.singleOrNull()
        ?: return pluralTextResource(Res.plurals.midi_devices_not_reached, message.devices.size, message.devices.size.grouped())
    return listOf(name, state.text()).joinIsolated(" · ")
}
