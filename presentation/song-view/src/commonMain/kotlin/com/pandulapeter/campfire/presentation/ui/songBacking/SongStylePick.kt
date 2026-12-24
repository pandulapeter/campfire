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
import com.pandulapeter.campfire.presentation.ui.backing.StyleStart
import com.pandulapeter.campfire.presentation.ui.backing.SongGridBacking
import com.pandulapeter.campfire.presentation.ui.backing.SongGridStyle
import com.pandulapeter.campfire.presentation.ui.playing.SongPlayback
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace
import com.pandulapeter.campfire.metronome.api.model.TimeSignature

/**
 * The styles sheet of the [place] of the song [fileName] (one heading's: a grid, a section's lone rows, a lyric section
 * sung over a grid, or tabs), which plays [styleName] in [timeSignature], the song's [text] being played as [playback] (what
 * its style sheet plays it at); tabs' whether the song plays any of them at its place ([isTabPlayed]); an ABC tune's environment
 * ([tune], `PlayableTune.environment`), which its place names by its text alone.
 */
@Immutable
data class SongStylePick(
    val fileName: String,
    val text: String,
    val place: BackingPlace,
    val style: SongGridStyle,
    val timeSignature: TimeSignature,
    val playback: SongPlayback,
    val gridStyle: SongGridStyle?,
    val isTabPlayed: Boolean = false,
    val tune: Int? = null,
)

/**
 * The style sheet of [pick]'s section, editing the song's style named [styleName] (the song's own where null), or a new
 * style made for the section from [start].
 */
@Immutable
data class SongStyleOpening(val pick: SongStylePick, val styleName: String?, val start: StyleStart?)

/** The style the section at [place] plays, or null where none of the song's grids plays it. */
fun SongGridBacking.styleAt(place: BackingPlace): SongGridStyle? = when (place) {
    is BackingPlace.Grids -> place.environments.firstOrNull()?.let(styles::get)
    is BackingPlace.Sung -> styleOfSung(place.ordinal)
    is BackingPlace.Tabs -> place.environments.firstNotNullOfOrNull(::styleOfTab)
    is BackingPlace.Tune -> styleOfTune(place.text)
}

/** The meter the section at [place] plays in, which its styles are offered in. */
private fun SongGridBacking.timeSignatureAt(place: BackingPlace): TimeSignature = when (place) {
    is BackingPlace.Grids -> timeSignatureOf(place.environments.firstOrNull())
    is BackingPlace.Sung -> timeSignatureOfSung(place.ordinal)
    is BackingPlace.Tabs -> place.environments.firstOrNull()?.let(::timeSignatureOfTab) ?: TimeSignature.COMMON_TIME
    is BackingPlace.Tune -> timeSignatureOfTune(place.text)
}

/**
 * The styles sheet of the section at [place] of the song [fileName], whose [text] these grids were read from, played as
 * [playback]; null where the section plays nothing.
 */
fun SongGridBacking.pickOf(fileName: String, text: String, place: BackingPlace, playback: SongPlayback): SongStylePick? {
    val style = styleAt(place) ?: return null
    val gridStyle = (place as? BackingPlace.Sung)?.let { gridStyleOfSung(it.ordinal) }
    val isTabPlayed = (place as? BackingPlace.Tabs)?.environments.orEmpty().any { tabs[it]?.isPlayed == true }
    val tune = (place as? BackingPlace.Tune)?.text?.let(::tuneWritten)
    return SongStylePick(fileName, text, place, style, timeSignatureAt(place), playback, gridStyle, isTabPlayed, tune)
}
