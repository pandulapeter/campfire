/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_count_in
import com.pandulapeter.campfire.presentation.resources.backing_count_in_description
import com.pandulapeter.campfire.presentation.resources.backing_drums
import com.pandulapeter.campfire.presentation.resources.backing_keys
import com.pandulapeter.campfire.presentation.resources.backing_pad
import com.pandulapeter.campfire.presentation.resources.backing_plucked_strings
import com.pandulapeter.campfire.presentation.resources.backing_tracks
import com.pandulapeter.campfire.presentation.resources.instrument_bass
import com.pandulapeter.campfire.presentation.ui.components.SwitchListItem
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeController
import com.pandulapeter.campfire.presentation.ui.metronome.VolumeSlider
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSection
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSubsection

/**
 * How a backing is played on this device: its count-in from silence (`UserPreferences.backingCountInBars`), and its mix
 * (`UserPreferences.backingMixer`), each kind of instrument switched on or off and its volume under it, so that a player
 * who plays the bass part themselves takes the bass out. It is the Backing page of the Settings and of the Preferences
 * sheet, the one the Backing screen's sheet opens on, never on the Metronome tab, which plays no backing, and it is gone
 * with the Backing tracks feature off. A mute keeps the volume for when it is switched on again, where the click's volume at zero is its only mute.
 */
@Composable
fun BackingSection(
    metronomeController: MetronomeController,
) {
    val isShown by metronomeController.areBackingTracksEnabled.collectAsStateWithLifecycle()
    if (!isShown) return
    SettingsSection(title = stringResource(Res.string.backing_tracks)) {
        val countInBars by metronomeController.backingCountInBars.collectAsStateWithLifecycle()
        SettingsSubsection(
            title = stringResource(Res.string.backing_count_in),
            description = stringResource(Res.string.backing_count_in_description),
        ) {
            CountInChoice(selected = countInBars, onSelected = metronomeController::setBackingCountInBars)
        }
        val mixer by metronomeController.backingMixer.collectAsStateWithLifecycle()
        BackingMixKind.entries.forEach { kind ->
            val channel = mixer.channelOf(kind)
            SwitchListItem(
                title = stringResource(kind.label),
                isChecked = !channel.isMuted,
                onCheckedChange = { isOn -> metronomeController.updateBackingMixer { withChannel(kind) { copy(isMuted = !isOn) } } },
            )
            VolumeSlider(
                volume = channel.volume,
                onVolumeChanged = { value -> metronomeController.updateBackingMixer { withChannel(kind) { copy(volume = value) } } },
            )
        }
    }
}

private val BackingMixKind.label
    get() = when (this) {
        BackingMixKind.DRUMS -> Res.string.backing_drums
        BackingMixKind.BASS -> Res.string.instrument_bass
        BackingMixKind.GUITAR -> Res.string.backing_plucked_strings
        BackingMixKind.PAD -> Res.string.backing_pad
        BackingMixKind.KEYS -> Res.string.backing_keys
    }
