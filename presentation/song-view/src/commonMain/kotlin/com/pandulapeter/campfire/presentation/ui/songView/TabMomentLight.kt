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
import androidx.compose.runtime.Stable

/**
 * The light on the tab a song's backing plays, one per tab drawn ([BackingFollower.tabLightOf]): its bar heard lit as
 * [GridBarLight] lights a grid's ([bar]), moving from one to the next as a short crossfade, and the frets of the moment
 * heard drawn in the chord colour ([moment]), lit at once as the note is struck while those of the moment before fade
 * out; each is read only by the run's drawing ([SongTabBlock]).
 */
@Stable
internal class TabMomentLight {
    val bar = GridBarLight<TabLitBar>()
    val moment = GridBarLight<TabLitMoment>(isStruck = true)
}

/** A tab's bar lit: the [bar]th of its [system]th system holding a staff ([TabHeard]), in the order the tab writes them. */
@Immutable
internal data class TabLitBar(val system: Int, val bar: Int) : Comparable<TabLitBar> {
    override fun compareTo(other: TabLitBar) = compareValuesBy(this, other, { it.system }, { it.bar })
}

/**
 * A tab's moment lit: the [moments] heard together of the [count] of its bar ([TabHeard.moments]), in the heard bar [index] (a repeat
 * lights its moments again). Drawn only where the drawn bar has as many: a move to strings the reader lacks may drop one.
 */
@Immutable
internal data class TabLitMoment(val bar: TabLitBar, val index: Int, val moments: IntRange, val count: Int)

/** What is lit [fraction] of the way through the bar ([TabHeard.momentAt]): every column of the chord heard by then. */
internal fun TabHeard.litMomentAt(fraction: Float, beatEnd: Float): TabLitMoment? = momentAt(fraction, beatEnd)?.let { last ->
    TabLitMoment(TabLitBar(system, bar), index, moments.indexOf(moments[last])..last, moments.size)
}
