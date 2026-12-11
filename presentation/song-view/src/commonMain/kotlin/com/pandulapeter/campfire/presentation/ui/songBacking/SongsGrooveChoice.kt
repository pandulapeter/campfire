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

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_songs_groove_choose
import com.pandulapeter.campfire.presentation.resources.backing_songs_groove_choose_label
import com.pandulapeter.campfire.presentation.resources.ic_backing
import com.pandulapeter.campfire.presentation.ui.backing.SongGroove
import com.pandulapeter.campfire.presentation.ui.components.menu.CampfireMenuItem
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenu
import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import com.pandulapeter.campfire.presentation.ui.groovePicker.GroovePill
import org.jetbrains.compose.resources.painterResource

/**
 * Choose, a song on the automatic style's way of naming a groove of its own: a [GroovePill] opening a dropdown of the
 * grooves the song holds ([choices], by title: a built-in its sections name by id, by its name), the one picked handed
 * to [onPicked] by the name the file names it by. Song details' grooves sheet has it on the song's groove row, the
 * song editor's side panel under the automatic style's chip.
 */
@Composable
internal fun SongsGrooveChoice(
    modifier: Modifier = Modifier,
    choices: List<SongGroove>,
    isEnabled: Boolean,
    onPicked: (name: String) -> Unit,
) = OverflowMenu(
    modifier = modifier,
    button = { open ->
        GroovePill(
            text = stringResource(Res.string.backing_songs_groove_choose),
            onClickLabel = stringResource(Res.string.backing_songs_groove_choose_label),
            isEnabled = isEnabled,
            onClick = open,
        )
    },
) { select ->
    choices.forEach { groove ->
        CampfireMenuItem(
            text = { Text(text = groove.title, style = nameStyle(groove.title)) },
            leadingIcon = { Icon(modifier = Modifier.size(18.dp), painter = painterResource(Res.drawable.ic_backing), contentDescription = null) },
            onClick = { select { onPicked(groove.name) } },
        )
    }
}
