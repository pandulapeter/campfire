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

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.LayoutDirection

/**
 * How far the section a pill or a card's title heads ([place]) has played, drawn behind its name from its start edge in the
 * lit bar's colour ([GridBacking.progressOf]), so a folded section can be followed; nothing while another section plays.
 * It jumps from bar to bar with the lit bar and is never animated between them: a tempo change mid-bar would make a
 * glide towards the next bar a false one. Read only by the drawing, and only when a whole bar changes it, so a beat
 * heard recomposes nothing and redraws nothing.
 */
@Composable
internal fun Modifier.sectionProgress(place: BackingPlace?): Modifier {
    val backing = LocalGridBacking.current
    if (backing == null || place == null) return this
    val progress = remember(backing, place) { derivedStateOf { backing.progressOf(place) } }
    val color = MaterialTheme.colorScheme.secondaryContainer
    return drawBehind {
        val fraction = progress.value ?: return@drawBehind
        val width = size.width * fraction
        val start = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
        drawRect(color = color, topLeft = Offset(start, 0f), size = Size(width, size.height))
    }
}
