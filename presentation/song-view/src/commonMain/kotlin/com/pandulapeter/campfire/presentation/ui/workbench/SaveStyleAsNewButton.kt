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
import com.pandulapeter.campfire.presentation.resources.style_save_to_yours
import com.pandulapeter.campfire.presentation.resources.ic_library_add
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import org.jetbrains.compose.resources.painterResource

/**
 * Save to your styles… beside a song's style in the song editor (the style sheet's header, the side panel's title):
 * the style kept as a library style, the song untouched, which its label says: a new style would read as one of the song's. Its [shortcut] where the key reaches it, the side panel's,
 * none in a sheet, over which the app's root does not hear the key; sized as the icons beside it ([iconModifier]).
 */
@Composable
internal fun SaveStyleAsNewButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    shortcut: KeyShortcut? = null,
    iconModifier: Modifier = Modifier,
) = CampfireIconButton(
    modifier = modifier,
    icon = painterResource(Res.drawable.ic_library_add),
    label = stringResource(Res.string.style_save_to_yours),
    shortcut = shortcut,
    onClick = onClick,
    iconModifier = iconModifier,
)
