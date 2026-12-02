/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import com.pandulapeter.campfire.presentation.ui.songView.model.CardKey
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp

/**
 * The cards [cardKeys] name, each drawn as tall as [sectionGlides] says it still is on its way to the height the layout
 * gave it. The height is read in the card's own measure, so only the card is measured again on every frame of it, never
 * the layout around it; in the lookahead pass, which decides where the song rests, it is the card's own.
 */
@Composable
internal fun SectionCards(
    cardKeys: List<CardKey>,
    sectionGlides: SectionGlides?,
) {
    val cardShape = MaterialTheme.shapes.large
    val cardColor = MaterialTheme.colorScheme.surfaceContainerHigh
    cardKeys.forEach { cardKey ->
        key(cardKey) {
            Box(
                modifier = Modifier
                    .layout { measurable, constraints ->
                        val heightOffset = if (isLookingAhead || sectionGlides == null) 0 else sectionGlides.heightOffsetOf(cardKey)
                        val placeable = measurable.measure(Constraints.fixed(constraints.maxWidth, (constraints.maxHeight + heightOffset).coerceAtLeast(0)))
                        layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(0, 0) }
                    }
                    .graphicsLayer {
                        shadowElevation = CARD_ELEVATION.toPx()
                        shape = cardShape
                        clip = false
                    }
                    .background(color = cardColor, shape = cardShape),
            )
        }
    }
}

private val CARD_ELEVATION = 1.dp
