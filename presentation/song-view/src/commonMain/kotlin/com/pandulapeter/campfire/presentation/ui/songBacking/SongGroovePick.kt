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
import com.pandulapeter.campfire.presentation.ui.backing.SongGridBacking
import com.pandulapeter.campfire.presentation.ui.backing.SongGridGroove
import com.pandulapeter.campfire.presentation.ui.playing.SongPlayback
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace
import com.pandulapeter.campfire.metronome.api.model.TimeSignature

/**
 * The grooves sheet of the [place] of the song [fileName] (one heading's: a grid, a section's lone rows, or a lyric
 * section sung over a grid), which plays [groove] in [timeSignature], the song's [text] being played as [playback] (what
 * its groove sheet plays it at). [partName] is the heading's name as the page shows it, which titles the sheet; null where
 * the sheet was opened from no heading that names it, which then takes the part's label from the text ([sectionLabelOf]).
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
    val partName: String? = null,
)

/**
 * The groove sheet of [pick]'s section, editing the song's groove named [groove] (the song's own where null), or a new
 * groove made for the section from [start].
 */
@Immutable
data class SongGrooveOpening(val pick: SongGroovePick, val groove: String?, val start: GrooveStart?)

/** The groove the section at [place] plays, or null where none of the song's grids plays it. */
fun SongGridBacking.grooveAt(place: BackingPlace): SongGridGroove? = when (place) {
    is BackingPlace.Grids -> place.environments.firstOrNull()?.let(grooves::get)
    is BackingPlace.Sung -> grooveOfSung(place.ordinal)
}

/** The meter the section at [place] plays in, which its grooves are offered in. */
private fun SongGridBacking.timeSignatureAt(place: BackingPlace): TimeSignature = when (place) {
    is BackingPlace.Grids -> timeSignatureOf(place.environments.firstOrNull())
    is BackingPlace.Sung -> timeSignatureOfSung(place.ordinal)
}

/**
 * The grooves sheet of the section at [place] of the song [fileName], whose [text] these grids were read from, played as
 * [playback], named [partName] as its heading shows it; null where the section plays nothing.
 */
fun SongGridBacking.pickOf(fileName: String, text: String, place: BackingPlace, playback: SongPlayback, partName: String? = null): SongGroovePick? {
    val groove = grooveAt(place) ?: return null
    val gridGroove = (place as? BackingPlace.Sung)?.let { gridGrooveOfSung(it.ordinal) }
    return SongGroovePick(fileName, text, place, groove, timeSignatureAt(place), playback, gridGroove, partName)
}
