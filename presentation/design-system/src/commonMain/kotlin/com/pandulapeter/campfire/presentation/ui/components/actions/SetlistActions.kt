/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.actions

import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.presentation.resources.followed_save_copy
import com.pandulapeter.campfire.presentation.resources.followed_unfollow
import com.pandulapeter.campfire.presentation.resources.ic_save
import com.pandulapeter.campfire.presentation.ui.components.menu.rememberOverflowMenuState
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenuState
import com.pandulapeter.campfire.presentation.resources.ic_widgets
import com.pandulapeter.campfire.presentation.resources.setlists_add_to_home_screen
import com.pandulapeter.campfire.presentation.ui.components.menu.ActionsMenu
import com.pandulapeter.campfire.presentation.ui.components.menu.ActionsMenuItem
import com.pandulapeter.campfire.presentation.ui.components.list.SectionHeader
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_archive
import com.pandulapeter.campfire.presentation.resources.ic_delete
import com.pandulapeter.campfire.presentation.resources.ic_duplicate
import com.pandulapeter.campfire.presentation.resources.ic_edit
import com.pandulapeter.campfire.presentation.resources.ic_reorder_songs
import com.pandulapeter.campfire.presentation.resources.ic_reorder_songs_done
import com.pandulapeter.campfire.presentation.resources.setlists_choose_songs
import com.pandulapeter.campfire.presentation.resources.setlists_done_reordering
import com.pandulapeter.campfire.presentation.resources.setlists_reorder
import com.pandulapeter.campfire.presentation.resources.share_or_export
import com.pandulapeter.campfire.presentation.resources.ic_export
import com.pandulapeter.campfire.presentation.resources.ic_songs
import com.pandulapeter.campfire.presentation.resources.ic_unarchive
import com.pandulapeter.campfire.presentation.resources.setlists_actions
import com.pandulapeter.campfire.presentation.resources.setlists_archive
import com.pandulapeter.campfire.presentation.resources.setlists_delete_setlist
import com.pandulapeter.campfire.presentation.resources.setlists_duplicate_setlist
import com.pandulapeter.campfire.presentation.resources.setlists_edit_details
import com.pandulapeter.campfire.presentation.resources.setlists_unarchive
import com.pandulapeter.campfire.presentation.ui.platform.LocalSetlistWidgetPinner
import org.jetbrains.compose.resources.painterResource

/**
 * Everything that can be done to one setlist, at the end of its [SectionHeader]. Song assignments appear as a
 * button when the header has room, otherwise they stay in the overflow menu. Reordering stays in the menu and
 * becomes "Done reordering" while active. Editing, duplicating, archiving, exporting, adding a widget of it to the home
 * screen (where the platform can ask, [LocalSetlistWidgetPinner]), and deleting stay there too. A followed setlist has
 * [followedSetlistItems] instead.
 *
 * The whole of it is absent in performance mode, which the header decides: it is every way of changing a setlist in
 * one place, so there is nothing here to keep.
 *
 * @param modifier Put on the whole row of buttons, whose largest width is the room the actions may take.
 * @param buttonModifier Put on every button.
 * @param state Whether the menu is open, hoisted by a header that opens it from a right click anywhere on it as well.
 * @param isDecorative Draws the icons alone, for the header's copy that is being pushed away.
 * @param onReorder Toggles reordering mode when this setlist has enough songs to reorder.
 * @param isExportShortcut Whether Ctrl / Cmd + S shares or exports this setlist, the one the screen is about, which its
 *   Share or export entry then names.
 */
