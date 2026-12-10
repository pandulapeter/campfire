/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songBacking

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.presentation.ui.backing.GrooveStart
import com.pandulapeter.campfire.presentation.ui.backing.SongGridGroove
import com.pandulapeter.campfire.presentation.ui.playing.SongPlayback
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace
import com.pandulapeter.campfire.metronome.api.model.TimeSignature

/**
 * The grooves sheet of the [place] of the song [fileName] (one heading's: a grid, a section's lone rows, or a lyric
 * section sung over a grid), which plays [groove] in [timeSignature], the song's [text] being played as [playback] (what
 * its groove sheet plays it at).
 */
@Immutable
data class SongGroovePick(
    val fileName: String,
    val text: String,
    val place: BackingPlace,
    val groove: SongGridGroove,
    val timeSignature: TimeSignature,
    val playback: SongPlayback,
    val gridGroove: SongGridGroove?,
)

/**
 * The groove sheet of [pick]'s section, editing the song's groove named [groove] (the song's own where null), or a new
 * groove made for the section from [start].
 */
@Immutable
data class SongGrooveOpening(val pick: SongGroovePick, val groove: String?, val start: GrooveStart?)
