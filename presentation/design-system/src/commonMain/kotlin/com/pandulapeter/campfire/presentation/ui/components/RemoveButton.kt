/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_delete
import org.jetbrains.compose.resources.painterResource

/**
 * The one button that takes out what a sheet, a panel, or a row is about (a part, a chord, a groove, a link, a missing
 * picture): the trash icon alone, [label] its tooltip and content description. Drawn in the button's own content color,
 * not the error color, which the app keeps for a confirmation dialog's destructive answer; a removal behind this button is
 * either undoable or asked about first.
 */
@Composable
fun RemoveButton(
    modifier: Modifier = Modifier,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    iconModifier: Modifier = Modifier,
) = CampfireIconButton(
    modifier = modifier,
    icon = painterResource(Res.drawable.ic_delete),
    label = label,
    onClick = onClick,
    enabled = enabled,
    iconModifier = iconModifier,
)