@Composable
fun SetlistActions(
    modifier: Modifier = Modifier,
    buttonModifier: Modifier = Modifier,
    actions: SetlistActionHandler,
    setlist: Setlist,
    state: OverflowMenuState = rememberOverflowMenuState(),
    isDecorative: Boolean = false,
    onReorder: (() -> Unit)? = null,
    isReordering: Boolean = false,
    isExportShortcut: Boolean = false,
) {
    val widgetPinner = LocalSetlistWidgetPinner.current
    val exportItem = ActionsMenuItem(
        title = stringResource(Res.string.share_or_export),
        icon = painterResource(Res.drawable.ic_export),
        isAlwaysInMenu = true,
        shortcut = KeyShortcut.SAVE.takeIf { isExportShortcut },
        onClick = { actions.export(setlist) },
    )
    ActionsMenu(
        modifier = modifier,
        buttonModifier = buttonModifier,
        state = state,
        contentDescription = stringResource(Res.string.setlists_actions),
        // Only ever on a section header's pill.
        isOnPill = true,
        isDecorative = isDecorative,
        items = if (FollowedName.isFollowed(setlist.fileName)) {
            followedSetlistItems(actions = actions, setlist = setlist, exportItem = exportItem)
        } else {
            listOfNotNull(
                ActionsMenuItem(
                    title = stringResource(Res.string.setlists_edit_details),
                    isVisible = !setlist.isArchived,
                    icon = painterResource(Res.drawable.ic_edit),
                    isAlwaysInMenu = true,
                    onClick = { actions.edit(setlist) },
                ),
                ActionsMenuItem(
                    title = stringResource(Res.string.setlists_choose_songs),
                    isVisible = !setlist.isArchived,
                    icon = painterResource(Res.drawable.ic_songs),
                    onClick = { actions.chooseSongs(setlist) },
                ),
                onReorder?.let {
                    ActionsMenuItem(
                        title = stringResource(if (isReordering) Res.string.setlists_done_reordering else Res.string.setlists_reorder),
                        icon = painterResource(if (isReordering) Res.drawable.ic_reorder_songs_done else Res.drawable.ic_reorder_songs),
                        key = "reorder_songs",
                        isAlwaysInMenu = true,
                        isVisible = !setlist.isArchived,
                        animateIconChange = true,
                        onClick = it,
                    )
                },
                ActionsMenuItem(
                    title = stringResource(Res.string.setlists_duplicate_setlist),
                    icon = painterResource(Res.drawable.ic_duplicate),
                    isAlwaysInMenu = true,
                    onClick = { actions.duplicate(setlist) },
                ),
                ActionsMenuItem(
                    title = if (setlist.isArchived) stringResource(Res.string.setlists_unarchive) else stringResource(Res.string.setlists_archive),
                    icon = painterResource(if (setlist.isArchived) Res.drawable.ic_unarchive else Res.drawable.ic_archive),
                    isAlwaysInMenu = true,
                    onClick = { actions.setArchived(setlist = setlist, isArchived = !setlist.isArchived) },
                ),
                exportItem,
                widgetPinner?.let { pinner ->
                    ActionsMenuItem(
                        title = stringResource(Res.string.setlists_add_to_home_screen),
                        icon = painterResource(Res.drawable.ic_widgets),
                        isAlwaysInMenu = true,
                        onClick = { pinner.pin(setlist.fileName) },
                    )
                },
                ActionsMenuItem(
                    title = stringResource(Res.string.setlists_delete_setlist),
                    icon = painterResource(Res.drawable.ic_delete),
                    isAlwaysInMenu = true,
                    onClick = { actions.delete(setlist) },
                ),
            )
        },
    )
}

/** What can be done to a setlist that is its sender's to change: a copy of it kept, the sender's link passed on, or it let go. */
@Composable
private fun followedSetlistItems(
    actions: SetlistActionHandler,
    setlist: Setlist,
    exportItem: ActionsMenuItem,
) = listOf(
    ActionsMenuItem(
        title = stringResource(Res.string.followed_save_copy),
        icon = painterResource(Res.drawable.ic_save),
        isAlwaysInMenu = true,
        onClick = { actions.saveCopy(setlist) },
    ),
    exportItem,
    ActionsMenuItem(
        title = stringResource(Res.string.followed_unfollow),
        icon = painterResource(Res.drawable.ic_delete),
        isAlwaysInMenu = true,
        onClick = { actions.unfollow(setlist) },
    ),
)
