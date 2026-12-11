/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_edit
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import org.jetbrains.compose.resources.painterResource

/**
 * The small pencil right after a name that edits what it names (a part's head on the song editor's Visual pane, the
 * groove in its side panel), read and shown on hover as [label]: an icon button's compact ripple around a small icon, so
 * that it reads as belonging to the name rather than as a toolbar's button, in a full touch target whatever the window's
 * minimum, since it is often the only button its name has.
 */
@Composable
internal fun EditPencil(
    modifier: Modifier = Modifier,
    label: String,
    onClick: () -> Unit,
) = CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides EDIT_PENCIL_TOUCH_TARGET) {
    CampfireIconButton(
        modifier = modifier,
        icon = painterResource(Res.drawable.ic_edit),
        label = label,
        onClick = onClick,
        iconModifier = Modifier.size(EDIT_PENCIL_ICON_SIZE),
    )
}

private val EDIT_PENCIL_ICON_SIZE = 18.dp

private val EDIT_PENCIL_TOUCH_TARGET = 48.dp

/** How far an [EditPencil]'s touch target reaches past its icon on either side. */
internal val EDIT_PENCIL_MARGIN = (EDIT_PENCIL_TOUCH_TARGET - EDIT_PENCIL_ICON_SIZE) / 2
