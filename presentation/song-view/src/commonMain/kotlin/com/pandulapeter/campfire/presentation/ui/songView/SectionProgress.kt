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
 * It moves as the lit bar's own fill does ([GridBarProgress]): gliding through each beat by its tempo, a frame at a time,
 * and holding at the beat's end until the next is heard, so a late beat or a tempo change mid-bar is never glided past.
 * The page glides it once for every heading ([BackingFollower.sectionFillOf]); only the pill of the section heard reads
 * it, and only in its drawing, so a beat or a frame of the glide recomposes nothing and redraws no other heading.
 */
@Composable
internal fun Modifier.sectionProgress(place: BackingPlace?): Modifier {
    val follower = LocalBackingFollower.current
    if (follower == null || place == null) return this
    val progress = remember(follower, place) { derivedStateOf { follower.sectionFillOf(place) } }
    val color = MaterialTheme.colorScheme.secondaryContainer
    return drawBehind {
        val fraction = progress.value ?: return@drawBehind
        val width = size.width * fraction
        val start = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
        drawRect(color = color, topLeft = Offset(start, 0f), size = Size(width, size.height))
    }
}
