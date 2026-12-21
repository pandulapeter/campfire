/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.instrument

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.components.list.LIST_ITEM_KEYLINE
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.instrument.model.instrumentTuning

/**
 * The [InstrumentPill] a sheet over a song starts with where the song's dock has no instrument card
 * (`isDockInstrumentCardShown`), its choices put over the sheet.
 */
@Composable
internal fun SheetInstrumentPill(
    preferences: UserPreferences,
    notation: ChordNotation,
    isEnabled: Boolean = true,
    showDialog: (DialogType) -> Unit,
) = InstrumentPill(
    modifier = Modifier.padding(horizontal = LIST_ITEM_KEYLINE).padding(bottom = 8.dp),
    instrument = preferences.instrument,
    tuning = preferences.instrumentTuning,
    notation = notation,
    isEnabled = isEnabled,
    onInstrumentClicked = { showDialog(DialogType.Instrument) },
    onTuningClicked = { showDialog(DialogType.Tuning) },
)
