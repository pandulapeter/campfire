/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.groovePicker

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_actions
import com.pandulapeter.campfire.presentation.resources.delete_groove
import com.pandulapeter.campfire.presentation.resources.ic_delete
import com.pandulapeter.campfire.presentation.resources.ic_rename
import com.pandulapeter.campfire.presentation.resources.rename_groove
import com.pandulapeter.campfire.presentation.ui.components.menu.ActionsMenu
import com.pandulapeter.campfire.presentation.ui.components.menu.ActionsMenuItem
import org.jetbrains.compose.resources.painterResource

/**
 * The three-dot button at the end of a library groove's row of the picker's Yours tab, a click target of its own beside
 * the row's pick: Rename groove ([onRename]) and Delete groove ([onDelete]), each only saying which groove the picker then
 * asks about, since the row may be disposed under the question (a rename moving it, a sync adding a groove before it).
 */
@Composable
internal fun LibraryGrooveRowMenu(
    onRename: () -> Unit,
    onDelete: () -> Unit,
) = ActionsMenu(contentDescription = stringResource(Res.string.backing_actions)) {
    listOf(
        ActionsMenuItem(
            title = stringResource(Res.string.rename_groove),
            icon = painterResource(Res.drawable.ic_rename),
            isAlwaysInMenu = true,
            onClick = onRename,
        ),
        ActionsMenuItem(
            title = stringResource(Res.string.delete_groove),
            icon = painterResource(Res.drawable.ic_delete),
            isAlwaysInMenu = true,
            onClick = onDelete,
        ),
    )
}
