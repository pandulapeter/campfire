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

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_check
import org.jetbrains.compose.resources.painterResource

/**
 * One answer of a question asked as a list of cards big enough to be hit without aiming, each saying what it is for: an
 * instrument or a sharing format of a group of which one is picked ([Role.RadioButton]), or a feature of a list of which
 * any are kept ([Role.Checkbox]). The selection is said
 * three ways at once, the container, the border and the mark at the end, so that it reads in either theme, in every one
 * of the colors, and to somebody who cannot tell the container colors apart.
 *
 * @param detail A line under the [description] showing what the answer means in the case at hand (a song's own chords
 *   named that way), in the content color, since it is read as part of the answer.
 * @param picture What the answer looks like, on a panel of the screen's own background over the [title], so that words in it
 *   are not read on into the card's own; decoration only, as the [icon] is.
 * @param icon Drawn in the content color at the start, decoration only: the title says what the card is.
 */
@Composable
fun ChoiceCard(
    modifier: Modifier = Modifier,
    title: String,
    description: String? = null,
    detail: String? = null,
    picture: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    isSelected: Boolean,
    role: Role,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val containerColor by animateColorAsState(if (isSelected) colors.secondaryContainer else colors.surfaceContainerLow)
    val contentColor by animateColorAsState(if (isSelected) colors.onSecondaryContainer else colors.onSurface)
    val borderColor by animateColorAsState(if (isSelected) colors.primary else colors.outlineVariant)
    val borderWidth by animateDpAsState(if (isSelected) 2.dp else 1.dp)
    // Clipped before it is made clickable, so that the ripple stays inside the rounded card rather than filling the
    // rectangle around it.
    Surface(
        modifier = modifier.clip(MaterialTheme.shapes.large).then(
            // A checkbox says its state as a toggle, since the web reads one that is only selected as unchecked.
            if (role == Role.Checkbox) {
                Modifier.toggleable(value = isSelected, role = role, onValueChange = { onClick() })
            } else {
                Modifier.selectable(selected = isSelected, role = role, onClick = onClick)
            },
        ),
        shape = MaterialTheme.shapes.large,
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(borderWidth, borderColor),
    ) {
        Column {
            picture?.let { PicturePanel(modifier = Modifier.weight(1f), picture = it) }
            Row(
                modifier = Modifier.defaultMinSize(minHeight = if (picture == null) 56.dp else 0.dp).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                icon?.invoke()
                Column(modifier = Modifier.weight(1f)) {
                    WholeWordText(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    description?.let {
                        WholeWordText(
                            text = it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isSelected) contentColor else colors.onSurfaceVariant,
                        )
                    }
                    detail?.let {
                        Text(
                            modifier = Modifier.padding(top = 2.dp),
                            text = it,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
                SelectionMark(isSelected = isSelected)
            }
        }
    }
}

/**
 * The [picture] inset into the top of its card, in a border, since an unselected card is nearly the background's color. It takes the height a card is stretched by to match its neighbours, so
 * that the titles of a row of cards stay on one line.
 */
@Composable
private fun PicturePanel(
    modifier: Modifier = Modifier,
    picture: @Composable () -> Unit,
) = Surface(
    modifier = modifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp, end = 8.dp),
    shape = MaterialTheme.shapes.small,
    color = MaterialTheme.colorScheme.background,
    contentColor = MaterialTheme.colorScheme.onBackground,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
) {
    Box(
        modifier = Modifier.padding(8.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        picture()
    }
}

/** A disc that fills with a check as the card is picked, and is an empty ring while it is not. */
@Composable
private fun SelectionMark(
    isSelected: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val fillColor by animateColorAsState(if (isSelected) colors.primary else colors.primary.copy(alpha = 0f))
    val ringColor by animateColorAsState(if (isSelected) colors.primary else colors.outline)
    val checkAlpha by animateFloatAsState(if (isSelected) 1f else 0f)
    Surface(
        modifier = Modifier.size(24.dp),
        shape = CircleShape,
        color = fillColor,
        border = BorderStroke(2.dp, ringColor),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                modifier = Modifier.size(16.dp).alpha(checkAlpha),
                painter = painterResource(Res.drawable.ic_check),
                contentDescription = null,
                tint = colors.onPrimary,
            )
        }
    }
}
