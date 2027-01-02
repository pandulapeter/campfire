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

import com.pandulapeter.campfire.presentation.ui.midi.rememberTypedNumbers
import com.pandulapeter.campfire.presentation.ui.midi.setUpAs
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.preferences.MidiDevice
import com.pandulapeter.campfire.data.model.preferences.MidiDeviceOutput
import com.pandulapeter.campfire.midi.api.model.MidiListing
import com.pandulapeter.campfire.midi.api.model.MidiSending
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.ic_delete
import com.pandulapeter.campfire.presentation.resources.ic_edit
import com.pandulapeter.campfire.presentation.resources.ic_subtract
import com.pandulapeter.campfire.presentation.resources.midi_channel
import com.pandulapeter.campfire.presentation.resources.midi_channel_decrease
import com.pandulapeter.campfire.presentation.resources.midi_channel_increase
import com.pandulapeter.campfire.presentation.resources.midi_device_name
import com.pandulapeter.campfire.presentation.resources.midi_first_bank
import com.pandulapeter.campfire.presentation.resources.midi_first_program
import com.pandulapeter.campfire.presentation.resources.midi_help
import com.pandulapeter.campfire.presentation.resources.midi_help_korg
import com.pandulapeter.campfire.presentation.resources.midi_kind
import com.pandulapeter.campfire.presentation.resources.midi_kind_bank_and_program
import com.pandulapeter.campfire.presentation.resources.midi_kind_korg
import com.pandulapeter.campfire.presentation.resources.midi_kind_program
import com.pandulapeter.campfire.presentation.resources.midi_kind_unknown
import com.pandulapeter.campfire.presentation.resources.midi_output
import com.pandulapeter.campfire.presentation.resources.midi_output_none
import com.pandulapeter.campfire.presentation.resources.midi_output_none_description
import com.pandulapeter.campfire.presentation.resources.midi_remove
import com.pandulapeter.campfire.presentation.resources.midi_send
import com.pandulapeter.campfire.presentation.resources.midi_test
import com.pandulapeter.campfire.presentation.ui.components.ActionListItem
import com.pandulapeter.campfire.presentation.ui.components.RadioListItem
import com.pandulapeter.campfire.presentation.ui.components.controls.LabeledControlRow
import com.pandulapeter.campfire.presentation.ui.components.controls.SegmentedChoice
import com.pandulapeter.campfire.presentation.ui.components.controls.Stepper
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.midi.MidiController
import com.pandulapeter.campfire.presentation.ui.midi.MidiDeviceState
import com.pandulapeter.campfire.presentation.ui.midi.MidiNumberFields
import com.pandulapeter.campfire.presentation.ui.midi.MidiSendButton
import com.pandulapeter.campfire.presentation.ui.midi.areWholeSoundOf
import com.pandulapeter.campfire.presentation.ui.midi.listedFor
import com.pandulapeter.campfire.presentation.ui.midi.midiDeviceStateOf
import com.pandulapeter.campfire.presentation.ui.midi.text
import com.pandulapeter.campfire.presentation.ui.settingsPage.AnimatedSettingsRow
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsMessage
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSection
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSubsection
import org.jetbrains.compose.resources.painterResource

/**
 * One MIDI device as it is set up: where it is connected on this installation, how it picks its sound, and a number to try
 * that out with.
 *
 * @param output Null where nothing is sent to it from here.
 * @param songCount How many songs have a number for it, asked before a change that has them pick other sounds.
 */
@Composable
internal fun MidiDeviceSection(
    deviceId: String,
    device: MidiDevice,
    output: MidiDeviceOutput?,
    listing: MidiListing?,
    lastSending: MidiSending?,
    songCount: () -> Int,
    midiController: MidiController,
    showDialog: (DialogType) -> Unit,
) = SettingsSection(title = device.name) {
    val state = output?.let { midiDeviceStateOf(output = it, listing = listing, lastSending = lastSending) }
    MidiOutputChoice(deviceId = deviceId, output = output, listing = listing, state = state, midiController = midiController)
    if (device.kind == null) {
        SettingsMessage(text = stringResource(Res.string.midi_kind_unknown))
    } else {
        MidiKindChoice(
            device = device,
            onChanged = { changed ->
                val count = songCount()
                if (count == 0) midiController.changeDevice(deviceId) { setUpAs(changed) } else showDialog(DialogType.ChangeMidiDevice(deviceId = deviceId, changed = changed, songCount = count))
            },
            onChannelChanged = { channel -> midiController.changeDevice(deviceId) { copy(channel = channel) } },
        )
        AnimatedSettingsRow(value = output) {
            MidiTest(device = device, state = state, onSend = { midiController.send(deviceId = deviceId, numbers = it) })
        }
    }
    ActionListItem(
        title = stringResource(Res.string.midi_device_name),
        description = device.name,
        icon = painterResource(Res.drawable.ic_edit),
        isEmphasized = false,
        onClick = { showDialog(DialogType.MidiDeviceName(deviceId = deviceId, name = device.name)) },
    )
    ActionListItem(
        title = stringResource(Res.string.midi_remove),
        icon = painterResource(Res.drawable.ic_delete),
        isEmphasized = false,
        onClick = { showDialog(DialogType.RemoveMidiDevice(deviceId = deviceId, name = device.name)) },
    )
}

