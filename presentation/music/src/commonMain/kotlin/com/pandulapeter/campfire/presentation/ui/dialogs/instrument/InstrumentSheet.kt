/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.instrument

import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.instrument_choose
import com.pandulapeter.campfire.presentation.ui.dialogs.instrument.InstrumentList
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll

/**
 * The instrument in the player's hands, the one instrument picker the song details screen, the Tuner tab, the Chords tab,
 * and Settings all open, and the export screen for the player its PDF is for: every instrument the app knows ([InstrumentList]). Its tuning is the [TuningSheet]'s, so that
 * neither list is long enough to hide the other. A pick is handed to [onSelected] at once and closes the sheet, so that the diagrams or
 * the strings it changes are what is seen next.
 */
@Composable
fun InstrumentSheet(
    selected: UserPreferences.Instrument,
    onSelected: (UserPreferences.Instrument) -> Unit,
    onDismiss: () -> Unit,
) {
    CampfireBottomSheet(
        title = stringResource(Res.string.instrument_choose),
        onDismiss = onDismiss,
    ) { contentPadding ->
        val scrollState = rememberScrollState()
        val closeSheet = { close() }
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .fadingTopEdge(scrollState, sheetContainerColor())
                .bounceVerticalScroll(scrollState)
                .padding(contentPadding)
                .padding(bottom = 8.dp),
        ) {
            InstrumentList(
                selected = selected,
                onSelected = { instrument ->
                    onSelected(instrument)
                    closeSheet()
                },
            )
        }
    }
}
