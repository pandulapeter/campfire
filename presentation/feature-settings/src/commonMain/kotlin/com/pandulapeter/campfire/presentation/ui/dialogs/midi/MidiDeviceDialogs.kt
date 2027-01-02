/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.midi

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.presentation.localization.grouped
import com.pandulapeter.campfire.presentation.localization.pluralTextResource
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.midi_change
import com.pandulapeter.campfire.presentation.resources.midi_change_confirmation
import com.pandulapeter.campfire.presentation.resources.midi_change_title
import com.pandulapeter.campfire.presentation.resources.midi_remove
import com.pandulapeter.campfire.presentation.resources.midi_remove_confirmation
import com.pandulapeter.campfire.presentation.ui.dialogs.ConfirmationDialog
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.midi.MidiController

/** The questions and the form about one MIDI device, opened from its section of the MIDI page. */
@Composable
fun MidiDeviceDialog(
    midiController: MidiController,
    dialog: DialogType,
    onDismissSheet: () -> Unit,
    onDismiss: () -> Unit,
) = when (dialog) {
    is DialogType.MidiDeviceName -> MidiDeviceNameSheet(
        name = dialog.name,
        onDismiss = onDismissSheet,
        onNamed = { name -> midiController.changeDevice(dialog.deviceId) { copy(name = name) } },
    )

    is DialogType.RemoveMidiDevice -> ConfirmationDialog(
        title = stringResource(Res.string.midi_remove),
        text = textResource(Res.string.midi_remove_confirmation, dialog.name),
        confirmLabel = stringResource(Res.string.midi_remove),
        onDismiss = onDismiss,
        onConfirm = {
            midiController.removeDevice(dialog.deviceId)
            onDismiss()
        },
    )

    is DialogType.ChangeMidiDevice -> ConfirmationDialog(
        title = stringResource(Res.string.midi_change_title),
        text = pluralTextResource(Res.plurals.midi_change_confirmation, dialog.songCount, dialog.songCount.grouped()),
        confirmLabel = stringResource(Res.string.midi_change),
        isDestructive = false,
        onDismiss = onDismiss,
        onConfirm = {
            // Only what was asked about: the name or the output may have been changed by a sync meanwhile.
            midiController.changeDevice(dialog.deviceId) {
                copy(kindId = dialog.changed.kindId, channel = dialog.changed.channel, firstProgram = dialog.changed.firstProgram, firstBank = dialog.changed.firstBank)
            }
            onDismiss()
        },
    )

    else -> Unit
}
