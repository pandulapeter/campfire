/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut

/**
 * A round filled button [size] wide at the end of one of the dock's tall controls beside the diagrams (play and stop on
 * the tempo chip, the tuner on the instrument card), [label] as what it says, [shortcut] as its key (none where it has
 * none), and [stateSemantics] as what a screen reader hears of its state: the two cards
 * are built alike, so that the row reads tune, the diagrams, play. Its fill says whether what it starts is going
 * ([isActive]: the click sounding, the tuner's sheet open), tonal while not and primary while it is, since neither mark
 * says it by itself (the click's swings only where the visual beat is on).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DockRoundButton(
    modifier: Modifier = Modifier,
    label: String,
    shortcut: KeyShortcut?,
    size: Dp,
    isActive: Boolean,
    onClick: () -> Unit,
    stateSemantics: SemanticsPropertyReceiver.() -> Unit = {},
    mark: @Composable () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val colorSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
    val containerColor by animateColorAsState(
        targetValue = if (isActive) colorScheme.primary else colorScheme.secondaryContainer,
        animationSpec = colorSpec,
    )
    val contentColor by animateColorAsState(
        targetValue = if (isActive) colorScheme.onPrimary else colorScheme.onSecondaryContainer,
        animationSpec = colorSpec,
    )
    CampfireTooltip(modifier = modifier, label = label, shortcut = shortcut) {
        FilledIconButton(
            modifier = Modifier
                .size(size)
                .semantics {
                    contentDescription = label
                    stateSemantics()
                },
            onClick = onClick,
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = containerColor, contentColor = contentColor),
        ) {
            mark()
        }
    }
}

/** How large the mark of a [DockRoundButton] [size] wide is drawn: in the same proportion at every size. */
internal fun dockRoundMarkSize(size: Dp) = size * ROUND_MARK_SHARE

/** A 20 dp mark in a 44 dp button. */
private const val ROUND_MARK_SHARE = 20f / 44f
