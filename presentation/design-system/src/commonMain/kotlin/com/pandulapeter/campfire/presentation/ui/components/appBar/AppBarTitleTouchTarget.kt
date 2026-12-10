/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.appBar

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.pandulapeter.campfire.presentation.ui.components.list.PRESSED_HEADING_ALPHA

/**
 * A [CampfireTopAppBar]'s title as the touch target of what a tap on it does: opening the sheet of what the song is, on
 * the song details screen and in the editor alike.
 * It is the whole of the bar that nothing else takes: as wide as the room the bar leaves the title and as tall
 * as the bar, so that a tap anywhere on its empty part counts. The bar pads that room by [TITLE_TOUCH_HORIZONTAL_OUTSET]
 * at either end and centers the title in its height, and the target reaches out over both while reporting only the room
 * itself, so the bar lays out the back button, the title and the actions exactly as it would without it. The outset
 * stops where the touch targets of the back button and the actions begin: the bar places the title after the back
 * button, so a target reaching any further would take its presses from it.
 *
 * It draws no indication: a press lighting up most of the bar reads as the bar itself reacting rather than as a button,
 * and a highlight around the title alone would need room the bar does not leave it, starting 4dp after the back
 * button's target. The title is dimmed while it is held instead, the way a text button on iOS answers a press, which
 * needs no room around it at all; a pointer is shown the hand over it while a click does anything.
 *
 * @param isCompact Whether the bar is the compact one ([CampfireTopAppBar]'s `isCompact`), which leaves the title less
 *   height to reach over.
 */
@Composable
fun Modifier.appBarTitleTouchTarget(
    isEnabled: Boolean,
    onClickLabel: String,
    onClick: () -> Unit,
    isCompact: Boolean = false,
): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val alpha by animateFloatAsState(if (isPressed) PRESSED_HEADING_ALPHA else 1f)
    val verticalOutset = if (isCompact) TITLE_TOUCH_COMPACT_VERTICAL_OUTSET else TITLE_TOUCH_VERTICAL_OUTSET
    return layout { measurable, constraints ->
        val horizontalOutsetPx = TITLE_TOUCH_HORIZONTAL_OUTSET.roundToPx()
        val verticalOutsetPx = verticalOutset.roundToPx()
        val placeable = measurable.measure(constraints.offset(horizontal = horizontalOutsetPx * 2, vertical = verticalOutsetPx * 2))
        layout(placeable.width - horizontalOutsetPx * 2, placeable.height - verticalOutsetPx * 2) {
            placeable.placeRelative(-horizontalOutsetPx, -verticalOutsetPx)
        }
    }
        .then(if (isEnabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = isEnabled,
            onClickLabel = onClickLabel,
            onClick = onClick,
        )
        .padding(horizontal = TITLE_TOUCH_HORIZONTAL_OUTSET, vertical = verticalOutset)
        .fillMaxWidth()
        .graphicsLayer { this.alpha = alpha }
}

private val TITLE_TOUCH_HORIZONTAL_OUTSET = 4.dp // The padding the bar puts around its title.
private val TITLE_TOUCH_VERTICAL_OUTSET = 12.dp // From the two lines of title, 40dp, to the bar's 64dp.
private val TITLE_TOUCH_COMPACT_VERTICAL_OUTSET = 4.dp // From the two lines of title, 40dp, to the compact bar's 48dp.
