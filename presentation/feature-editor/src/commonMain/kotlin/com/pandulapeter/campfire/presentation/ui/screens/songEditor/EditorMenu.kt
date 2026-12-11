/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_find_replace
import com.pandulapeter.campfire.presentation.resources.ic_info
import com.pandulapeter.campfire.presentation.resources.ic_refresh
import com.pandulapeter.campfire.presentation.resources.ic_open_in_new
import com.pandulapeter.campfire.presentation.resources.ic_prettify
import com.pandulapeter.campfire.presentation.resources.ic_search
import com.pandulapeter.campfire.presentation.resources.ic_tune
import com.pandulapeter.campfire.presentation.resources.settings_preferences
import com.pandulapeter.campfire.presentation.resources.song_details_song_info
import com.pandulapeter.campfire.presentation.resources.song_editor_find
import com.pandulapeter.campfire.presentation.resources.song_editor_find_and_replace
import com.pandulapeter.campfire.presentation.resources.song_editor_prettify
import com.pandulapeter.campfire.presentation.resources.song_editor_revert
import com.pandulapeter.campfire.presentation.resources.song_editor_chordpro_reference
import com.pandulapeter.campfire.presentation.ui.components.menu.ActionsMenu
import com.pandulapeter.campfire.presentation.ui.components.menu.ActionsMenuItem
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import org.jetbrains.compose.resources.painterResource

/**
 * The actions of the editor that are neither writing the file nor undoing a keystroke, behind the same overflow button
 * the song details screen uses: first Find and Find and replace, the two that come out of the menu as buttons of their
 * own where the bar has the room for them (as wide as the caller lets the menu be, see [editorMenuMaxWidth]), then the
 * About the song sheet over the text being typed — in every pane, so that the song's details are a tap away also while
 * the preview's card that edits them is out of sight — then prettifying, the ChordPro reference, the one place that
 * explains every directive the Shortcuts write (a `{define}` above all, which is not something to guess the shape of),
 * the Preferences where the backing tracks are on ([onOpenPreferences], opened on the Backing page: its count-in and
 * mixer are what the Visual pane and the Preview play by), and the revert. Those stay in the menu however much room the
 * bar has ([ActionsMenuItem.isAlwaysInMenu]), since throwing away everything typed since the last save is not something to end
 * up in by mistapping the button next to Save.
 */
@Composable
internal fun EditorMenu(
    modifier: Modifier = Modifier,
    onFind: () -> Unit,
    onFindAndReplace: () -> Unit,
    onOpenSongInfo: () -> Unit,
    canPrettify: () -> Boolean,
    onPrettify: () -> Unit,
    canRevert: Boolean,
    onRevert: () -> Unit,
    onOpenChordProReference: () -> Unit,
    onOpenPreferences: (() -> Unit)?,
) = ActionsMenu(
    modifier = modifier,
    // Save always stands before it.
    isAfterButton = true,
    items = listOfNotNull(
        ActionsMenuItem(
            title = stringResource(Res.string.song_editor_find),
            icon = painterResource(Res.drawable.ic_search),
            shortcut = KeyShortcut.FIND,
            onClick = onFind,
        ),
        ActionsMenuItem(
            title = stringResource(Res.string.song_editor_find_and_replace),
            icon = painterResource(Res.drawable.ic_find_replace),
            shortcut = KeyShortcut.REPLACE,
            onClick = onFindAndReplace,
        ),
        ActionsMenuItem(
            title = stringResource(Res.string.song_details_song_info),
            icon = painterResource(Res.drawable.ic_info),
            isAlwaysInMenu = true,
            onClick = onOpenSongInfo,
        ),
        ActionsMenuItem(
            title = stringResource(Res.string.song_editor_prettify),
            icon = painterResource(Res.drawable.ic_prettify),
            isEnabledInMenu = canPrettify,
            isAlwaysInMenu = true,
            onClick = onPrettify,
        ),
        ActionsMenuItem(
            title = stringResource(Res.string.song_editor_chordpro_reference),
            icon = painterResource(Res.drawable.ic_open_in_new),
            isAlwaysInMenu = true,
            onClick = onOpenChordProReference,
        ),
        onOpenPreferences?.let {
            ActionsMenuItem(
                title = stringResource(Res.string.settings_preferences),
                icon = painterResource(Res.drawable.ic_tune),
                isAlwaysInMenu = true,
                onClick = it,
            )
        },
        ActionsMenuItem(
            title = stringResource(Res.string.song_editor_revert),
            icon = painterResource(Res.drawable.ic_refresh),
            isEnabled = canRevert,
            isAlwaysInMenu = true,
            onClick = onRevert,
        ),
    ),
)
