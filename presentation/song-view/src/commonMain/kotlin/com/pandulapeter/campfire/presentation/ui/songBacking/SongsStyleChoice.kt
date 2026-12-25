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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_songs_style_choose
import com.pandulapeter.campfire.presentation.resources.backing_songs_style_choose_label
import com.pandulapeter.campfire.presentation.resources.ic_backing
import com.pandulapeter.campfire.presentation.ui.backing.SongStyle
import com.pandulapeter.campfire.presentation.ui.components.WholeWordText
import com.pandulapeter.campfire.presentation.ui.components.menu.CampfireMenuItem
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenu
import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import com.pandulapeter.campfire.presentation.ui.stylePicker.StylePill
import org.jetbrains.compose.resources.painterResource

/**
 * Choose, a song's way of naming another of its styles as its own: a [StylePill] opening a dropdown of the
 * styles the song holds ([choices], by title, the song's own left out: a built-in its sections name by id, by its name), the one picked handed
 * to [onPicked] by the name the file names it by. The song's styles sheet has it on the song's style row, the
 * song editor's side panel under the automatic style's chip.
 */
@Composable
internal fun SongsStyleChoice(
    modifier: Modifier = Modifier,
    choices: List<SongStyle>,
    isEnabled: Boolean,
    onPicked: (name: String) -> Unit,
) = OverflowMenu(
    modifier = modifier,
    button = { open ->
        StylePill(
            text = stringResource(Res.string.backing_songs_style_choose),
            onClickLabel = stringResource(Res.string.backing_songs_style_choose_label),
            isEnabled = isEnabled,
            onClick = open,
        )
    },
) { select ->
    choices.forEach { choice ->
        CampfireMenuItem(
            text = { WholeWordText(text = choice.title, style = nameStyle(choice.title)) },
            leadingIcon = { Icon(modifier = Modifier.size(18.dp), painter = painterResource(Res.drawable.ic_backing), contentDescription = null) },
            onClick = { select { onPicked(choice.name) } },
        )
    }
}
