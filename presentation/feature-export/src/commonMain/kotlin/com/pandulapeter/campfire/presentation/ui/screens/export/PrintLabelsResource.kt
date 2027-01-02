/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.export

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.print_capo_sounding
import com.pandulapeter.campfire.presentation.resources.print_label_value
import com.pandulapeter.campfire.presentation.resources.print_missing
import com.pandulapeter.campfire.presentation.resources.print_time
import com.pandulapeter.campfire.presentation.resources.scales
import com.pandulapeter.campfire.presentation.resources.song_details_chord_tuning
import com.pandulapeter.campfire.presentation.resources.song_details_capo_shapes
import com.pandulapeter.campfire.presentation.resources.song_details_tempo
import com.pandulapeter.campfire.presentation.resources.song_details_transposition
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_capo
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_key
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_tempo
import com.pandulapeter.campfire.presentation.resources.song_image_not_found
import com.pandulapeter.campfire.presentation.ui.chords.chordTuningLabel
import com.pandulapeter.campfire.presentation.mapper.toChordNotation
import com.pandulapeter.campfire.presentation.localization.plainTextResource
import com.pandulapeter.campfire.presentation.resources.setlists_break
import com.pandulapeter.campfire.presentation.ui.instrument.model.chordTuning
import com.pandulapeter.campfire.presentation.ui.instrument.model.instrumentLabel
import com.pandulapeter.campfire.presentation.ui.print.LABELLED_LABEL
import com.pandulapeter.campfire.presentation.ui.print.LABELLED_VALUE
import com.pandulapeter.campfire.presentation.ui.print.PrintLabels
import com.pandulapeter.campfire.presentation.ui.print.SHAPES_KEY
import com.pandulapeter.campfire.presentation.ui.print.TEMPO_VALUE
import com.pandulapeter.campfire.presentation.ui.songLayout.rememberDefaultSectionLabels

/**
 * The words the PDF prints its values under, in the app's language, the way a value follows its label there, and the line
 * naming the instrument and the tuning its chord diagrams are drawn for, which says nothing for the instruments the
 * diagrams name themselves.
 */
@Composable
internal fun rememberPrintLabels(preferences: UserPreferences?): PrintLabels {
    val key = stringResource(Res.string.song_editor_insert_key)
    val transposition = stringResource(Res.string.song_details_transposition)
    val capo = stringResource(Res.string.song_editor_insert_capo)
    val tempo = stringResource(Res.string.song_editor_insert_tempo)
    val tempoValue = plainTextResource(Res.string.song_details_tempo, TEMPO_VALUE)
    val time = stringResource(Res.string.print_time)
    val missing = stringResource(Res.string.print_missing)
    val unnamedBreak = stringResource(Res.string.setlists_break)
    val labelledValue = plainTextResource(Res.string.print_label_value, LABELLED_LABEL, LABELLED_VALUE)
    val scales = stringResource(Res.string.scales)
    val capoWithShapes = plainTextResource(Res.string.song_details_capo_shapes, LABELLED_VALUE, SHAPES_KEY)
    val capoSounding = plainTextResource(Res.string.print_capo_sounding, LABELLED_VALUE)
    val imageNotFound = plainTextResource(Res.string.song_image_not_found, LABELLED_VALUE)
    val sections = rememberDefaultSectionLabels()
    val chordTuning = preferences?.let { preferences ->
        preferences.chordTuning()?.let { tuning ->
            listOfNotNull(
                instrumentLabel(preferences.instrument).takeIf { preferences.instrument !in INSTRUMENTS_NAMED_BY_DIAGRAMS },
                if (tuning.isStandard) {
                    null
                } else {
                    stringResource(Res.string.song_details_chord_tuning, chordTuningLabel(tuning, preferences.chordSpelling.notation.toChordNotation()))
                },
            ).joinToString(" · ").ifEmpty { null }
        }
    }
    val isRightToLeft = LocalLayoutDirection.current == LayoutDirection.Rtl
    return remember(key, transposition, capo, tempo, tempoValue, time, missing, sections, chordTuning, unnamedBreak, scales, labelledValue, capoWithShapes, capoSounding, imageNotFound, isRightToLeft) {
        PrintLabels(
            key = key,
            transposition = transposition,
            capo = capo,
            tempo = tempo,
            tempoValue = tempoValue,
            time = time,
            missing = missing,
            sections = sections,
            chordTuning = chordTuning,
            unnamedBreak = unnamedBreak,
            scales = scales,
            labelledValue = labelledValue,
            capoWithShapes = capoWithShapes,
            capoSounding = capoSounding,
            imageNotFound = imageNotFound,
            isRightToLeft = isRightToLeft,
        )
    }
}

/**
 * The instruments the PDF's tuning line leaves unnamed: the guitar's diagrams are what a reader expects, the twelve-string
 * is drawn as the guitar, and the keyboard's diagram is a keyboard.
 */
private val INSTRUMENTS_NAMED_BY_DIAGRAMS = setOf(
    UserPreferences.Instrument.GUITAR,
    UserPreferences.Instrument.GUITAR_TWELVE_STRING,
    UserPreferences.Instrument.KEYBOARD,
)
