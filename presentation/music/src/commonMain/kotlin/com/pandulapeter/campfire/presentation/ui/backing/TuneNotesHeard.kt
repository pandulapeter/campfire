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
 * Where [tune] writes the notes heard on the beat [beatIndex] (as the metronome counts it in a bar of [meterBeats]) of its
 * bar [bar] (`TuneNote.bar`): those sounding as the beat starts, else those starting within it, so a beat that opens on
 * a rest still lights what it plays. A pickup's beats are the bar's last, as the metronome clicks them. Empty for none.
 * The beat is the finest the backing tells, so of a run of short notes only the first of each beat is lit.
 */
fun tuneNotesHeardAt(tune: PlayableTune, bar: Int, beatIndex: Int, meterBeats: Int): Set<Int> {
    val played = tune.bars.getOrNull(bar) ?: return emptySet()
    val beat = if (played.isPickup) beatIndex - (meterBeats - (played.beats ?: meterBeats)) else beatIndex
    val notes = tune.notes.filter { it.bar == bar }
    val sounding = notes.filter { it.beat <= beat + HEARD_EPSILON && it.beat + it.beats > beat + HEARD_EPSILON }
    return sounding.ifEmpty { notes.filter { it.beat > beat && it.beat < beat + 1 } }.mapTo(mutableSetOf()) { it.offset }
}

private const val HEARD_EPSILON = 1e-6
