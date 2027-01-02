/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.settings.midi

import com.pandulapeter.campfire.presentation.resources.midi_access_refused
import com.pandulapeter.campfire.presentation.ui.midi.midiSongCount
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.midi.api.model.MidiListing
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.ic_midi
import com.pandulapeter.campfire.presentation.resources.midi_access_needed
import com.pandulapeter.campfire.presentation.resources.midi_add_device
import com.pandulapeter.campfire.presentation.resources.midi_add_device_hint
import com.pandulapeter.campfire.presentation.resources.midi_allow
import com.pandulapeter.campfire.presentation.resources.midi_intro
import com.pandulapeter.campfire.presentation.resources.midi_no_outputs
import com.pandulapeter.campfire.presentation.resources.midi_unavailable
import com.pandulapeter.campfire.presentation.ui.components.ActionListItem
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.midi.MidiController
import com.pandulapeter.campfire.presentation.ui.settingsPage.AnimatedSettingsRow
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsMessage
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSection
import org.jetbrains.compose.resources.painterResource

/** The MIDI page: each device the library's songs can have a number for, then the outputs another can be added at. */
@Composable
internal fun MidiSections(
    midiController: MidiController,
    userPreferences: UserPreferences?,
    showDialog: (DialogType) -> Unit,
) {
    val listing by midiController.listing.collectAsStateWithLifecycle()
    val lastSendings by midiController.lastSendings.collectAsStateWithLifecycle()
    userPreferences?.midiDevices.orEmpty().forEach { (id, device) ->
        key(id) {
            MidiDeviceSection(
                deviceId = id,
                device = device,
                output = userPreferences?.midiOutputs?.get(id),
                listing = listing,
                lastSending = lastSendings[id],
                songCount = { userPreferences?.midiSongCount(id) ?: 0 },
                midiController = midiController,
                showDialog = showDialog,
            )
        }
    }
    val isAccessRefused by midiController.isAccessRefused.collectAsStateWithLifecycle()
    AddMidiDeviceSection(listing = listing, isAccessRefused = isAccessRefused, midiController = midiController)
}

/** The outputs there are now, each adding the device behind it, or what keeps them from being listed. */
@Composable
private fun AddMidiDeviceSection(
    listing: MidiListing?,
    isAccessRefused: Boolean,
    midiController: MidiController,
) = SettingsSection(title = stringResource(Res.string.midi_add_device)) {
    SettingsMessage(text = stringResource(Res.string.midi_intro))
    val outputs = (listing as? MidiListing.Found)?.outputs.orEmpty()
    SettingsMessage(
        text = stringResource(
            when {
                listing == null || outputs.isNotEmpty() -> Res.string.midi_add_device_hint
                listing == MidiListing.NotAllowed -> if (isAccessRefused) Res.string.midi_access_refused else Res.string.midi_access_needed
                listing is MidiListing.Unavailable -> Res.string.midi_unavailable
                else -> Res.string.midi_no_outputs
            }
        ),
    )
    outputs.forEach { output ->
        key(output.handle) {
            ActionListItem(title = output.name, icon = painterResource(Res.drawable.ic_add), onClick = { midiController.addDevice(output) })
        }
    }
    AnimatedSettingsRow(value = listing.takeIf { it == MidiListing.NotAllowed }) {
        ActionListItem(title = stringResource(Res.string.midi_allow), icon = painterResource(Res.drawable.ic_midi), onClick = midiController::requestAccess)
    }
}
