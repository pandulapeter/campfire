/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_dock_open_playing
import com.pandulapeter.campfire.presentation.ui.components.controls.STEPPER_HEIGHT
import com.pandulapeter.campfire.presentation.ui.components.controls.key.KeyChipContent
import com.pandulapeter.campfire.presentation.ui.components.controls.key.KeyChipText
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.ControlPillFrame
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.DockControlPill

/**
 * The app bar's key chip: what [KeyChipContent] draws in one outlined control with no fill ([DockControlPill],
 * [ControlPillFrame.OUTLINED]: a fill made it read as one of the song's section headers, which are filled pills), a rounded
 * rectangle rather than a pill so that its two lines are not cut by round ends. Two short lines rather than one long one,
 * so that the chip takes as little of the title's room as it can: a phone's bar holds the title, the chip, the star, and
 * the overflow button side by side. As tall as a stepper ([STEPPER_HEIGHT]), more at a large system text size. The whole
 * of it opens the Playing sheet ([onClick]), none in read only mode, whose chip only reads and so drops its outline too,
 * fading it. Where the key names the shapes fingered above a capo ([KeyChipText.namesShapes]) the words name the shapes
 * ("Em shapes"), since the title's subtitle then names the key that sounds and two keys for one song would leave the
 * reader to guess which is which.
 */
@Composable
internal fun KeyChip(
    modifier: Modifier = Modifier,
    text: KeyChipText,
    onClick: (() -> Unit)?,
) = DockControlPill(
    modifier = modifier.heightIn(min = STEPPER_HEIGHT),
    shape = RoundedCornerShape(KEY_CHIP_CORNER),
    frame = if (onClick != null) ControlPillFrame.OUTLINED else ControlPillFrame.NONE,
    onClickLabel = stringResource(Res.string.song_details_dock_open_playing),
    onClick = onClick,
) {
    // The box takes the pill's least height and centres the lines in it: given that height themselves, they were
    // laid out from its top.
    Box(
        modifier = Modifier.padding(horizontal = KEY_CHIP_PADDING),
        contentAlignment = Alignment.Center,
    ) {
        KeyChipContent(text = text)
    }
}

private val KEY_CHIP_PADDING = 8.dp

/** Moderate corners: a pill's round ends would cut into the capo's line. */
private val KEY_CHIP_CORNER = 12.dp
