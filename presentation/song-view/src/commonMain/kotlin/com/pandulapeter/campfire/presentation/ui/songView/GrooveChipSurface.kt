/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** How a [GrooveChipSurface] is drawn. */
internal enum class GrooveChipLook {

    /** Filled: a part's own groove, or one of the song's grooves listed. */
    OWN,

    /** Outlined: the song's groove a part plays, having none of its own, or an action at the end of a row of grooves. */
    SONGS,

    /** Filled in the theme's accent: the groove picked in a row of choices. */
    SELECTED,
}

/**
 * The round chip a groove is named in ([GrooveNameChip]), or an action beside a row of them, a button ([isSelected] null)
 * or one of a row of choices, holding its [content] in a row.
 */
@Composable
internal fun GrooveChipSurface(
    modifier: Modifier = Modifier,
    look: GrooveChipLook,
    description: String,
    clickLabel: String?,
    isSelected: Boolean?,
    onClick: () -> Unit,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val press = if (isSelected == null) {
        Modifier.clickable(onClickLabel = clickLabel, role = Role.Button, onClick = onClick)
    } else {
        Modifier.selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
    }
    // A pick moves the fill from one chip to the other rather than switching it.
    val containerColor by animateColorAsState(
        when (look) {
            GrooveChipLook.OWN -> colors.surfaceContainerHighest
            GrooveChipLook.SONGS -> Color.Transparent
            GrooveChipLook.SELECTED -> colors.secondaryContainer
        },
        MaterialTheme.motionScheme.defaultEffectsSpec(),
    )
    val contentColor by animateColorAsState(
        when (look) {
            GrooveChipLook.OWN -> colors.onSurface
            GrooveChipLook.SONGS -> colors.onSurfaceVariant
            GrooveChipLook.SELECTED -> colors.onSecondaryContainer
        },
        MaterialTheme.motionScheme.defaultEffectsSpec(),
    )
    Surface(
        modifier = modifier
            .semantics { contentDescription = description }
            .clip(CircleShape)
            .then(press),
        shape = CircleShape,
        color = containerColor,
        border = if (look == GrooveChipLook.SONGS) BorderStroke(1.dp, colors.outlineVariant) else null,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = GROOVE_CHIP_HORIZONTAL_PADDING, vertical = BACKING_CHIP_VERTICAL_PADDING),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

private val GROOVE_CHIP_HORIZONTAL_PADDING = 12.dp
