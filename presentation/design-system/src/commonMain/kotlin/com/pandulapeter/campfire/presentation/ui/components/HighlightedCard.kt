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

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.ic_clear
import org.jetbrains.compose.resources.painterResource

/**
 * One thing set apart from what is around it, such as something to get from the website, in a color of its own.
 *
 * A [painting] makes it the website's seasonal band: the colors of the opposite scheme (dark on a light theme, light on
 * a dark one), the words on the start side, and the painting fading into the card on the end side
 * ([highlightedCardLayout]), so that the words keep the inverse colors' contrast in every theme color.
 *
 * @param button Blank leaves the button out.
 * @param onClose Null leaves the close button out, for a card whose surroundings are closed instead.
 * @param wordsEndRoom What a painted card keeps free of its words at its end, read as it is laid out, the painting reaching
 *   into it: the room of a list's fast scroller while that is away (`FastScrollerColumn.spareRoom`).
 * @param painting Says nothing the title does not, so a screen reader skips it.
 */
@Composable
fun HighlightedCard(
    modifier: Modifier = Modifier,
    title: String,
    message: String,
    button: String,
    isButtonEnabled: Boolean = true,
    onButtonPressed: () -> Unit,
    onClose: (() -> Unit)? = null,
    painting: Painter? = null,
    wordsEndRoom: () -> Dp = { 0.dp },
) = Surface(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = if (painting == null) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.inverseSurface,
    contentColor = if (painting == null) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.inverseOnSurface,
) {
    if (painting == null) {
        Row {
            HighlightedCardText(
                modifier = Modifier.weight(1f),
                title = title,
                message = message,
                button = button,
                isButtonEnabled = isButtonEnabled,
                isButtonFilled = false,
                onButtonPressed = onButtonPressed,
            )
            if (onClose != null) {
                HighlightedCardCloseButton(
                    modifier = Modifier.padding(top = 4.dp, end = 4.dp),
                    hasBackdrop = false,
                    onClose = onClose,
                )
            }
        }
    } else {
        // As wide as the card: the words alone would make it only as wide as their column.
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val layout = highlightedCardLayout(maxWidth - wordsEndRoom())
            HighlightedCardPainting(
                modifier = Modifier.matchParentSize().padding(start = layout.paintingStart),
                painting = painting,
                fade = layout.fade,
            )
            HighlightedCardText(
                modifier = Modifier.width(layout.textWidth),
                title = title,
                message = message,
                button = button,
                isButtonEnabled = isButtonEnabled,
                isButtonFilled = true,
                onButtonPressed = onButtonPressed,
            )
            if (onClose != null) {
                // Aligned by a box of its own: the tooltip wrapping the button drops a parent's alignment.
                Box(modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)) {
                    HighlightedCardCloseButton(
                        modifier = Modifier,
                        hasBackdrop = true,
                        onClose = onClose,
                    )
                }
            }
        }
    }
}

/** The title, the message, and the button; a painted card's button is filled, as the website's band's is. */
@Composable
private fun HighlightedCardText(
    modifier: Modifier,
    title: String,
    message: String,
    button: String,
    isButtonEnabled: Boolean,
    isButtonFilled: Boolean,
    onButtonPressed: () -> Unit,
) = Column(
    modifier = modifier.padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
) {
    WholeWordText(
        modifier = Modifier.semantics { heading() },
        text = title,
        style = MaterialTheme.typography.titleMedium,
    )
    WholeWordText(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
    )
    if (button.isNotBlank()) {
        if (isButtonFilled) {
            Button(
                modifier = Modifier.padding(top = 8.dp),
                onClick = onButtonPressed,
                enabled = isButtonEnabled,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.inversePrimary,
                    contentColor = MaterialTheme.colorScheme.inverseSurface,
                ),
            ) {
                // A narrow card wraps the label onto two lines, which then sit centered in the pill as one line does.
                WholeWordText(text = button, textAlign = TextAlign.Center)
            }
        } else {
            OutlinedButton(
                modifier = Modifier.padding(top = 4.dp),
                onClick = onButtonPressed,
                enabled = isButtonEnabled,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = LocalContentColor.current),
                border = BorderStroke(width = 1.dp, color = LocalContentColor.current),
            ) {
                // A narrow card wraps the label onto two lines, which then sit centered in the pill as one line does.
                WholeWordText(text = button, textAlign = TextAlign.Center)
            }
        }
    }
}

/**
 * The close button. On a painted card it stands on the painting, whose dark corners would swallow the dark icon of a
 * dark theme's card, so it gets a [hasBackdrop] of the card's own color.
 */
@Composable
private fun HighlightedCardCloseButton(
    modifier: Modifier,
    hasBackdrop: Boolean,
    onClose: () -> Unit,
) = CampfireIconButton(
    modifier = modifier,
    icon = painterResource(Res.drawable.ic_clear),
    label = stringResource(Res.string.close),
    onClick = onClose,
    colors = if (hasBackdrop) {
        IconButtonDefaults.iconButtonColors(
            containerColor = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.7f),
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
        )
    } else {
        IconButtonDefaults.iconButtonColors()
    },
)
