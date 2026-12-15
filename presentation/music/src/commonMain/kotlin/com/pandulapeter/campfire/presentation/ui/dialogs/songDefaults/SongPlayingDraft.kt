/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.songDefaults

import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern

/** The fret a capo of the draft is shown at: none where it declares nothing, the nearest end for one outside the range. */
internal fun capoOf(value: String?) = value?.trim()?.toIntOrNull()?.coerceIn(Song.CAPO_RANGE) ?: 0

/**
 * The draft's capo for [fret]. Fret zero is no capo, so it declares nothing rather than writing a directive that says so,
 * unless the file's own value ([offeredValue]) does: stepped back to, that is the draft unchanged.
 */
internal fun capoValueOf(fret: Int, offeredValue: String): String {
    val capo = fret.coerceIn(Song.CAPO_RANGE)
    return if (capo == 0 && offeredValue.trim().toIntOrNull() != 0) "" else capo.toString()
}

/** The tempo a draft's value is shown at: the click's default where it declares none, the nearest end for one outside the range. */
internal fun tempoOf(value: String?) = MetronomePattern.coerceBpm(value?.trim()?.toIntOrNull() ?: MetronomePattern.DEFAULT_BPM)

/**
 * The draft's tempo for [bpm]. The click's default declares nothing where the file ([offeredValue]) declares none either:
 * stepped back to, that is the draft unchanged, as fret zero is for a capo.
 */
internal fun tempoValueOf(bpm: Int, offeredValue: String): String {
    val tempo = MetronomePattern.coerceBpm(bpm)
    return if (tempo == MetronomePattern.DEFAULT_BPM && offeredValue.isBlank()) "" else tempo.toString()
}
