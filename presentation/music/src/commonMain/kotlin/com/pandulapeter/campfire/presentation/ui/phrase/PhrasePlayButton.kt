/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.phrase

import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import com.pandulapeter.campfire.presentation.ui.components.menu.NEW_ITEM_BUTTON_SIZE
import com.pandulapeter.campfire.presentation.ui.metronome.PlayStopMark

/**
 * The Tuner tab's reference tone toggle, here playing a sheet's phrase (a scale, a chord) once and turning back to Play
 * as its last note is struck, while that rings on. [label] names what it plays, for its tooltip and a screen reader.
 */
@Composable
internal fun PhrasePlayButton(
    modifier: Modifier = Modifier,
    isPlaying: Boolean,
    label: String,
    onTogglePlaying: () -> Unit,
) = CampfireTooltip(
    modifier = modifier,
    label = label,
) {
    FilledIconToggleButton(
        modifier = Modifier.size(NEW_ITEM_BUTTON_SIZE),
        checked = isPlaying,
        onCheckedChange = { onTogglePlaying() },
        colors = IconButtonDefaults.filledIconToggleButtonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            checkedContainerColor = MaterialTheme.colorScheme.primary,
            checkedContentColor = MaterialTheme.colorScheme.onPrimary,
        ),
    ) {
        PlayStopMark(
            modifier = Modifier.semantics { contentDescription = label },
            isPlaying = isPlaying,
            size = 20.dp,
            color = LocalContentColor.current,
        )
    }
}
