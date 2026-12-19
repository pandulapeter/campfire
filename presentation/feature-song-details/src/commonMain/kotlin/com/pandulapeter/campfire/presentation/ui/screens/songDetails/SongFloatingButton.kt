/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp

/**
 * A small floating action button of the song's step and play controls, which, unlike Material's, can be disabled: a
 * control the song has run out of room for in its direction (the next one at the end, play once nothing is left to
 * play) stays where it is, greyed out, rather than leaving, so that reaching an end moves nothing on the screen. Only a
 * song that needs no such control at all goes without it (`FloatingControlVisibility`, around this).
 *
 * The disabled container is opaque, the disabled tint laid over the surface, since the shadow drawn around the button
 * would otherwise show through it. It draws no shadow of its own, and takes no focus: the keys that press it are heard by
 * the screen wherever the focus is, and a button that leaves takes the focus away with it.
 *
 * @param interactionSource Its press, for a button pressed from the room around it as well.
 */
@Composable
internal fun SongFloatingButton(
    modifier: Modifier = Modifier,
    isEnabled: Boolean,
    onClick: () -> Unit,
    shape: Shape = FloatingActionButtonDefaults.smallShape,
    size: Dp = STEP_BUTTON_SIZE,
    containerColor: Color = FloatingActionButtonDefaults.containerColor,
    contentColor: Color = contentColorFor(containerColor),
    interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val animatedContainerColor by animateColorAsState(
        if (isEnabled) containerColor else colorScheme.onSurface.copy(alpha = DISABLED_CONTAINER_ALPHA).compositeOver(colorScheme.surface),
    )
    val animatedContentColor by animateColorAsState(
        if (isEnabled) contentColor else colorScheme.onSurface.copy(alpha = DISABLED_CONTENT_ALPHA),
    )
    Surface(
        modifier = modifier
            .size(size)
            .focusProperties { canFocus = false }
            .semantics { role = Role.Button },
        onClick = onClick,
        enabled = isEnabled,
        shape = shape,
        color = animatedContainerColor,
        contentColor = animatedContentColor,
        interactionSource = interactionSource,
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

private const val DISABLED_CONTAINER_ALPHA = 0.12f

private const val DISABLED_CONTENT_ALPHA = 0.38f
