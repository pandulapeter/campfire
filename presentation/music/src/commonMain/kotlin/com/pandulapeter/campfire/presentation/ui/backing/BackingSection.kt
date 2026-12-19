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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.mapper.toChordNotation
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_count_in
import com.pandulapeter.campfire.presentation.resources.backing_count_in_description
import com.pandulapeter.campfire.presentation.resources.backing_drums
import com.pandulapeter.campfire.presentation.resources.backing_keys
import com.pandulapeter.campfire.presentation.resources.backing_pad
import com.pandulapeter.campfire.presentation.resources.backing_reference_pitch
import com.pandulapeter.campfire.presentation.resources.backing_reference_pitch_description
import com.pandulapeter.campfire.presentation.resources.backing_plucked_strings
import com.pandulapeter.campfire.presentation.resources.backing_melody
import com.pandulapeter.campfire.presentation.resources.backing_mix_band
import com.pandulapeter.campfire.presentation.resources.backing_mix_band_description
import com.pandulapeter.campfire.presentation.resources.backing_mix_song
import com.pandulapeter.campfire.presentation.resources.backing_mix_song_description
import com.pandulapeter.campfire.presentation.resources.backing_tabs
import com.pandulapeter.campfire.presentation.resources.backing_tracks
import com.pandulapeter.campfire.presentation.resources.instrument_bass
import com.pandulapeter.campfire.presentation.ui.components.SwitchListItem
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeController
import com.pandulapeter.campfire.presentation.ui.metronome.VolumeSlider
import com.pandulapeter.campfire.presentation.ui.settingsPage.AnimatedSettingsRow
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSection
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSubsection
import com.pandulapeter.campfire.presentation.ui.tuner.REFERENCE_NOTE
import com.pandulapeter.campfire.presentation.ui.tuner.ReferencePitchStepper
import com.pandulapeter.campfire.presentation.ui.tuner.TunerController
import com.pandulapeter.campfire.presentation.ui.tuner.model.noteNameWithOctave

/**
 * How a backing is played on this device: its count-in from silence (`UserPreferences.backingCountInBars`), the
 * reference pitch it is tuned to (the tuner's own, `TunerSettings.referencePitch`, never a copy of it), and its mix
 * (`UserPreferences.backingMixer`), each kind of instrument switched on or off and its volume under it while it is on,
 * so that a player who plays the bass part themselves takes the bass out. It is the Backing page of the Settings and of
 * the Preferences sheet, the one the Backing screen's sheet opens on, never on the Metronome tab, which plays no
 * backing, and it is gone with the Backing tracks feature off. A mute folds the volume away and keeps it for when the
 * kind is switched on again, where the click's volume at zero is its only mute. The mix is in two sections, the band's
 * instruments and the parts the song writes out ([BackingMixKind.isWrittenInSong]), since a tab or a melody is no
 * instrument of the band; the second is left out where nothing heard can hold such a part ([areSongPartsShown] false:
 * the Backing screen's draft plays no tab and no tune), as a page that changes nothing is.
 */
@Composable
fun BackingSection(
    metronomeController: MetronomeController,
    tunerController: TunerController,
    userPreferences: UserPreferences?,
    areSongPartsShown: Boolean,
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
        BackingReferencePitch(tunerController = tunerController, userPreferences = userPreferences)
    }
    BackingMixSection(
        metronomeController = metronomeController,
        title = stringResource(Res.string.backing_mix_band),
        description = stringResource(Res.string.backing_mix_band_description),
        kinds = BackingMixKind.entries.filterNot { it.isWrittenInSong },
    )
    if (areSongPartsShown) {
        BackingMixSection(
            metronomeController = metronomeController,
            title = stringResource(Res.string.backing_mix_song),
            description = stringResource(Res.string.backing_mix_song_description),
            kinds = BackingMixKind.entries.filter { it.isWrittenInSong },
        )
    }
}

/** A section of the mixer: each of [kinds] switched on or off, its volume under it while it is on. */
@Composable
private fun BackingMixSection(
    metronomeController: MetronomeController,
    title: String,
    description: String,
    kinds: List<BackingMixKind>,
) = SettingsSection(title = title) {
    val mixer by metronomeController.backingMixer.collectAsStateWithLifecycle()
    SettingsSubsection(description = description) {
        Column {
            kinds.forEach { kind ->
                val channel = mixer.channelOf(kind)
                SwitchListItem(
                    title = stringResource(kind.label),
                    isChecked = !channel.isMuted,
                    onCheckedChange = { isOn -> metronomeController.updateBackingMixer { withChannel(kind) { copy(isMuted = !isOn) } } },
                )
                // A switched-off kind's volume is not heard, so its slider folds away; the volume is kept in the mixer for
                // when the kind is switched on again.
                AnimatedSettingsRow(isVisible = !channel.isMuted) {
                    VolumeSlider(
                        volume = channel.volume,
                        onVolumeChanged = { value -> metronomeController.updateBackingMixer { withChannel(kind) { copy(volume = value) } } },
                    )
                }
            }
        }
    }
}

/**
 * The tuner's own reference pitch, written through [TunerController] as the tuners write it, so that a held stepper here
 * and a tuner's pending write are one value and never race. It stays with the Tuner feature off, since the backing is
 * played at it either way.
 *
 * The stepper comes without the tuners' play-A toggle: a tuner's tone is let start only on the Tuner tab or under the
 * tuner sheet (the web's audio waits for that rule) and is stopped as they go (`SoundLifetime`), neither of which
 * follows a Settings tab or a page of this sheet, and over the Backing screen it would sound beside a playing backing.
 */
@Composable
private fun BackingReferencePitch(
    tunerController: TunerController,
    userPreferences: UserPreferences?,
) {
    val tunerSettings by tunerController.tunerSettings.collectAsStateWithLifecycle()
    val notation = (userPreferences?.chordSpelling ?: UserPreferences.ChordSpelling.Default).notation.toChordNotation()
    SettingsSubsection(
        title = stringResource(Res.string.backing_reference_pitch),
        description = textResource(Res.string.backing_reference_pitch_description, noteNameWithOctave(REFERENCE_NOTE, notation)),
    ) {
        ReferencePitchStepper(
            modifier = Modifier.padding(horizontal = 16.dp),
            referencePitch = tunerSettings.referencePitch,
            notation = notation,
            onReferencePitchChanged = { value -> tunerController.updateTunerSettings { copy(referencePitch = value) } },
        )
    }
}

private val BackingMixKind.label
    get() = when (this) {
        BackingMixKind.DRUMS -> Res.string.backing_drums
        BackingMixKind.BASS -> Res.string.instrument_bass
        BackingMixKind.GUITAR -> Res.string.backing_plucked_strings
        BackingMixKind.PAD -> Res.string.backing_pad
        BackingMixKind.KEYS -> Res.string.backing_keys
        BackingMixKind.TAB -> Res.string.backing_tabs
        BackingMixKind.MELODY -> Res.string.backing_melody
    }
