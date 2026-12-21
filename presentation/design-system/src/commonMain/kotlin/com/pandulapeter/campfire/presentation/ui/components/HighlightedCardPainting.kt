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

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.BiasAbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * A highlighted card's painting, cropped to its middle right and fading in from the start side over [fade]. The fade
 * paints the card's own color over it rather than masking it, as `EdgeFade.kt`'s fades do over a known opaque color,
 * which spares a card in a scrolling list an offscreen buffer.
 */
@Composable
internal fun HighlightedCardPainting(
    modifier: Modifier,
    painting: Painter,
    fade: Dp,
) {
    val cardColor = MaterialTheme.colorScheme.inverseSurface
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Image(
        modifier = modifier
            .fillMaxSize()
            .drawWithContent {
                drawContent()
                val fadePx = fade.toPx().coerceAtMost(size.width)
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(cardColor, cardColor.copy(alpha = 0f)),
                        startX = if (isRtl) size.width else 0f,
                        endX = if (isRtl) size.width - fadePx else fadePx,
                    ),
                )
            },
        painter = painting,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        alignment = PAINTING_ALIGNMENT,
    )
}

/** Where a painted highlighted card's words end and its painting begins. */
internal data class HighlightedCardLayout(
    val textWidth: Dp,
    val paintingStart: Dp,
    val fade: Dp,
)

/**
 * The words take most of a phone's card, which leaves the painting a corner, and a column as wide as the website's band
 * gives them on a wider one, which leaves it a strip. A card narrower than a phone's, as in a dialog, gives them more of
 * itself, or its button would wrap and the words stack up tall. The painting starts a little under the words' end padding and
 * fades in over three quarters of its width at most, so the words never stand on the painting itself.
 */
internal fun highlightedCardLayout(width: Dp): HighlightedCardLayout {
    val textWidth = if (width < NARROW_CARD_WIDTH) {
        maxOf(width * 0.62f, minOf(width * 0.74f, MIN_TEXT_WIDTH))
    } else {
        minOf(width * 0.45f, MAX_TEXT_WIDTH)
    }
    val paintingStart = (textWidth - PAINTING_OVERLAP).coerceAtLeast(0.dp)
    return HighlightedCardLayout(
        textWidth = textWidth,
        paintingStart = paintingStart,
        fade = minOf((width - paintingStart) * 0.75f, MAX_FADE),
    )
}

private val NARROW_CARD_WIDTH = 600.dp
private val MIN_TEXT_WIDTH = 200.dp
private val MAX_TEXT_WIDTH = 440.dp
private val PAINTING_OVERLAP = 16.dp
private val MAX_FADE = 160.dp

/**
 * Right of the middle and a little above it, where the Christmas painting's tree and its dancing children are: absolute,
 * since the painting is not mirrored in a right-to-left language and the tree stays where it is in the picture.
 */
private val PAINTING_ALIGNMENT = BiasAbsoluteAlignment(horizontalBias = 0.3f, verticalBias = -0.2f)
