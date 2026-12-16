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

import com.pandulapeter.campfire.presentation.ui.components.animatePlacement
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_check
import org.jetbrains.compose.resources.painterResource

/**
 * A single choice between colors, offered as the colors themselves: a disc for each, the selected one ringed. Their
 * names are only in the semantics, since a label under every disc would say less than the disc does - except for the
 * ones whose point is not only the color they show, which carry an icon that says what they are.
 *
 * They wrap rather than scroll, because a row of colors that has to be scrolled hides some of the options behind a
 * gesture while there is no order along which one could be looked for.
 */
@Composable
fun <T> ColorChoice(
    modifier: Modifier = Modifier,
    options: List<ColorChoiceOption<T>>,
    shouldApplyPadding: Boolean = true,
    isEnabled: Boolean = true,
    selected: T?,
    onSelected: (T) -> Unit,
) = FlowRow(
    modifier = modifier
        .alpha(animateFloatAsState(targetValue = if (isEnabled) 1f else DISABLED_ALPHA).value)
        .fillMaxWidth()
        .padding(horizontal = if (shouldApplyPadding) COLOR_CHOICE_PADDING else 0.dp)
        .forgivingRounding(swatchCount = options.size),
    horizontalArrangement = Arrangement.spacedBy(SWATCH_GAP),
    verticalArrangement = Arrangement.spacedBy(SWATCH_GAP),
) {
    // Carried to their new places rather than jumping there, as a narrower window wraps them onto another line.
    val placement = Modifier.animatePlacement(MaterialTheme.motionScheme.defaultSpatialSpec())
    options.forEach { option ->
        ColorChoiceSwatch(
            modifier = placement,
            option = option,
            isEnabled = isEnabled,
            isSelected = option.value == selected,
            onClick = { onSelected(option.value) },
        )
    }
}

/**
 * Lets the swatches reach past the width by what rounding each of them to whole pixels can add: at a density that rounds
 * them up, a row given the exact width of its swatches ([colorChoiceWidth]) would otherwise wrap its last one. An
 * unbounded width, which a menu's intrinsic measurement passes, has nothing to reach past, and adding to it would overflow.
 */
private fun Modifier.forgivingRounding(swatchCount: Int) = layout { measurable, constraints ->
    if (!constraints.hasBoundedWidth) {
        val placeable = measurable.measure(constraints)
        return@layout layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
    }
    val width = constraints.maxWidth
    val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = width + swatchCount))
    layout(width, placeable.height) { placeable.placeRelative(0, 0) }
}

/**
 * One disc of a [ColorChoice], inside the ring that marks it as the selected one.
 *
 * The ring is what says "this is the one in use", and the check inside only seconds it: with an icon on some of the
 * discs, a mark in the middle is first read as *what this color is* rather than as a selection, so the selection has
 * to be somewhere an icon can never be. It is drawn in the option's own color, matching the disc it surrounds.
 *
 * Its own composable rather than part of the loop above because the row it sits in is a `FlowRow`, and the
 * `AnimatedVisibility` of the check would resolve to the `RowScope` overload inside it.
 */
@Composable
private fun <T> ColorChoiceSwatch(
    modifier: Modifier = Modifier,
    option: ColorChoiceOption<T>,
    isEnabled: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    // Faded in and out rather than grown, and always laid out, so that the discs never move as the selection does.
    // The fade is read while drawing, so that it redraws the ring rather than recomposing the swatch on every frame.
    // The stroke is inset by half its width, which is where a border puts it.
    val ringAlpha = animateFloatAsState(targetValue = if (isSelected) 1f else 0f)
    Box(
        modifier = modifier
            .size(SWATCH_SIZE + (SWATCH_RING_GAP + SWATCH_RING_WIDTH) * 2)
            .drawWithCache {
                val strokeWidth = SWATCH_RING_WIDTH.toPx()
                val brush = Brush.linearGradient(listOf(option.color, option.secondColor))
                onDrawBehind {
                    val alpha = ringAlpha.value
                    if (alpha > 0f) {
                        drawCircle(
                            brush = brush,
                            radius = (size.minDimension - strokeWidth) / 2f,
                            style = Stroke(width = strokeWidth),
                            alpha = alpha,
                        )
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.size(SWATCH_SIZE).semantics { contentDescription = option.label },
            selected = isSelected,
            onClick = onClick,
            enabled = isEnabled,
            shape = CircleShape,
            color = option.color,
            contentColor = option.contentColor,
        ) {
            Box(
                modifier = if (option.secondColor == option.color) {
                    Modifier
                } else {
                    Modifier.fillMaxSize().background(Brush.linearGradient(listOf(option.color, option.secondColor)))
                },
                contentAlignment = Alignment.Center,
            ) {
                AnimatedVisibility(
                    visible = isSelected,
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut(),
                ) {
                    Icon(
                        painter = painterResource(Res.drawable.ic_check),
                        contentDescription = null,
                    )
                }
                // The icon steps aside for the check rather than sharing the disc with it: a disc this size has room
                // for one mark, and the ring outside is already saying that this is the selected one.
                option.icon?.let { icon ->
                    AnimatedVisibility(
                        visible = !isSelected,
                        enter = fadeIn() + scaleIn(),
                        exit = fadeOut() + scaleOut(),
                    ) {
                        Icon(
                            painter = icon,
                            contentDescription = null,
                        )
                    }
                }
            }
        }
    }
}

/**
 * What one disc of a [ColorChoice] stands for and is drawn in.
 *
 * @param color What the disc is filled with, and [contentColor] what the check on it is drawn in - the two roles of
 *   the same palette, so that the check stays legible on every color.
 * @param secondColor Where it differs from [color], the disc and its ring run from one to the other along their
 *   diagonal, the way the app icon's gradient does: the palette drawn in two colors is shown as both.
 * @param label What this color is called, which is only ever read out rather than shown.
 * @param icon Drawn on the disc while the option is not selected, for an option whose color is not the whole story.
 *   Null for the colors that are only themselves, which is most of them.
 */
data class ColorChoiceOption<T>(
    val value: T,
    val color: Color,
    val secondColor: Color = color,
    val contentColor: Color,
    val label: String,
    val icon: Painter? = null,
)

/**
 * How wide a [ColorChoice] of [count] options is with its padding applied, when they are all in one row: what a
 * container has to leave it so that it does not wrap.
 */
fun colorChoiceWidth(count: Int): Dp =
    (SWATCH_SIZE + (SWATCH_RING_GAP + SWATCH_RING_WIDTH) * 2) * count + SWATCH_GAP * (count - 1) + COLOR_CHOICE_PADDING * 2

/** Large enough to be the whole touch target, so the discs need no padding of their own to be tappable. */
private val SWATCH_SIZE = 48.dp

private val SWATCH_RING_WIDTH = 2.dp

/** The clear space between a disc and its ring, without which the ring would read as a rim of the disc itself. */
private val SWATCH_RING_GAP = 2.dp

private val SWATCH_GAP = 8.dp

private val COLOR_CHOICE_PADDING = 16.dp

private const val DISABLED_ALPHA = 0.38f
