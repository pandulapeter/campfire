/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_actions
import com.pandulapeter.campfire.presentation.resources.backing_new_groove
import com.pandulapeter.campfire.presentation.resources.backing_save_as_new
import com.pandulapeter.campfire.presentation.resources.backing_save_as_song
import com.pandulapeter.campfire.presentation.resources.backing_start_over
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.ic_duplicate
import com.pandulapeter.campfire.presentation.resources.ic_find_replace
import com.pandulapeter.campfire.presentation.resources.ic_keyboard
import com.pandulapeter.campfire.presentation.resources.ic_refresh
import com.pandulapeter.campfire.presentation.resources.ic_save
import com.pandulapeter.campfire.presentation.resources.ic_search
import com.pandulapeter.campfire.presentation.resources.ic_songs
import com.pandulapeter.campfire.presentation.resources.ic_tune
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.settings_preferences
import com.pandulapeter.campfire.presentation.resources.song_editor_find
import com.pandulapeter.campfire.presentation.resources.song_editor_find_and_replace
import com.pandulapeter.campfire.presentation.resources.song_editor_hide_shortcuts
import com.pandulapeter.campfire.presentation.resources.song_editor_show_shortcuts
import com.pandulapeter.campfire.presentation.ui.components.menu.ActionsMenu
import com.pandulapeter.campfire.presentation.ui.components.menu.ActionsMenuItem
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import org.jetbrains.compose.resources.painterResource

/**
 * The transport pill's last button, a three-dot menu now that it holds more than the Preferences: Save (Ctrl / Cmd + S),
 * only where the groove has a library file to write over and pressable while it differs from it ([isSaveEnabled]), Save
 * as new… (Ctrl / Cmd + Shift + S), Save as
 * song…, New groove (a blank groove in place of the draft's, the rest of the draft kept, one undo step), Start over (the
 * whole starting draft, one undo step), and the Preferences, opened on the Backing page. Every entry stays in the menu:
 * the pill has no room for more buttons. The editor's Visual pane has no Save, Save as song…, New groove, or Start over
 * (each left null): its Save and its Revert are the editor's; its Save as new… keeps the song's style as a library
 * groove; its style row's Starting point picker and From scratch make grooves there, never in place of one the song holds.
 *
 * While the Backing screen shows Text ([textEditing] given) the menu starts with the song editor's Find and Find and
 * replace, and with what the editor's chevron does, showing or hiding the Shortcuts rows: the pinned row has no room for
 * a chevron beside the Visual / Text choice.
 */
@Composable
fun BackingMenu(
    modifier: Modifier = Modifier,
    onSave: (() -> Unit)?,
    isSaveEnabled: Boolean,
    onSaveAsNew: (() -> Unit)?,
    onSaveAsSong: (() -> Unit)?,
    onNewGroove: (() -> Unit)?,
    onStartOver: (() -> Unit)?,
    onPreferencesClicked: () -> Unit,
    textEditing: BackingTextEditing? = null,
) = ActionsMenu(
    modifier = modifier,
    contentDescription = stringResource(Res.string.backing_actions),
    isAfterButton = true,
    isOnPill = true,
) {
    textEntriesOf(textEditing) + listOfNotNull(
        onSave?.let {
            ActionsMenuItem(
                title = stringResource(Res.string.save),
                icon = painterResource(Res.drawable.ic_save),
                isEnabled = isSaveEnabled,
                shortcut = KeyShortcut.SAVE,
                isAlwaysInMenu = true,
                onClick = it,
            )
        },
        onSaveAsNew?.let {
            ActionsMenuItem(
                title = stringResource(Res.string.backing_save_as_new),
                icon = painterResource(Res.drawable.ic_duplicate),
                shortcut = KeyShortcut.SAVE_AS_NEW,
                isAlwaysInMenu = true,
                onClick = it,
            )
        },
        onSaveAsSong?.let {
            ActionsMenuItem(
                title = stringResource(Res.string.backing_save_as_song),
                icon = painterResource(Res.drawable.ic_songs),
                isAlwaysInMenu = true,
                onClick = it,
            )
        },
        onNewGroove?.let {
            ActionsMenuItem(
                title = stringResource(Res.string.backing_new_groove),
                icon = painterResource(Res.drawable.ic_add),
                isAlwaysInMenu = true,
                onClick = it,
            )
        },
        onStartOver?.let {
            ActionsMenuItem(
                title = stringResource(Res.string.backing_start_over),
                icon = painterResource(Res.drawable.ic_refresh),
                isAlwaysInMenu = true,
                onClick = it,
            )
        },
        ActionsMenuItem(
            title = stringResource(Res.string.settings_preferences),
            icon = painterResource(Res.drawable.ic_tune),
            isAlwaysInMenu = true,
            onClick = onPreferencesClicked,
        ),
    )
}

/** The Text side's entries: the editor's Find and Find and replace, and the fold of the Shortcuts rows; none on Visual. */
@Composable
private fun textEntriesOf(textEditing: BackingTextEditing?) = if (textEditing == null) emptyList() else listOf(
    ActionsMenuItem(
        title = stringResource(Res.string.song_editor_find),
        icon = painterResource(Res.drawable.ic_search),
        shortcut = KeyShortcut.FIND,
        isAlwaysInMenu = true,
        onClick = textEditing::find,
    ),
    ActionsMenuItem(
        title = stringResource(Res.string.song_editor_find_and_replace),
        icon = painterResource(Res.drawable.ic_find_replace),
        shortcut = KeyShortcut.REPLACE,
        isAlwaysInMenu = true,
        onClick = textEditing::findAndReplace,
    ),
    ActionsMenuItem(
        title = stringResource(if (textEditing.areShortcutsShown) Res.string.song_editor_hide_shortcuts else Res.string.song_editor_show_shortcuts),
        icon = painterResource(Res.drawable.ic_keyboard),
        isAlwaysInMenu = true,
        // One entry whichever way it reads, so that the menu does not take it for another as the rows fold.
        key = "shortcuts",
        onClick = textEditing::toggleShortcuts,
    ),
)