/** The outputs there are, and the one picked where it is not one of them, which says what became of it. */
@Composable
private fun MidiOutputChoice(
    deviceId: String,
    output: MidiDeviceOutput?,
    listing: MidiListing?,
    state: MidiDeviceState?,
    midiController: MidiController,
) = SettingsSubsection(title = stringResource(Res.string.midi_output)) {
    val outputs = (listing as? MidiListing.Found)?.outputs.orEmpty()
    val picked = output?.listedFor(listing)
    Column {
        RadioListItem(
            title = stringResource(Res.string.midi_output_none),
            description = stringResource(Res.string.midi_output_none_description),
            isSelected = output == null,
            onSelected = { midiController.setOutput(deviceId, null) },
        )
        if (output != null && picked == null) {
            RadioListItem(title = output.name, description = state?.text(), isSelected = true, onSelected = {})
        }
        outputs.forEach { listed ->
            RadioListItem(
                title = listed.name,
                description = if (listed == picked) state?.text() else null,
                isSelected = listed == picked,
                onSelected = { if (listed != picked) midiController.setOutput(deviceId, listed) },
            )
        }
    }
}

/** How the device picks its sound, by presets in plain words, with the options of the one picked. */
@Composable
private fun ColumnScope.MidiKindChoice(
    device: MidiDevice,
    onChanged: (MidiDevice) -> Unit,
    onChannelChanged: (Int) -> Unit,
) {
    SettingsSubsection(title = stringResource(Res.string.midi_kind)) {
        Column {
            MidiDevice.Kind.entries.forEach { kind ->
                RadioListItem(
                    title = stringResource(
                        when (kind) {
                            MidiDevice.Kind.PROGRAM -> Res.string.midi_kind_program
                            MidiDevice.Kind.BANK_AND_PROGRAM -> Res.string.midi_kind_bank_and_program
                            MidiDevice.Kind.KORG_PA_SONG_BOOK -> Res.string.midi_kind_korg
                        }
                    ),
                    isSelected = device.kind == kind,
                    onSelected = { if (device.kind != kind) onChanged(device.withKind(kind)) },
                )
            }
        }
    }
    LabeledControlRow(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        label = { Text(stringResource(Res.string.midi_channel)) },
    ) {
        Stepper(
            value = (device.channel + 1).toString(),
            widestValues = listOf((MidiDevice.CHANNELS.last + 1).toString()),
            isDefault = true,
            decreaseIcon = painterResource(Res.drawable.ic_subtract),
            decreaseLabel = stringResource(Res.string.midi_channel_decrease),
            canDecrease = device.channel > MidiDevice.CHANNELS.first,
            onDecrease = { onChannelChanged(device.channel - 1) },
            increaseIcon = painterResource(Res.drawable.ic_add),
            increaseLabel = stringResource(Res.string.midi_channel_increase),
            canIncrease = device.channel < MidiDevice.CHANNELS.last,
            onIncrease = { onChannelChanged(device.channel + 1) },
            resetLabel = null,
            onReset = null,
        )
    }
    AnimatedSettingsRow(value = device.takeIf { it.kind != MidiDevice.Kind.KORG_PA_SONG_BOOK }) {
        FirstNumberChoice(title = stringResource(Res.string.midi_first_program), selected = it.firstProgram, onSelected = { first -> onChanged(device.copy(firstProgram = first)) })
    }
    AnimatedSettingsRow(value = device.takeIf { it.kind == MidiDevice.Kind.BANK_AND_PROGRAM }) {
        FirstNumberChoice(title = stringResource(Res.string.midi_first_bank), selected = it.firstBank, onSelected = { first -> onChanged(device.copy(firstBank = first)) })
    }
}

/** What the device calls its first program or bank, which no message says. */
@Composable
private fun FirstNumberChoice(
    title: String,
    selected: Int,
    onSelected: (Int) -> Unit,
) = SettingsSubsection(title = title) {
    SegmentedChoice(
        options = MidiDevice.FIRST_NUMBERS.map { it to it.toString() },
        selected = selected,
        onSelected = { if (it != selected) onSelected(it) },
    )
}

/** A number to hear whether the device is set up right, and once one was sent, what to look at on a device that did nothing. */
@Composable
private fun MidiTest(
    device: MidiDevice,
    state: MidiDeviceState?,
    onSend: (List<Int?>) -> Unit,
) = SettingsSubsection(title = stringResource(Res.string.midi_test)) {
    var typed by rememberTypedNumbers(device.kindId)
    val numbers = typed.orEmpty()
    val isWhole = numbers.areWholeSoundOf(device)
    Column {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MidiNumberFields(device = device, numbers = emptyList(), onNumbersChanged = { typed = it }, onDone = { if (isWhole) onSend(numbers) })
            MidiSendButton(modifier = Modifier.align(Alignment.End), label = stringResource(Res.string.midi_send), isEnabled = isWhole, onClick = { onSend(numbers) })
        }
        AnimatedSettingsRow(value = state.takeIf { it == MidiDeviceState.SENT }) {
            SettingsMessage(text = stringResource(if (device.kind == MidiDevice.Kind.KORG_PA_SONG_BOOK) Res.string.midi_help_korg else Res.string.midi_help))
        }
    }
}

/**
 * This device picking its sound by [kind]. A Korg listens for it on the channel its manual names, which goes with the preset
 * both ways unless the player picked another.
 */
internal fun MidiDevice.withKind(kind: MidiDevice.Kind) = copy(
    kindId = kind.id,
    channel = when {
        kind == MidiDevice.Kind.KORG_PA_SONG_BOOK && channel == MidiDevice.CHANNELS.first -> MidiDevice.CHANNELS.last
        this.kind == MidiDevice.Kind.KORG_PA_SONG_BOOK && channel == MidiDevice.CHANNELS.last -> MidiDevice.CHANNELS.first
        else -> channel
    },
)
