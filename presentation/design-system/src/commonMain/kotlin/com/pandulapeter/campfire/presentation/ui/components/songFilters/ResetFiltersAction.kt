/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.songFilters

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.songs_filters_reset

/**
 * Empties every group of [SongFilters] at once, from the header of their sheet. It is offered for exactly as long as the
 * filter action carries its badge, since what it resets is the selection that badge points at. It keeps its room while it
 * is not, unseen and out of a screen reader's reach, since the header lays its title out around the width of its actions
 * and a first chip ticked must move nothing.
 */
@Composable
fun ResetFiltersAction(
    isVisible: Boolean,
    onClick: () -> Unit,
) {
    val alpha by animateFloatAsState(if (isVisible) 1f else 0f)
    TextButton(
        modifier = Modifier
            .padding(start = 4.dp, end = 8.dp)
            .graphicsLayer { this.alpha = alpha }
            .then(if (isVisible) Modifier else Modifier.clearAndSetSemantics {}),
        enabled = isVisible,
        // Fading out as it was rather than greyed first.
        colors = ButtonDefaults.textButtonColors(disabledContentColor = MaterialTheme.colorScheme.primary),
        onClick = onClick,
    ) {
        Text(text = stringResource(Res.string.songs_filters_reset))
    }
}
