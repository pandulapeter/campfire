/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.chordpro.grid.PlayableTune

/**
 * Where [tune] writes the notes sounding [fraction] of the way through its bar [bar] (`TuneNote.bar`), a bar of
 * [meterBeats] beats, from 0 to 1; empty where it rests. A pickup's beats are the bar's last, as the metronome clicks them.
 *
 * The fraction is glided from the beat heard by the tempo and holds at [beatEnd], that beat's end as a fraction of the
 * bar, until the next beat is heard. A note starting there is not lit by that hold, the beat it belongs to not being
 * heard yet, and one ending there stays lit through it.
 */
fun tuneNotesHeardAt(tune: PlayableTune, bar: Int, fraction: Float, beatEnd: Float, meterBeats: Int): Set<Int> {
    val played = tune.bars.getOrNull(bar) ?: return emptySet()
    val firstBeat = if (played.isPickup) meterBeats - (played.beats ?: meterBeats) else 0
    val heard = minOf(fraction * meterBeats, beatEnd * meterBeats - 2 * HEARD_TOLERANCE) - firstBeat
    return tune.notes
        .filter { it.bar == bar && it.beat <= heard + HEARD_TOLERANCE && it.beat + it.beats > heard + HEARD_TOLERANCE }
        .mapTo(mutableSetOf()) { it.offset }
}

/** In beats: a frame's rounding never leaves a note unlit on the frame it is heard. */
private const val HEARD_TOLERANCE = 0.005f
