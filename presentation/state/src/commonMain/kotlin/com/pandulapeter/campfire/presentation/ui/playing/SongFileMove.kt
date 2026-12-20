/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.playing

/**
 * What one Save to song changed, for its Undo ([PlayingOverrides.saveIntoSong]).
 *
 * @param before The song file's text the save replaced, written back only over [after].
 * @param selectors The instrument the file was read for, which the text written back is read for too.
 * @param semitones The transposition saved, taken off every place of [moved].
 * @param tempo The tempo override the save took back at [place], or null where it wrote no tempo.
 * @param capo The capo override the save took back at [place], or null where it wrote no capo.
 */
internal class SongFileMove(
    val place: SongPlace,
    val before: String,
    val after: String,
    val selectors: List<String>,
    val semitones: Int,
    val moved: Set<SongPlace>,
    val tempo: Int?,
    val capo: Int?,
)
