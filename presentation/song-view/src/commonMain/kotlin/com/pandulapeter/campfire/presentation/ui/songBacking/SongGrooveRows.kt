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
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.data.model.groove.GrooveOrigin
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.SongBackingText
import com.pandulapeter.campfire.presentation.ui.backing.SongGridGroove
import com.pandulapeter.campfire.presentation.ui.backing.SongGroove
import com.pandulapeter.campfire.presentation.ui.backing.songGroovesOf
import com.pandulapeter.campfire.presentation.ui.backing.songsGrooveOf
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace

/**
 * What the sheet of a section's grooves lists ([SongGroovesHost]), under the default row (the song's groove, a lyric
 * section's grid's, [SongGroovePick.gridGroove]): what that row says it plays ([defaultDescription]), whether the
 * section plays it ([isDefaultPlayed]), and the groove its Edit opens ([defaultEdited], none for the automatic style);
 * then the song's other grooves of the section's meter ([grooves]), the one the section plays named [played] as its file
 * names it; and where the song plays the automatic style, the grooves it holds of its own meter ([songChoices]) that may
 * become its own groove instead (a built-in its sections name by id among them, by its name), else null.
 */
@Immutable
internal data class SongGrooveRows(
    val defaultDescription: String,
    val isDefaultPlayed: Boolean,
    val defaultEdited: String?,
    val grooves: List<SongGroove>,
    val played: String?,
    val songChoices: List<SongGroove>?,
)

/** The [SongGrooveRows] of [pick]'s section, the automatic style described as [automatic]. */
internal fun songGrooveRowsOf(pick: SongGroovePick, builtIns: List<Pair<String, BackingStyle>>, automatic: String): SongGrooveRows {
    val songs = songsGrooveOf(pick.text, builtIns)?.title
    val default = when (pick.place) {
        // A lyric section's default is its grid's groove: the grid's own, else the song's.
        is BackingPlace.Sung -> pick.gridGroove?.takeIf { it.isOwn }?.let { grid -> titleOf(pick.text, grid, builtIns) } ?: songs
        // A section playing the song's groove plays nothing where the song plays the automatic style.
        is BackingPlace.Grids -> if (pick.groove.isOwn) songs else pick.groove.name?.let { songs ?: it }
    }
    return rowsOf(pick, builtIns, description = default ?: automatic, edited = default)
}

private fun rowsOf(pick: SongGroovePick, builtIns: List<Pair<String, BackingStyle>>, description: String, edited: String?) = SongGrooveRows(
    defaultDescription = description,
    isDefaultPlayed = !pick.groove.isOwn,
    defaultEdited = edited,
    grooves = songGroovesOf(pick.text, builtIns, pick.timeSignature),
    played = pick.groove.takeIf { it.isOwn }?.let { (it.origin as? GrooveOrigin.BuiltIn)?.id ?: it.name },
    songChoices = if (songsGrooveOf(pick.text, builtIns) == null) {
        songGroovesOf(pick.text, builtIns, BackingDraftReading(pick.text).timeSignature)
    } else {
        null
    },
)

/** The title the grooves sheet lists [groove], a grid's own, under ([songGroovesOf]): a built-in's by its copy's name. */
private fun titleOf(text: String, groove: SongGridGroove, builtIns: List<Pair<String, BackingStyle>>): String? {
    val id = (groove.origin as? GrooveOrigin.BuiltIn)?.id ?: return groove.name
    return SongBackingText.builtInCopiesOf(text, builtIns)[id] ?: groove.name
}
