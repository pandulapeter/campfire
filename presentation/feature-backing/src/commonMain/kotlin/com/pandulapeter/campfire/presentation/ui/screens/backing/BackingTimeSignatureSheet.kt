/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.metronome_time_signature
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.controls.TimeSignaturePicker
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor

/**
 * The draft's time signature, picked on the picker the Metronome tab and Song defaults share; every pick is written at
 * once and heard from the next beat, the style refitted to it, so the sheet only closes. Every pick refits the style as
 * the sheet opened on it, not as the last pick left it, so a meter picked and picked back loses no step.
 */
@Composable
internal fun BackingTimeSignatureSheet(
    timeSignature: TimeSignature,
    onChange: (TimeSignature) -> Unit,
    onDismiss: () -> Unit,
) = CampfireBottomSheet(
    title = stringResource(Res.string.metronome_time_signature),
    onDismiss = onDismiss,
) { contentPadding ->
    CountAsOverlay()
    val scrollState = rememberScrollState()
    TimeSignaturePicker(
        modifier = Modifier
            .weight(1f, fill = false)
            .fillMaxWidth()
            .fadingTopEdge(scrollState, sheetContainerColor())
            .bounceVerticalScroll(scrollState)
            .padding(contentPadding)
            .padding(top = 8.dp, bottom = 8.dp),
        timeSignature = timeSignature,
        onChange = onChange,
    )
}
