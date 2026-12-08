/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.tuner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.tuner_play_reference
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import com.pandulapeter.campfire.presentation.ui.components.appBar.NEW_ITEM_BUTTON_GAP
import com.pandulapeter.campfire.presentation.ui.components.menu.NEW_ITEM_BUTTON_SIZE
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.NEW_BUTTON_Z_INDEX
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.SEARCH_PILL_Z_INDEX
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.TabChromeContent
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.TabChromeElement
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.drawnContainerColor
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.rememberSharedTabChrome
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.sharedTabChrome
import com.pandulapeter.campfire.presentation.ui.metronome.PlayStopMark
import com.pandulapeter.campfire.presentation.ui.tuner.model.noteName

/**
 * The frequency of A4 everything is tuned from ([ReferencePitchStepper]), and a toggle that plays that A until it is
 * tapped again: the pill and the filled circle of the list screens' bar, where they stand on the Tuner tab (see
 * `ToolInstrumentSetting`), under the instrument where the line is too narrow for both, the pill as tall as the
 * instrument's beside it, as on a song's page, and under the strings of song details' tuner sheet.
 *
 * @param isTabChromePart Whether these are the Tuner tab's, which a tab swap carries over as the list screens' search
 *   pill (the reference pitch's pill) and New button (the circle), each drawing its container in its stead.
 */
@Composable
fun ReferencePitchControls(
    modifier: Modifier = Modifier,
    referencePitch: Int,
    notation: ChordNotation,
    isReferenceTonePlaying: Boolean,
    onReferencePitchChanged: (Int) -> Unit,
    onToggleReferenceTone: () -> Unit,
    isTabChromePart: Boolean = false,
) = Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(NEW_ITEM_BUTTON_GAP),
) {
    // On the Tuner tab it stands where the list screens' search pill does, so a tab swap morphs one into the other, its
    // value and buttons crossing with the closed pill's buttons or the open field (see SharedTabChrome).
    val pillColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val pillChrome = if (isTabChromePart) {
        rememberSharedTabChrome(element = TabChromeElement.SEARCH_PILL, containerColor = pillColor, content = TabChromeContent.REFERENCE_PITCH)
    } else {
        null
    }
    ReferencePitchStepper(
        modifier = Modifier.sharedTabChrome(chrome = pillChrome, zIndex = SEARCH_PILL_Z_INDEX, isContainerDrawnOutsideSwaps = true),
        referencePitch = referencePitch,
        notation = notation,
        onReferencePitchChanged = onReferencePitchChanged,
        containerColor = pillChrome.drawnContainerColor(pillColor),
    )
    val description = stringResource(Res.string.tuner_play_reference, noteName(REFERENCE_NOTE, notation))
    CampfireTooltip(label = description) {
        // On the Tuner tab, a tab swap carries it over as the New button whose spot it takes on a wide line: one
        // container, only the icon crossing (see SharedTabChrome), which draws the container in its stead.
        val containerColor = MaterialTheme.colorScheme.primary
        val chrome = if (isTabChromePart) {
            rememberSharedTabChrome(
                element = TabChromeElement.NEW_BUTTON,
                containerColor = containerColor,
                content = if (isReferenceTonePlaying) TabChromeContent.STOP else TabChromeContent.PLAY,
            )
        } else {
            null
        }
        val drawnContainerColor = chrome.drawnContainerColor(containerColor)
        FilledIconToggleButton(
            modifier = Modifier
                .sharedTabChrome(chrome = chrome, zIndex = NEW_BUTTON_Z_INDEX, isContainerDrawnOutsideSwaps = true)
                .size(NEW_ITEM_BUTTON_SIZE),
            checked = isReferenceTonePlaying,
            onCheckedChange = { onToggleReferenceTone() },
            colors = IconButtonDefaults.filledIconToggleButtonColors(
                containerColor = drawnContainerColor,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                checkedContainerColor = drawnContainerColor,
                checkedContentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
            PlayStopMark(
                modifier = Modifier.semantics { contentDescription = description },
                isPlaying = isReferenceTonePlaying,
                color = LocalContentColor.current,
            )
        }
    }
}
