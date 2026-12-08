/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_reorder_sections
import com.pandulapeter.campfire.presentation.resources.backing_section_pass
import com.pandulapeter.campfire.presentation.resources.backing_section_passes
import com.pandulapeter.campfire.presentation.resources.backing_section_times
import com.pandulapeter.campfire.presentation.resources.ic_edit
import com.pandulapeter.campfire.presentation.ui.components.DragHandle
import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import org.jetbrains.compose.resources.painterResource

/** A section, head and bars, lifted off the lane while it is dragged, as a setlist's row is. */
@Composable
internal fun DraggedSection(
    isDragging: Boolean,
    content: @Composable () -> Unit,
) {
    val elevation by animateDpAsState(if (isDragging) 8.dp else 0.dp)
    val color by animateColorAsState(
        if (isDragging) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0f),
        MaterialTheme.motionScheme.defaultEffectsSpec(),
    )
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = color,
        shadowElevation = elevation,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) { content() }
    }
}

/**
 * A section's name over its bars, the name opening its sheet: the times it plays beside it where it plays more than
 * once (the pass heard, while it plays), and a pencil saying it can be changed; at the row's end the handle it is dragged
 * by while there is another section. Lit while one of its bars is heard.
 */
@Composable
internal fun SectionHead(
    modifier: Modifier,
    handleModifier: Modifier,
    title: String,
    passes: Int?,
    litPass: Int?,
    isLit: Boolean,
    isReorderable: Boolean,
    onClick: () -> Unit,
) = Row(
    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    // The handle leads the head, as a setlist row's does at its edge, and its width comes and goes with it so the name
    // slides over rather than jumping when the last but one section is removed.
    AnimatedVisibility(
        visible = isReorderable,
        enter = fadeIn() + expandHorizontally(),
        exit = fadeOut() + shrinkHorizontally(),
    ) {
        DragHandle(modifier = handleModifier, contentDescription = stringResource(Res.string.backing_reorder_sections))
    }
    SectionName(
        modifier = modifier.weight(1f, fill = false),
        title = title,
        passes = passes,
        litPass = litPass,
        isLit = isLit,
        onClick = onClick,
    )
}

@Composable
private fun SectionName(
    modifier: Modifier,
    title: String,
    passes: Int?,
    litPass: Int?,
    isLit: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val color by animateColorAsState(if (isLit) colors.primary else colors.onSurface, MaterialTheme.motionScheme.defaultEffectsSpec())
    val timesPlayed = stringResource(Res.string.backing_section_times)
    Row(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = SECTION_HEAD_HEIGHT)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            modifier = Modifier.semantics { heading() },
            text = title,
            style = nameStyle(title, MaterialTheme.typography.titleSmall),
            color = color,
        )
        if (passes != null && passes > 1) {
            Text(
                modifier = Modifier.semantics {
                    contentDescription = timesPlayed
                    stateDescription = passes.toString()
                },
                text = if (litPass != null) {
                    stringResource(Res.string.backing_section_pass, litPass, passes)
                } else {
                    stringResource(Res.string.backing_section_passes, passes)
                },
                style = MaterialTheme.typography.labelLarge,
                color = color,
            )
        }
        Icon(
            modifier = Modifier.size(18.dp),
            painter = painterResource(Res.drawable.ic_edit),
            contentDescription = null,
            tint = colors.onSurfaceVariant,
        )
    }
}

private val SECTION_HEAD_HEIGHT = 48.dp
