/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.controls

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.pandulapeter.campfire.presentation.ui.components.shrinkToFit

/**
 * A choice made in a sheet, named by what is chosen now and opening the sheet that changes it: a tonal pill like the
 * steppers and the instrument pill, [PICKER_CHIP_HEIGHT] tall, its [text] in [style] and no chevron, as the instrument
 * pill has none: the filled pill naming a value is what says it is a choice. The text crossfades as it changes and the pill resizes with it, and a text too long for the row is cut short
 * rather than wrapped. [onClickLabel] is what a screen reader says a tap does. An [icon] before the text says what kind
 * of thing is chosen where the value alone would not (a style's name), and is not spoken.
 *
 * @param lengthOf What of [text] the pill is as long as, where it ends in a mark that comes and goes (a changed style's
 *   `*`): the mark hangs into the pill's end padding, so neither the pill nor anything after it moves.
 */
@Composable
fun PickerChip(
    modifier: Modifier = Modifier,
    text: String,
    onClickLabel: String,
    style: TextStyle = MaterialTheme.typography.titleSmall,
    isEnabled: Boolean = true,
    icon: Painter? = null,
    lengthOf: String = text,
    onClick: () -> Unit,
) = Surface(
    // Dimmed the way the list items of Settings are while their section is switched off.
    modifier = modifier.height(PICKER_CHIP_HEIGHT).alpha(if (isEnabled) 1f else 0.5f),
    shape = CircleShape,
    color = MaterialTheme.colorScheme.surfaceContainerHighest,
) {
    Row(
        modifier = Modifier
            .clickable(enabled = isEnabled, onClickLabel = onClickLabel, role = Role.Button, onClick = onClick)
            .animateContentSize(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec())
            .padding(horizontal = PICKER_CHIP_HORIZONTAL_PADDING),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                modifier = Modifier.padding(end = 8.dp).size(PICKER_CHIP_ICON_SIZE),
                painter = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
        val fadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
        val measurer = rememberTextMeasurer()
        AnimatedContent(
            modifier = Modifier.weight(1f, fill = false),
            targetState = text to lengthOf,
            // Unclipped, as a mark hanging past the text's length would be cut off until the crossfade is over.
            transitionSpec = { fadeIn(fadeSpec) togetherWith fadeOut(fadeSpec) using SizeTransform(clip = false) },
        ) { (shownText, shownLengthOf) ->
            val hanging = remember(shownText, shownLengthOf, style, measurer) {
                if (shownText == shownLengthOf) 0 else measurer.lengthOf(shownText, style) - measurer.lengthOf(shownLengthOf, style)
            }
            Text(
                modifier = Modifier.hangingBy(hanging),
                text = shownText,
                style = style,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                // A mark hanging past the name is placed by the name's full size.
                autoSize = if (hanging == 0) style.fontSize.shrinkToFit() else null,
            )
        }
    }
}

private fun TextMeasurer.lengthOf(text: String, style: TextStyle) = measure(text = text, style = style, softWrap = false, maxLines = 1).size.width

/** Laid out [length] pixels shorter than it is drawn, its end hanging into the chip's padding, never past it. */
private fun Modifier.hangingBy(length: Int) = if (length <= 0) this else layout { measurable, constraints ->
    val hanging = length.coerceAtMost(PICKER_CHIP_HORIZONTAL_PADDING.roundToPx())
    val placeable = measurable.measure(constraints.offset(horizontal = hanging).copy(minWidth = 0))
    layout(width = (placeable.width - hanging).coerceAtLeast(constraints.minWidth), height = placeable.height) { placeable.placeRelative(0, 0) }
}

/** How tall a [PickerChip] is, which the instrument pill among them takes too (the Preferences' Chords page). */
val PICKER_CHIP_HEIGHT = 40.dp

private val PICKER_CHIP_HORIZONTAL_PADDING = 16.dp

private val PICKER_CHIP_ICON_SIZE = 18.dp
