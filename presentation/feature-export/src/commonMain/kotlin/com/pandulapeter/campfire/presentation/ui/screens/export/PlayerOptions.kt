/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.export

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.data.model.preferences.ChordNames
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.mapper.toChordNotation
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.print_section_player
import com.pandulapeter.campfire.presentation.resources.print_section_player_description
import com.pandulapeter.campfire.presentation.resources.settings_accidentals
import com.pandulapeter.campfire.presentation.resources.settings_accidentals_flats
import com.pandulapeter.campfire.presentation.resources.settings_accidentals_original
import com.pandulapeter.campfire.presentation.resources.settings_accidentals_sharps
import com.pandulapeter.campfire.presentation.resources.settings_chord_names
import com.pandulapeter.campfire.presentation.resources.settings_chord_names_shapes
import com.pandulapeter.campfire.presentation.resources.settings_chord_names_sounding
import com.pandulapeter.campfire.presentation.resources.settings_instrument
import com.pandulapeter.campfire.presentation.resources.settings_notation
import com.pandulapeter.campfire.presentation.resources.settings_notation_choose
import com.pandulapeter.campfire.presentation.ui.chords.label
import com.pandulapeter.campfire.presentation.ui.components.controls.PICKER_CHIP_HEIGHT
import com.pandulapeter.campfire.presentation.ui.components.controls.PickerChip
import com.pandulapeter.campfire.presentation.ui.components.controls.SegmentedChoice
import com.pandulapeter.campfire.presentation.ui.dialogs.instrument.InstrumentSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.instrument.NotationSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.instrument.TuningSheet
import com.pandulapeter.campfire.presentation.ui.instrument.InstrumentPill
import com.pandulapeter.campfire.presentation.ui.instrument.model.instrumentTuning
import com.pandulapeter.campfire.presentation.ui.playing.playsWithoutCapo
import com.pandulapeter.campfire.presentation.ui.print.PrintSource
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsMessage
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSectionTitle
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSubsection

/**
 * Who the PDF is for ([PrintPlayer]): the instrument and the tuning in their hands and how they read chords, starting from
 * [preferences], the reader's own, and changing none of them. The controls are those the Preferences set the same things
 * with, their sheets composed here rather than by the dialog stack, under which the export would slide away.
 */
@Composable
internal fun PlayerOptions(
    source: PrintSource,
    preferences: UserPreferences,
    player: PrintPlayer,
    onPlayer: (PrintPlayer) -> Unit,
) {
    var picker by rememberSaveable(stateSaver = PICKER_SAVER) { mutableStateOf<PlayerPicker?>(null) }
    val played = preferences.of(player)
    SettingsSectionTitle(text = stringResource(Res.string.print_section_player))
    SettingsMessage(text = stringResource(Res.string.print_section_player_description))
    PrintOptionRow(stringResource(Res.string.settings_instrument)) {
        InstrumentPill(
            instrument = played.instrument,
            tuning = played.instrumentTuning,
            notation = played.chordSpelling.notation.toChordNotation(),
            height = PICKER_CHIP_HEIGHT,
            onInstrumentClicked = { picker = PlayerPicker.INSTRUMENT },
            onTuningClicked = { picker = PlayerPicker.TUNING },
        )
    }
    PrintOptionRow(stringResource(Res.string.settings_notation)) {
        PickerChip(
            text = stringResource(played.chordSpelling.notation.label),
            onClickLabel = stringResource(Res.string.settings_notation_choose),
            onClick = { picker = PlayerPicker.NOTATION },
        )
    }
    SettingsSubsection(title = stringResource(Res.string.settings_accidentals)) {
        SegmentedChoice(
            options = listOf(
                UserPreferences.Accidentals.ORIGINAL to stringResource(Res.string.settings_accidentals_original),
                UserPreferences.Accidentals.FLATS to stringResource(Res.string.settings_accidentals_flats),
                UserPreferences.Accidentals.SHARPS to stringResource(Res.string.settings_accidentals_sharps),
            ),
            selected = played.chordSpelling.accidentals,
            onSelected = { onPlayer(player.copy(accidentals = it)) },
        )
    }
    FoldingOption(modifier = Modifier, isVisible = areCapoNamesOffered(source, played)) {
        SettingsSubsection(title = stringResource(Res.string.settings_chord_names)) {
            SegmentedChoice(
                options = listOf(
                    ChordNames.SHAPES to stringResource(Res.string.settings_chord_names_shapes),
                    ChordNames.SOUNDING to stringResource(Res.string.settings_chord_names_sounding),
                ),
                selected = played.chordNames,
                onSelected = { onPlayer(player.copy(chordNames = it)) },
            )
        }
    }
    val closePicker = { picker = null }
    when (picker) {
        PlayerPicker.INSTRUMENT -> InstrumentSheet(selected = played.instrument, onSelected = { onPlayer(player.copy(instrument = it)) }, onDismiss = closePicker)
        PlayerPicker.TUNING -> TuningSheet(
            preferences = played,
            onSelected = { onPlayer(player.copy(tunings = player.tunings + (played.instrument.id to it.id))) },
            onDismiss = closePicker,
        )
        PlayerPicker.NOTATION -> NotationSheet(selected = played.chordSpelling.notation, onSelected = { onPlayer(player.copy(notation = it)) }, onDismiss = closePicker)
        null -> Unit
    }
}

/** Whether how the chords are named under a capo changes a page: where a song of [source] has one, and never on an instrument without. */
internal fun areCapoNamesOffered(source: PrintSource, played: UserPreferences) =
    !played.playsWithoutCapo && source.songs.any { (it.song?.metadata?.capo ?: 0) != 0 }

private enum class PlayerPicker { INSTRUMENT, TUNING, NOTATION }

/** The sheet that is open by its name, none of them saved as nothing at all. */
private val PICKER_SAVER = Saver<PlayerPicker?, String>(save = { it?.name }, restore = { name -> PlayerPicker.entries.firstOrNull { it.name == name } })
