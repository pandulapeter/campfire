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

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.chordpro.tabs.PlayableTab
import com.pandulapeter.campfire.presentation.ui.backing.SongHeardBar

/**
 * A tab's bar a backing plays, as the page lights it ([TabMomentLight]): the tab [environment], the [bar]th bar of its
 * [system]th system holding a staff (as `TabPlayedBar` names it), its [index] among the tab's heard bars (a repeat
 * heard again is another), and where in the bar each of its notes starts ([moments], fractions of the bar, ascending;
 * none for a bar its columns do not read).
 */
@Immutable
data class TabHeard(
    val environment: Int,
    val system: Int,
    val bar: Int,
    val index: Int,
    val moments: List<Float>,
) {

    /**
     * The moment heard [fraction] of the way through the bar, from 0 to 1: the last one started by then, worked out from
     * the beat heard and the tempo rather than reported per note; null before the first.
     */
    fun momentAt(fraction: Float): Int? = moments.indexOfLast { it <= fraction + MOMENT_TOLERANCE }.takeIf { it >= 0 }
}

/**
 * [bar], a tab's, as the page lights it with the moments of [tab], or null where it is no tab's, [tab] holds none of it,
 * or a lyric section is sung over it: as a grid's, a tab lights only where it is heard at its own place.
 */
fun tabHeardOf(bar: SongHeardBar?, tab: PlayableTab?): TabHeard? {
    if (bar == null || !bar.isTab || bar.sung != null || tab == null || tab.environment != bar.environment) return null
    val played = tab.bars.getOrNull(bar.index) ?: return null
    return TabHeard(
        environment = bar.environment,
        system = played.system,
        bar = played.bar,
        index = bar.index,
        moments = played.moments.map { it.step.toFloat() / played.steps.coerceAtLeast(1) },
    )
}

/** A frame's rounding never leaves a moment unlit on the frame it is heard. */
private const val MOMENT_TOLERANCE = 0.001f
