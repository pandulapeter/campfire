/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_move_down
import com.pandulapeter.campfire.presentation.resources.ic_move_up
import com.pandulapeter.campfire.presentation.resources.setlists_move_down
import com.pandulapeter.campfire.presentation.resources.setlists_move_up
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import org.jetbrains.compose.resources.painterResource

/** Move up or Move down on the Visual pane, the arrow alone in the pills' tone, named by its tooltip, with its keys where it has them ([shortcut]). */
@Composable
internal fun LineMoveButton(
    modifier: Modifier,
    isUp: Boolean,
    isEnabled: Boolean,
    shortcut: KeyShortcut?,
    onClick: () -> Unit,
) = CampfireIconButton(
    modifier = modifier,
    icon = painterResource(if (isUp) Res.drawable.ic_move_up else Res.drawable.ic_move_down),
    label = stringResource(if (isUp) Res.string.setlists_move_up else Res.string.setlists_move_down),
    onClick = onClick,
    enabled = isEnabled,
    shortcut = shortcut,
    colors = IconButtonDefaults.filledTonalIconButtonColors(),
)
