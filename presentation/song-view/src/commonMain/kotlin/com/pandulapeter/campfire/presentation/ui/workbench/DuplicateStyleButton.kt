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
import com.pandulapeter.campfire.presentation.resources.duplicate_style
import com.pandulapeter.campfire.presentation.resources.ic_duplicate
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import org.jetbrains.compose.resources.painterResource

/**
 * Duplicate style beside a song's style in the song editor (the style sheet's header, the side panel's title): a copy
 * of it made in the song, as Duplicate song and Duplicate setlist make one beside the original, under their icon; Save
 * to your styles beside it, which copies into the library instead, has an icon of its own. Sized as the icons beside it
 * ([iconModifier]).
 */
@Composable
internal fun DuplicateStyleButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    iconModifier: Modifier = Modifier,
) = CampfireIconButton(
    modifier = modifier,
    icon = painterResource(Res.drawable.ic_duplicate),
    label = stringResource(Res.string.duplicate_style),
    onClick = onClick,
    iconModifier = iconModifier,
)
