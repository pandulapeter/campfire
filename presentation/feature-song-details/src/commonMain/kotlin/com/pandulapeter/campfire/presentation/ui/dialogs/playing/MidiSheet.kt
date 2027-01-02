/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.playing

import com.pandulapeter.campfire.presentation.ui.midi.rememberTypedNumbers
import com.pandulapeter.campfire.presentation.ui.midi.areWholeSoundOf
import androidx.compose.runtime.key
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import com.pandulapeter.campfire.presentation.ui.dialogs.songLabel
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.preferences.MidiDevice
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.midi
import com.pandulapeter.campfire.presentation.resources.midi_kind_unknown
import com.pandulapeter.campfire.presentation.resources.midi_number_named
import com.pandulapeter.campfire.presentation.resources.midi_send_again
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.rememberFirstFieldFocusRequester
import com.pandulapeter.campfire.presentation.ui.midi.MidiController
import com.pandulapeter.campfire.presentation.ui.midi.MidiDeviceState
import com.pandulapeter.campfire.presentation.ui.midi.MidiNumberFields
import com.pandulapeter.campfire.presentation.ui.midi.MidiSendButton
import com.pandulapeter.campfire.presentation.ui.midi.midiDeviceStateOf
import com.pandulapeter.campfire.presentation.ui.midi.midiDevicesHere
import com.pandulapeter.campfire.presentation.ui.midi.numberLabel
import com.pandulapeter.campfire.presentation.ui.midi.numberRanges
import com.pandulapeter.campfire.presentation.ui.midi.text
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController

/**
 * Which sound of each MIDI device goes with a song, from its menu: the number as the device calls it, sent once it has held
 * still, so that the player hears whether it is the right one while setting it. A row for each device with an output here.
 * Nothing to save: Enter goes on to the next device, and in the last field closes the sheet, sending at once what the wait
 * was for. In read only mode the
 * numbers are only said, and can be sent again.
 */
@Composable
fun MidiSheet(
    midiController: MidiController,
    preferencesController: PreferencesController,
    dialogHost: DialogHost,
    dialog: DialogType.Midi,
) {
    val userPreferences by preferencesController.userPreferences.collectAsStateWithLifecycle()
    val isReadOnly by preferencesController.isPerformanceModeEnabled.collectAsStateWithLifecycle()
    val listing by midiController.listing.collectAsStateWithLifecycle()
    val lastSendings by midiController.lastSendings.collectAsStateWithLifecycle()
    val devices = userPreferences?.midiDevicesHere.orEmpty()
    val firstRequester = rememberFirstFieldFocusRequester(isFocused = !isReadOnly && devices.values.any { it.numberRanges.isNotEmpty() })
    CampfireBottomSheet(
        title = stringResource(Res.string.midi),
        subtitle = songLabel(dialog.song),
        onDismiss = { dialogHost.dismissSheet(dialog) },
    ) { contentPadding ->
        val sheet = this
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .fadingTopEdge(scrollState, sheetContainerColor())
                .bounceVerticalScroll(scrollState)
                .padding(contentPadding)
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            val typedIds = devices.filterValues { it.numberRanges.isNotEmpty() }.keys.toList()
            val requesters = remember(typedIds) { typedIds.mapIndexed { index, _ -> if (index == 0) firstRequester else FocusRequester() } }
            devices.forEach { (id, device) ->
                key(id) {
                    val place = typedIds.indexOf(id)
                    MidiDeviceRow(
                        device = device,
                        numbers = userPreferences?.midiNumbers?.get(dialog.song.fileName)?.get(id).orEmpty(),
                        state = userPreferences?.midiOutputs?.get(id)?.let { midiDeviceStateOf(output = it, listing = listing, lastSending = lastSendings[id]) },
                        isReadOnly = isReadOnly,
                        focusRequester = requesters.getOrNull(place),
                        isLast = place == typedIds.lastIndex,
                        onNumbersChanged = { midiController.typeNumbers(songFileName = dialog.song.fileName, deviceId = id, numbers = it) },
                        onSend = { numbers -> midiController.sendAgain(songFileName = dialog.song.fileName, deviceId = id, numbers = numbers) },
                        onDone = {
                            midiController.settleTypedNumbers()
                            requesters.getOrNull(place + 1)?.requestFocus() ?: sheet.close()
                        },
                    )
                }
            }
        }
    }
}

/** One device: its name and how it stands, its number or numbers, and the button sending them once more. */
@Composable
private fun MidiDeviceRow(
    device: MidiDevice,
    numbers: List<Int?>,
    state: MidiDeviceState?,
    isReadOnly: Boolean,
    focusRequester: FocusRequester?,
    isLast: Boolean,
    onNumbersChanged: (List<Int?>) -> Unit,
    onSend: (List<Int?>) -> Unit,
    onDone: () -> Unit,
) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    var typed by rememberTypedNumbers(device.kindId)
    val current = typed ?: numbers
    val ranges = device.numberRanges
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = device.name,
                style = nameStyle(name = device.name, style = MaterialTheme.typography.bodyLarge),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (ranges.isEmpty()) stringResource(Res.string.midi_kind_unknown) else state?.text().orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (ranges.isNotEmpty()) {
            MidiSendButton(
                label = stringResource(Res.string.midi_send_again),
                isEnabled = current.areWholeSoundOf(device),
                onClick = { onSend(current) },
            )
        }
    }
    if (isReadOnly) {
        ranges.indices.forEach { index ->
            numbers.getOrNull(index)?.let { number ->
                Text(
                    text = stringResource(Res.string.midi_number_named, stringResource(device.numberLabel(index)), number.toString()),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    } else if (ranges.isNotEmpty()) {
        MidiNumberFields(
            device = device,
            numbers = numbers,
            focusRequester = focusRequester,
            isLast = isLast,
            onNumbersChanged = {
                typed = it
                onNumbersChanged(it)
            },
            onDone = onDone,
        )
    }
}
