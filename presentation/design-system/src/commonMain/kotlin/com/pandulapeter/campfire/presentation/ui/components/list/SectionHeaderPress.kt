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
import androidx.compose.ui.semantics.Role
import com.pandulapeter.campfire.presentation.ui.components.ROW_SHAPE_INSET
import com.pandulapeter.campfire.presentation.ui.theme.LocalSecondAccentColor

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
 * rounded only at the ends of the row ([part]). It is tinted with the palette's second accent, the color of the name
 * it lights up: a ripple of the content color is the tone of the app bar's pill of buttons, which a pinned header
 * stands next to, and the two read as one shape. No [part] draws none, for a header whose name shows its press.
 */
@Composable
fun SectionHeaderTouchArea(
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource,
    part: SectionHeaderPressPart?,
    onClick: () -> Unit,
) {
    val currentOnClick by rememberUpdatedState(onClick)
    val shape = MaterialTheme.shapes.medium.let {
        when (part) {
            SectionHeaderPressPart.WHOLE -> it
            SectionHeaderPressPart.TOP -> it.copy(bottomStart = ZeroCornerSize, bottomEnd = ZeroCornerSize)
            SectionHeaderPressPart.BOTTOM -> it.copy(topStart = ZeroCornerSize, topEnd = ZeroCornerSize)
            null -> null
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
            }
            .then(
                if (shape == null) {
                    Modifier
                } else {
                    Modifier
                        .padding(horizontal = ROW_SHAPE_INSET)
                        .clip(shape)
                        .indication(interactionSource, ripple(color = LocalSecondAccentColor.current))
                },
            ),
    )
}
