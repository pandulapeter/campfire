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

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.preferences.MelodyVoice
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_keys
import com.pandulapeter.campfire.presentation.resources.backing_organ
import com.pandulapeter.campfire.presentation.resources.backing_tone
import com.pandulapeter.campfire.presentation.resources.backing_vibraphone
import com.pandulapeter.campfire.presentation.resources.instrument_guitar
import com.pandulapeter.campfire.presentation.ui.components.controls.ChipChoice

/** What a tune's melody is played on over its backing. */
@Composable
internal fun MelodyVoiceChoice(
    selected: MelodyVoice,
    onSelected: (MelodyVoice) -> Unit,
) = ChipChoice(
    modifier = Modifier.padding(bottom = 8.dp),
    options = MelodyVoice.entries.map { it to stringResource(it.label) },
    selected = selected,
    onSelected = onSelected,
)

private val MelodyVoice.label
    get() = when (this) {
        MelodyVoice.VIBRAPHONE -> Res.string.backing_vibraphone
        MelodyVoice.KEYS -> Res.string.backing_keys
        MelodyVoice.GUITAR -> Res.string.instrument_guitar
        MelodyVoice.ORGAN -> Res.string.backing_organ
        MelodyVoice.TONE -> Res.string.backing_tone
    }
