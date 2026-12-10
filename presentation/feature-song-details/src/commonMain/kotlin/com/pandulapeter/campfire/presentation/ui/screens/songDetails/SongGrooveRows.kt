/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.data.model.groove.GrooveOrigin
import com.pandulapeter.campfire.presentation.ui.backing.SongGroove
import com.pandulapeter.campfire.presentation.ui.backing.songGroovesOf
import com.pandulapeter.campfire.presentation.ui.backing.songsGrooveOf
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace

/**
 * What the sheet of a section's grooves lists ([SongGroovesHost]), under the default row (the song's groove, a lyric
 * section's grid's): what that row says it plays ([defaultDescription], null where that is not known here), whether the
 * section plays it ([isDefaultPlayed]), and the groove its Edit opens ([defaultEdited], none for the automatic style);
 * then the song's other grooves of the section's meter ([grooves]), the one the section plays named [played] as its file
 * names it.
 */
@Immutable
internal data class SongGrooveRows(
    val defaultDescription: String?,
    val isDefaultPlayed: Boolean,
    val defaultEdited: String?,
    val grooves: List<SongGroove>,
    val played: String?,
)

/** The [SongGrooveRows] of [pick]'s section, the automatic style described as [automatic]. */
internal fun songGrooveRowsOf(pick: SongGroovePick, builtIns: List<Pair<String, BackingStyle>>, automatic: String): SongGrooveRows {
    val groove = pick.groove
    val default = when {
        !groove.isOwn -> groove.name
        // A lyric section's default is its grid's groove, which the chip that opened the sheet does not name.
        pick.place is BackingPlace.Sung -> return rowsOf(pick, builtIns, description = null, edited = null)
        else -> songsGrooveOf(pick.text, builtIns)?.title
    }
    return rowsOf(pick, builtIns, description = default ?: automatic, edited = default)
}

private fun rowsOf(pick: SongGroovePick, builtIns: List<Pair<String, BackingStyle>>, description: String?, edited: String?) = SongGrooveRows(
    defaultDescription = description,
    isDefaultPlayed = !pick.groove.isOwn,
    defaultEdited = edited,
    grooves = songGroovesOf(pick.text, builtIns, pick.timeSignature),
    played = pick.groove.takeIf { it.isOwn }?.let { (it.origin as? GrooveOrigin.BuiltIn)?.id ?: it.name },
)
