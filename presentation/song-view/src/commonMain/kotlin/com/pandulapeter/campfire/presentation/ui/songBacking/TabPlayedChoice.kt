/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songBacking

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_tab_not_played
import com.pandulapeter.campfire.presentation.resources.backing_tab_played
import com.pandulapeter.campfire.presentation.resources.backing_tab_played_choose
import com.pandulapeter.campfire.presentation.ui.components.menu.CampfireMenuItem
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenu
import com.pandulapeter.campfire.presentation.ui.stylePicker.StylePill

/**
 * Whether the song plays a tab at its place ([isPlayed]), in the header of its styles sheet: a [StylePill] naming it
 * ("Play in the song" or "Not played in the song") opening a dropdown of the two, the other one picked handed to
 * [onPicked]. A tab is played by default; left out, it is a demonstration its chip loops alone.
 */
@Composable
internal fun TabPlayedChoice(
    modifier: Modifier = Modifier,
    isPlayed: Boolean,
    onPicked: (isPlayed: Boolean) -> Unit,
) = OverflowMenu(
    modifier = modifier,
    button = { open ->
        StylePill(
            text = stringResource(if (isPlayed) Res.string.backing_tab_played else Res.string.backing_tab_not_played),
            onClickLabel = stringResource(Res.string.backing_tab_played_choose),
            onClick = open,
        )
    },
) { select ->
    listOf(true, false).forEach { played ->
        CampfireMenuItem(
            text = { Text(stringResource(if (played) Res.string.backing_tab_played else Res.string.backing_tab_not_played)) },
            onClick = { select { if (played != isPlayed) onPicked(played) } },
        )
    }
}
