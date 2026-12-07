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

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_click_silence
import com.pandulapeter.campfire.presentation.resources.backing_click_sound
import com.pandulapeter.campfire.presentation.resources.ic_tune
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.metronome_stop
import com.pandulapeter.campfire.presentation.resources.settings_preferences
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import com.pandulapeter.campfire.presentation.ui.components.appBar.NEW_ITEM_BUTTON_END_INSET
import com.pandulapeter.campfire.presentation.ui.components.menu.NEW_ITEM_BUTTON_SIZE
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.NEW_BUTTON_Z_INDEX
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.TabChromeContent
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.TabChromeElement
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.drawnContainerColor
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.rememberSharedTabChrome
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.sharedTabChrome
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeIcon
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeIconBeat
import com.pandulapeter.campfire.presentation.ui.metronome.PlayStopMark
import com.pandulapeter.campfire.presentation.ui.metronome.TempoStepper
import org.jetbrains.compose.resources.painterResource

/**
 * The Backing screen's pinned row: the draft's tempo on the song's own tempo pill (Tap and a typed number included), the
 * Preferences (with the icon and the name of song details' menu entry, as the Chords and Scales tabs' pill has), the
 * click under the backing, and play and stop at the window's end on the New button's spot, as the Metronome tab's. The
 * Preferences are a button of the row rather than an overflow menu of one entry, and take no height of their own.
 *
 * @param isClickToggleEnabled Whether a backing is on the engine, the only time its clicks are this button's to sound:
 *   a click started alone here would count the Metronome tab's tempo rather than the draft's, so none is offered.
 * @param clickBeat Where the click's mark is in the beat: it swings and pulses with the clicks heard, still while they
 *   are silent.
 */
@Composable
internal fun BackingControls(
    modifier: Modifier = Modifier,
    bpm: Int,
    isPlaying: Boolean,
    isClickToggleEnabled: Boolean,
    isClickSounding: Boolean,
    clickBeat: MetronomeIconBeat,
    onBpmChanged: (Int) -> Unit,
    onClickToggled: () -> Unit,
    onPlayStop: () -> Unit,
    onPreferencesClicked: () -> Unit,
    contentPadding: PaddingValues,
) {
    val layoutDirection = LocalLayoutDirection.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = contentPadding.calculateStartPadding(layoutDirection) + 16.dp,
                end = contentPadding.calculateEndPadding(layoutDirection) + NEW_ITEM_BUTTON_END_INSET,
            )
            .height(NEW_ITEM_BUTTON_SIZE),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TempoStepper(
            bpm = bpm,
            // The draft's tempo is nobody's override, as the Metronome tab's is not.
            isDefault = true,
            onStep = { delta -> onBpmChanged(bpm + delta) },
            onSet = onBpmChanged,
            onReset = null,
        )
        Spacer(modifier = Modifier.weight(1f))
        CampfireIconButton(
            icon = painterResource(Res.drawable.ic_tune),
            label = stringResource(Res.string.settings_preferences),
            onClick = onPreferencesClicked,
        )
        ClickToggle(
            isEnabled = isClickToggleEnabled,
            isSounding = isClickSounding,
            beat = clickBeat,
            onToggled = onClickToggled,
        )
        Spacer(modifier = Modifier.width(8.dp))
        PlayStopButton(
            isPlaying = isPlaying,
            onPlayStop = onPlayStop,
        )
    }
}

@Composable
private fun ClickToggle(
    isEnabled: Boolean,
    isSounding: Boolean,
    beat: MetronomeIconBeat,
    onToggled: () -> Unit,
) {
    val label = stringResource(if (isSounding) Res.string.backing_click_silence else Res.string.backing_click_sound)
    CampfireTooltip(label = label) {
        FilledTonalIconToggleButton(
            checked = isSounding && isEnabled,
            enabled = isEnabled,
            onCheckedChange = { onToggled() },
        ) {
            MetronomeIcon(beat = beat, contentDescription = label)
        }
    }
}

/** The Metronome tab's play button, drawn the same, so that a tab swap carries it over as that button. */
@Composable
private fun PlayStopButton(
    isPlaying: Boolean,
    onPlayStop: () -> Unit,
) {
    val label = stringResource(if (isPlaying) Res.string.metronome_stop else Res.string.metronome_start)
    CampfireTooltip(label = label) {
        val colors = IconButtonDefaults.filledIconButtonColors()
        val chrome = rememberSharedTabChrome(
            element = TabChromeElement.NEW_BUTTON,
            containerColor = colors.containerColor,
            content = if (isPlaying) TabChromeContent.STOP else TabChromeContent.PLAY,
        )
        FilledIconButton(
            modifier = Modifier
                .sharedTabChrome(chrome = chrome, zIndex = NEW_BUTTON_Z_INDEX, isContainerDrawnOutsideSwaps = true)
                .size(NEW_ITEM_BUTTON_SIZE)
                .semantics { contentDescription = label },
            onClick = onPlayStop,
            colors = colors.copy(containerColor = chrome.drawnContainerColor(colors.containerColor)),
        ) {
            PlayStopMark(isPlaying = isPlaying, size = 24.dp)
        }
    }
}
