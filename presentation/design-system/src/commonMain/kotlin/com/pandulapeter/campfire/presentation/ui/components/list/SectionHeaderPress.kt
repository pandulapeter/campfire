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
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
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

/**
 * The touch of a header's whole row, laid behind its content, and the ripple of every press of it, the name's included
 * ([sectionHeaderClickable], through the shared [interactionSource]). Behind rather than around the content, the buttons
 * on the row are never under a click of their own: a pointer only reaches the area where nothing in front of it takes
 * the touch. It takes no part in the semantics, since the header's name is already its one button for screen readers
 * and the keyboard, but it does say that the pointer is over it, or the row would light up under the name alone.
 *
 * A row that goes on under its header in an item of its own (a setlist's countdown and running time) has one ripple all
 * the same, the header's, drawn [continued] past the header's end: the item under a pinned header scrolls up beneath it,
 * and a ripple of its own would go with it, cut off by the fade that takes the item's content away there
 * ([fadingUnderListTop]) and coming apart from the header's half. Drawn by the header, which the grid draws over the
 * items scrolling under it ([pinnedOverList]), the ripple is one shape that only gets shorter as the row is scrolled
 * away under the header, down to the header's own, with the fade painted beneath it. The item takes its touches with an
 * area of its own that draws nothing ([isPressDrawn]) and says where it stands ([pressOrigin]).
 *
 * The ripple keeps [ROW_SHAPE_INSET] off the edges, in the theme's medium shape every row's feedback takes. Its ends
 * keep [SONG_CARD_VERTICAL_PADDING] off the items before and after the row, the room a card keeps around itself, so the
 * ripple stands as far from a card as two cards do from each other, and a header's name, centered in its row, is
 * centered in its ripple. It is tinted with the palette's second accent, the color of the name it lights up: a ripple
 * of the content color is the tone of the app bar's pill of buttons, which a pinned header stands next to, and the two
 * read as one shape.
 *
 * @param isPressDrawn False where the row takes its touch and draws nothing for it.
 * @param settling How far down the row's content is drawn from where the row is laid out, read while it is laid out: the
 *   ripple starts as far down, so a pinned header settling onto the bar's center line stays centered in it.
 * @param continued How far the row goes on past the end of the area, read while it is laid out.
 * @param pressOrigin Where the area's top left is in the area that draws its press, read as a press starts.
 */
@Composable
fun SectionHeaderTouchArea(
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource,
    isPressDrawn: Boolean = true,
    settling: Density.() -> Float = { 0f },
    continued: () -> Float = { 0f },
    pressOrigin: () -> Offset = { Offset.Zero },
    onClick: () -> Unit,
) {
    val currentOnClick by rememberUpdatedState(onClick)
    val currentPressOrigin by rememberUpdatedState(pressOrigin)
    Box(
        modifier = modifier
            .pointerHoverIcon(PointerIcon.Hand)
            .hoverable(interactionSource)
            .pointerInput(interactionSource) {
                detectTapGestures(
                    onPress = { offset ->
                        val press = PressInteraction.Press(offset + currentPressOrigin())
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
                    .pressBounds(settling, continued)
                    .padding(horizontal = ROW_SHAPE_INSET, vertical = SONG_CARD_VERTICAL_PADDING)
                    .clip(MaterialTheme.shapes.medium)
                    .indication(interactionSource, ripple(color = LocalSecondAccentColor.current)),
            )
        }
    }
}

/**
 * Lays a press out from [settling] below its row's top to the end of what the row [continued] into, or to as far below
 * the row's own end as its top is below the row's, whichever is lower: a row with nothing left under it settles whole.
 * The row's own size is what it answers with, so the press takes no room.
 */
private fun Modifier.pressBounds(settling: Density.() -> Float, continued: () -> Float) = layout { measurable, constraints ->
    val top = settling().roundToInt()
    val rowHeight = constraints.maxHeight
    val height = maxOf(rowHeight, rowHeight - top + continued().roundToInt())
    val placeable = measurable.measure(Constraints.fixed(constraints.maxWidth, height))
    layout(constraints.maxWidth, rowHeight) { placeable.place(0, top) }
}
