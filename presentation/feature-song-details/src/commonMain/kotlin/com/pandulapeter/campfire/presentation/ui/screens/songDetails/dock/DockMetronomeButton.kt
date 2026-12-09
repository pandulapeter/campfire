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
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.metronome_stop
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeIcon

/**
 * Play and stop for the click, as the end of the dock's tempo chip and of its metronome panel: the metronome mark rather
 * than a play mark, which the dock's other play buttons (a section's backing, auto scroll) already draw, swinging with
 * the click ([DockMetronome.iconBeat], where the visual beat is on) and in the primary color while it sounds, as the
 * Backing screen's click is, so that a click without the visual beat still shows. It takes the press over the row's
 * whole height ([DockEndButton]), M said as its key. The tall tempo chip's is [DockRoundMetronomeButton].
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DockMetronomeButton(
    modifier: Modifier = Modifier,
    metronome: DockMetronome,
) {
    val isSounding = metronome.panel.isClickSounding
    val tint by animateColorAsState(
        targetValue = if (isSounding) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
    )
    DockEndButton(
        modifier = modifier,
        label = stringResource(if (isSounding) Res.string.metronome_stop else Res.string.metronome_start),
        shortcut = KeyShortcut.METRONOME,
        onClick = metronome.onPlayStop,
    ) {
        MetronomeIcon(
            modifier = Modifier.size(DOCK_END_MARK_SIZE),
            beat = metronome.iconBeat,
            contentDescription = null,
            tint = tint,
        )
    }
}

/**
 * Play and stop for the click as a round button ([DockRoundButton], [size] wide): the end of the tall tempo chip beside
 * the diagrams, where there is room for a button a finger finds without looking. Its mark is [DockMetronomeButton]'s;
 * its fill says whether the click sounds, tonal while silent and primary while sounding, since a mark that only swings
 * would not say it where the visual beat is off.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DockRoundMetronomeButton(
    modifier: Modifier = Modifier,
    metronome: DockMetronome,
    size: Dp,
) {
    val isSounding = metronome.panel.isClickSounding
    val colorScheme = MaterialTheme.colorScheme
    val colorSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
    val containerColor by animateColorAsState(
        targetValue = if (isSounding) colorScheme.primary else colorScheme.secondaryContainer,
        animationSpec = colorSpec,
    )
    val contentColor by animateColorAsState(
        targetValue = if (isSounding) colorScheme.onPrimary else colorScheme.onSecondaryContainer,
        animationSpec = colorSpec,
    )
    DockRoundButton(
        modifier = modifier,
        label = stringResource(if (isSounding) Res.string.metronome_stop else Res.string.metronome_start),
        shortcut = KeyShortcut.METRONOME,
        size = size,
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = containerColor, contentColor = contentColor),
        onClick = metronome.onPlayStop,
    ) {
        MetronomeIcon(
            modifier = Modifier.size(dockRoundMarkSize(size)),
            beat = metronome.iconBeat,
            contentDescription = null,
            tint = contentColor,
            // The primary pulse would vanish into the sounding button's primary fill: the beat is its swing and growth.
            pulseColor = contentColor,
        )
    }
}
