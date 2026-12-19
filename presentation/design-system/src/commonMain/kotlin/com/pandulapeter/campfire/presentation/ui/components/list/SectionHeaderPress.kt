/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.pandulapeter.campfire.presentation.ui.components.ROW_SHAPE_INSET
import com.pandulapeter.campfire.presentation.ui.components.songCard.SONG_CARD_VERTICAL_PADDING
import com.pandulapeter.campfire.presentation.ui.theme.LocalSecondAccentColor
import kotlin.math.roundToInt

/**
 * The click of a [SectionHeader] as screen readers and tests know it, on its name: the one node that says the header is a
 * button and whether its section is open. The press is drawn and the rest of the row is taken by a
 * [SectionHeaderTouchArea] behind it, handed the same [interactionSource].
 *
 * Never focusable, for the reason the header's actions are not ([SectionHeader]): a lazy grid keeps a focused item placed
 * after it has scrolled away, which stops it drawing the headers pinned after it.
 *
 * @param isExpanded Whether the section is open, said to screen readers; null for a section that does not fold.
 */
@Composable
internal fun Modifier.sectionHeaderClickable(
    interactionSource: MutableInteractionSource,
    isExpanded: Boolean?,
    onClick: () -> Unit,
) = focusProperties { canFocus = false }
    .pointerHoverIcon(PointerIcon.Hand)
    .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick)
    .stateDescriptionOf(expansionStateDescription(isExpanded))

/** Which part of a pressed header's row a [SectionHeaderTouchArea] is, deciding which of its corners are rounded. */
enum class SectionHeaderPressPart {
    /** A header with nothing of its row under it. */
    WHOLE,

    /** A header whose row goes on under it, in a [BOTTOM]. */
    TOP,

    /** What a section shows under its header as part of the header's row (a setlist's countdown and running time). */
    BOTTOM,
}

/**
 * The touch of a header's whole row, laid behind its content, and the ripple of every press of it, the name's included
 * ([sectionHeaderClickable], through the shared [interactionSource]): handed one source, a header and the part of its row
 * under it light up together. Behind rather than around the content, the buttons on the row are never under a click
 * of their own: a pointer only reaches the area where nothing in front of it takes the touch. It takes no part in the
 * semantics, since the header's name is already its one button for screen readers and the keyboard.
 *
 * The ripple keeps [ROW_SHAPE_INSET] off the edges, in the theme's medium shape every row's feedback takes, its corners
 * rounded only at the ends of the row ([part]). Those ends keep [SONG_CARD_VERTICAL_PADDING] off the items before and
 * after the row, the room a card keeps around itself, so the ripple stands as far from a card as two cards do from
 * each other, and a header's name, centered in its row, is centered in its ripple. It is tinted with the palette's
 * second accent, the color of the name it lights up: a ripple of the content color is the tone of the app bar's pill of
 * buttons, which a pinned header stands next to, and the two read as one shape.
 *
 * @param isPressDrawn False where the row takes its touch and draws nothing for it.
 * @param settling How far down the row's content is drawn from where the row is laid out, read while it is placed: the
 *   ripple is drawn as far down, so a pinned header settling onto the bar's center line stays centered in it.
 *   A [SectionHeaderPressPart.TOP] moves only its top edge, staying joined to the part under it, which does not settle.
 */
@Composable
fun SectionHeaderTouchArea(
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource,
    part: SectionHeaderPressPart,
    isPressDrawn: Boolean = true,
    settling: Density.() -> Float = { 0f },
    onClick: () -> Unit,
) {
    val currentOnClick by rememberUpdatedState(onClick)
    val shape = MaterialTheme.shapes.medium.let {
        when (part) {
            SectionHeaderPressPart.WHOLE -> it
            SectionHeaderPressPart.TOP -> it.copy(bottomStart = ZeroCornerSize, bottomEnd = ZeroCornerSize)
            SectionHeaderPressPart.BOTTOM -> it.copy(topStart = ZeroCornerSize, topEnd = ZeroCornerSize)
        }
    }
    Box(
        modifier = modifier
            .pointerHoverIcon(PointerIcon.Hand)
            .pointerInput(interactionSource) {
                detectTapGestures(
                    onPress = { offset ->
                        val press = PressInteraction.Press(offset)
                        interactionSource.emit(press)
                        interactionSource.emit(if (tryAwaitRelease()) PressInteraction.Release(press) else PressInteraction.Cancel(press))
                    },
                    onTap = { currentOnClick() },
                )
            },
    ) {
        if (isPressDrawn) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .settled(part, settling)
                    .padding(
                        start = ROW_SHAPE_INSET,
                        top = if (part == SectionHeaderPressPart.BOTTOM) 0.dp else SONG_CARD_VERTICAL_PADDING,
                        end = ROW_SHAPE_INSET,
                        bottom = if (part == SectionHeaderPressPart.TOP) 0.dp else SONG_CARD_VERTICAL_PADDING,
                    )
                    .clip(shape)
                    .indication(interactionSource, ripple(color = LocalSecondAccentColor.current)),
            )
        }
    }
}

/** Draws a press [settling] lower, as its row's content is: all of it, or the top edge alone of one that goes on under its row. */
private fun Modifier.settled(part: SectionHeaderPressPart, settling: Density.() -> Float) = if (part == SectionHeaderPressPart.TOP) {
    layout { measurable, constraints ->
        val offset = settling().roundToInt()
        val placeable = measurable.measure(constraints.offset(vertical = -offset))
        layout(placeable.width, constraints.maxHeight) { placeable.place(0, offset) }
    }
} else {
    placedLayer(read = settling) { translationY = it }
}
