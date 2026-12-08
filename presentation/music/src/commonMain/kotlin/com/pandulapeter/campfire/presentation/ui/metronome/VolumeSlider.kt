/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.metronome

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.preferences.MetronomeSettings
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.metronome_volume
import com.pandulapeter.campfire.presentation.ui.components.CampfireSlider
import kotlin.math.roundToInt

/**
 * A volume from 0 to 1 in the click's steps, as the Click section, the backing's mixer, and the Backing screen's tracks set one.
 *
 * @param label What a screen reader names the slider, the label drawn over it where it has one, so that what is heard
 *   is what is seen.
 */
@Composable
fun VolumeSlider(
    volume: Float,
    onVolumeChanged: (Float) -> Unit,
    label: String = stringResource(Res.string.metronome_volume),
) {
    val step = (volume * MetronomeSettings.VOLUME_STEPS).roundToInt()
    CampfireSlider(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).semantics { contentDescription = label },
        value = step.toFloat(),
        onValueChange = { value ->
            value.roundToInt().let { if (it != step) onVolumeChanged(it / MetronomeSettings.VOLUME_STEPS.toFloat()) }
        },
        valueRange = 0f..MetronomeSettings.VOLUME_STEPS.toFloat(),
        steps = MetronomeSettings.VOLUME_STEPS - 1,
    )
}
