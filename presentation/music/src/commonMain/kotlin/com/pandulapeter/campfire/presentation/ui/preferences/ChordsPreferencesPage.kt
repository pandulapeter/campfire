/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.preferences

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.data.model.preferences.ChordNames
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.settings_accidentals
import com.pandulapeter.campfire.presentation.resources.settings_accidentals_description
import com.pandulapeter.campfire.presentation.resources.settings_accidentals_flats
import com.pandulapeter.campfire.presentation.resources.settings_accidentals_original
import com.pandulapeter.campfire.presentation.resources.settings_accidentals_sharps
import com.pandulapeter.campfire.presentation.resources.settings_capo_keeps_key
import com.pandulapeter.campfire.presentation.resources.settings_capo_keeps_key_description
import com.pandulapeter.campfire.presentation.resources.settings_chord_names
import com.pandulapeter.campfire.presentation.resources.settings_chord_names_description
import com.pandulapeter.campfire.presentation.resources.settings_chord_names_shapes
import com.pandulapeter.campfire.presentation.resources.settings_chord_names_sounding
import com.pandulapeter.campfire.presentation.resources.settings_chord_degrees
import com.pandulapeter.campfire.presentation.resources.settings_chord_degrees_description
import com.pandulapeter.campfire.presentation.resources.settings_group_chord_names
import com.pandulapeter.campfire.presentation.resources.settings_group_diagrams
import com.pandulapeter.campfire.presentation.resources.settings_instrument
import com.pandulapeter.campfire.presentation.resources.settings_instrument_description
import com.pandulapeter.campfire.presentation.resources.settings_notation
import com.pandulapeter.campfire.presentation.resources.settings_notation_choose
import com.pandulapeter.campfire.presentation.resources.settings_notation_description
import com.pandulapeter.campfire.presentation.ui.chords.label
import com.pandulapeter.campfire.presentation.ui.chords.model.shownChordName
import com.pandulapeter.campfire.presentation.mapper.toChordNotation
import com.pandulapeter.campfire.presentation.ui.components.SwitchListItem
import com.pandulapeter.campfire.presentation.ui.components.list.LIST_ITEM_KEYLINE
import com.pandulapeter.campfire.presentation.ui.components.controls.PICKER_CHIP_HEIGHT
import com.pandulapeter.campfire.presentation.ui.components.controls.PickerChip
import com.pandulapeter.campfire.presentation.ui.components.controls.SegmentedChoice
import com.pandulapeter.campfire.presentation.ui.settingsPage.AnimatedSettingsRow
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSubsection
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.instrument.InstrumentPill
import com.pandulapeter.campfire.presentation.ui.instrument.model.instrumentTuning
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSection

/**
 * The Preferences' Chords page, the same in Settings and in the sheet the song details, the Chords, and the Scales tabs
 * open: first how the chords are drawn (the instrument in the player's hands, then the diagrams' degrees), then how they are written (their notation, their accidentals, whether a song's chords name the shapes
 * fingered above its capo or what sounds, and whether its capo stepper keeps the key). The instrument is also picked
 * where it is used (song details, the Tuner, the Chords and the Scales tabs, and the onboarding): this is the one place
 * that finds it with the rest of how a chord is shown.
 */
@Composable
fun ChordsPreferencesPage(
    userPreferences: UserPreferences?,
    preferencesController: PreferencesController,
    showDialog: (DialogType) -> Unit,
) {
    ChordDiagramsSection(userPreferences = userPreferences, preferencesController = preferencesController, showDialog = showDialog)
    // With no Feature on that names a chord the section has no row left, so it goes with its heading.
    AnimatedVisibility(
        visible = areChordSpellingRowsShown(userPreferences),
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        ChordNamesSection(userPreferences = userPreferences, preferencesController = preferencesController, showDialog = showDialog)
    }
}

/** The instrument the diagrams are drawn for, and whether they carry their degrees; whether a song shows them is the Song page's dock section. */
@Composable
private fun ChordDiagramsSection(
    userPreferences: UserPreferences?,
    preferencesController: PreferencesController,
    showDialog: (DialogType) -> Unit,
) = SettingsSection(title = stringResource(Res.string.settings_group_diagrams)) {
    val notation = (userPreferences?.chordSpelling ?: UserPreferences.ChordSpelling.Default).notation.toChordNotation()
    SettingsSubsection(
        title = stringResource(Res.string.settings_instrument),
        description = stringResource(Res.string.settings_instrument_description),
    ) {
        InstrumentPill(
            modifier = Modifier.padding(horizontal = LIST_ITEM_KEYLINE),
            instrument = userPreferences?.instrument ?: UserPreferences.Instrument.GUITAR,
            tuning = userPreferences?.instrumentTuning,
            notation = notation,
            // As tall as the notation's and the language's picker chips, so the pills of the Preferences match.
            height = PICKER_CHIP_HEIGHT,
            // Over this page's sheet rather than in its place, so that picking one comes back here (DialogStack).
            onInstrumentClicked = { showDialog(DialogType.Instrument) },
            onTuningClicked = { showDialog(DialogType.Tuning) },
        )
    }
    // A degree labels a diagram, a song's or one of the chords a scale sheet lists, so the row is there only where one
    // of them is drawn.
    AnimatedSettingsRow(isVisible = isChordDegreesSwitchShown(userPreferences)) {
        SwitchListItem(
            title = stringResource(Res.string.settings_chord_degrees),
            description = stringResource(Res.string.settings_chord_degrees_description),
            isChecked = userPreferences?.areChordDegreesEnabled == true,
            onCheckedChange = preferencesController::setChordDegreesEnabled,
        )
    }
}

