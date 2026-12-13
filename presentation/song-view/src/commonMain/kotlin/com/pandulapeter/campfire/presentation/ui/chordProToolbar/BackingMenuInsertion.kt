/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProToolbar

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing
import com.pandulapeter.campfire.presentation.resources.backing_add_track
import com.pandulapeter.campfire.presentation.resources.backing_grids_style
import com.pandulapeter.campfire.presentation.resources.backing_style
import com.pandulapeter.campfire.presentation.resources.backing_toggle_hidden
import com.pandulapeter.campfire.presentation.resources.backing_new_style
import com.pandulapeter.campfire.presentation.resources.backing_sung_over_title

/**
 * The first row's Backing menu, after Grid: the song's style, a new style, a track, what the lyric section at the caret is
 * sung over, and the style and the hiding of the grid at the caret ([BackingMenuActions]), in the order a backing is
 * built up.
 */
@Composable
internal fun backingMenuInsertion(actions: BackingMenuActions) = EditorInsertion.menu(
    label = stringResource(Res.string.backing),
    choices = listOf(
        EditorInsertion.action(stringResource(Res.string.backing_style), action = actions.onStyle),
        EditorInsertion.action(stringResource(Res.string.backing_new_style), action = actions.onNewStyle),
        EditorInsertion.action(stringResource(Res.string.backing_add_track), action = actions.onAddTrack),
        EditorInsertion.action(stringResource(Res.string.backing_sung_over_title), action = actions.onSungOver),
        EditorInsertion.action(stringResource(Res.string.backing_grids_style), action = actions.onGridsStyle),
        EditorInsertion.action(stringResource(Res.string.backing_toggle_hidden), action = actions.onHidden),
    ),
)
