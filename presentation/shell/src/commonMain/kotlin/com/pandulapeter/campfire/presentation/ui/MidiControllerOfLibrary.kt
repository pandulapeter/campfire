/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

import androidx.lifecycle.viewModelScope
import com.pandulapeter.campfire.domain.api.preferences.UpdateUserPreferencesUseCase
import com.pandulapeter.campfire.midi.api.Midi
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.midi.MidiController
import com.pandulapeter.campfire.presentation.ui.navigation.SettingsCategory
import com.pandulapeter.campfire.presentation.ui.sync.openSettingsOn

/** The view model's [MidiController], told of each song opened and of its sheet closing by the holders built before it. */
internal fun CampfireViewModel.midiController(midi: Midi, updateUserPreferences: UpdateUserPreferencesUseCase) = MidiController(
    scope = viewModelScope,
    midi = midi,
    userPreferences = preferencesController.userPreferences,
    updateUserPreferences = updateUserPreferences,
    messageSink = messageSink,
    openMidiSettings = { navigator.openSettingsOn(SettingsCategory.MIDI) },
    pendingWrites = pendingWrites,
).also { controller ->
    navigator.settledSongs.onSongOpened = controller::onSongOpened
    dialogHost.addBeforeDialogChange { previous, _ -> if (previous is DialogType.Midi) controller.settleTypedNumbers() }
}