/**
 * How the chords are written: their notation, their accidentals, whether a song's chords name the shapes fingered above
 * its capo or what sounds, and whether its capo stepper keeps the key.
 */
@Composable
private fun ChordNamesSection(
    userPreferences: UserPreferences?,
    preferencesController: PreferencesController,
    showDialog: (DialogType) -> Unit,
) = SettingsSection(title = stringResource(Res.string.settings_group_chord_names)) {
    // The notation and the accidentals only decide how a chord or a key is written, so with nothing shown that names one
    // the whole section goes ([areChordSpellingRowsShown]). The accidentals stay under a numbering, since they still
    // spell the key it counts from.
    // The examples under the settings below are written in the notation picked here, so they change with it.
    val notation = (userPreferences?.chordSpelling ?: UserPreferences.ChordSpelling.Default).notation.toChordNotation()
    NotationChoice(
        selected = (userPreferences?.chordSpelling ?: UserPreferences.ChordSpelling.Default).notation,
        // Over this page's sheet rather than in its place, so that picking one comes back here (DialogStack).
        onClicked = { showDialog(DialogType.Notation) },
    )
    SettingsSubsection(
        title = stringResource(Res.string.settings_accidentals),
        description = stringResource(
            Res.string.settings_accidentals_description,
            shownChordName("Bb", notation),
            shownChordName("A#", notation),
        ),
    ) {
        SegmentedChoice(
            options = listOf(
                UserPreferences.Accidentals.ORIGINAL to stringResource(Res.string.settings_accidentals_original),
                UserPreferences.Accidentals.FLATS to stringResource(Res.string.settings_accidentals_flats),
                UserPreferences.Accidentals.SHARPS to stringResource(Res.string.settings_accidentals_sharps),
            ),
            selected = userPreferences?.chordSpelling?.accidentals,
            onSelected = preferencesController::setAccidentals,
        )
    }
    // Only a song's chords are named by their shapes, so it says nothing with the songs or their chords off, and nothing
    // on the keyboard, which is fingered as it sounds and always reads what sounds, as its description says.
    AnimatedSettingsRow(isVisible = isChordNamesRowShown(userPreferences)) {
        SettingsSubsection(
            title = stringResource(Res.string.settings_chord_names),
            description = stringResource(Res.string.settings_chord_names_description),
        ) {
            SegmentedChoice(
                options = listOf(
                    ChordNames.SHAPES to stringResource(Res.string.settings_chord_names_shapes),
                    ChordNames.SOUNDING to stringResource(Res.string.settings_chord_names_sounding),
                ),
                selected = userPreferences?.chordNames,
                onSelected = preferencesController::setChordNames,
            )
        }
    }
    // Unlike the names, this moves what the band hears, so it is there on the keyboard too, whose capo stepper is the
    // band's, and goes only with the songs or their chords.
    AnimatedSettingsRow(isVisible = areSongCapoRowsShown(userPreferences)) {
        SwitchListItem(
            title = stringResource(Res.string.settings_capo_keeps_key),
            description = stringResource(Res.string.settings_capo_keeps_key_description),
            isChecked = userPreferences?.capoKeepsKey == true,
            onCheckedChange = preferencesController::setCapoKeepsKey,
        )
    }
}

/**
 * The notation chords are written in, as a chip naming it that opens a sheet of the five ([DialogType.Notation]), like
 * the instrument's chips elsewhere: a list of five radio rows was the longest thing on the tab for a choice made once.
 */
@Composable
private fun NotationChoice(
    selected: UserPreferences.Notation,
    onClicked: () -> Unit,
) = SettingsSubsection(
    title = stringResource(Res.string.settings_notation),
    description = stringResource(Res.string.settings_notation_description),
) {
    PickerChip(
        modifier = Modifier.padding(horizontal = LIST_ITEM_KEYLINE),
        text = stringResource(selected.label),
        onClickLabel = stringResource(Res.string.settings_notation_choose),
        onClick = onClicked,
    )
}
