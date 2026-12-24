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
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.data.model.style.StyleOrigin
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.SongBackingText
import com.pandulapeter.campfire.presentation.ui.backing.SongGridStyle
import com.pandulapeter.campfire.presentation.ui.backing.SongStyle
import com.pandulapeter.campfire.presentation.ui.backing.fits
import com.pandulapeter.campfire.presentation.ui.backing.songStylesOf
import com.pandulapeter.campfire.presentation.ui.backing.songsStyleOf
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace

/**
 * What the sheet of a section's styles lists ([SongStylesHost]), under the default row (the song's style, a lyric
 * section's grid's, [SongStylePick.gridStyle]): what that row says it plays ([defaultDescription]), whether the
 * section plays it ([isDefaultPlayed]), and the style its Edit opens ([defaultEdited], none for the automatic style);
 * then the song's other styles of the section's meter ([styles], the song's own among them where the default row is a
 * grid's own style), the one the section plays named [played] as its file names it; and the other styles it holds of its
 * own meter ([songChoices]) that may become its own style instead (a built-in its sections name by id among them, by its
 * name), none where the default row is a grid's own style, not the song's.
 * [unfitDefault] is the song's own style where the section cannot play it, being of another meter than the section: the
 * default row then says the automatic style plays in its place, and why.
 */
@Immutable
internal data class SongStyleRows(
    val defaultDescription: String,
    val isDefaultPlayed: Boolean,
    val defaultEdited: String?,
    val styles: List<SongStyle>,
    val played: String?,
    val songChoices: List<SongStyle>,
    val unfitDefault: String? = null,
)

/** The [SongStyleRows] of [pick]'s section, the automatic style described as [automatic]. */
internal fun songStyleRowsOf(pick: SongStylePick, builtIns: List<Pair<String, BackingStyle>>, automatic: String): SongStyleRows {
    val songsStyle = songsStyleOf(pick.text, builtIns)
    val songs = songsStyle?.title
    val default = when (pick.place) {
        // A lyric section's default is its grid's style: the grid's own, else the song's.
        is BackingPlace.Sung -> pick.gridStyle?.takeIf { it.isOwn }?.let { grid -> titleOf(pick.text, grid, builtIns) } ?: songs
        // A section playing the song's style plays nothing where the song plays the automatic style.
        is BackingPlace.Grids, is BackingPlace.Tabs, is BackingPlace.Tune -> if (pick.style.isOwn) songs else pick.style.name?.let { songs ?: it }
    }
    // A section in a meter of its own plays the automatic style under a default written in the song's.
    val unfit = songsStyle?.takeIf { pick.place !is BackingPlace.Sung }
        ?.takeIf { ChordProBacking.styleIn(pick.text, it.name)?.fits(pick.timeSignature) == false }
    return rowsOf(pick, builtIns, description = default ?: automatic, edited = default).copy(unfitDefault = unfit?.title)
}

private fun rowsOf(pick: SongStylePick, builtIns: List<Pair<String, BackingStyle>>, description: String, edited: String?): SongStyleRows {
    // Over bars of a style of their own the first row is that style, so the song's has a row among the others.
    val isOverOwnStyle = pick.place is BackingPlace.Sung && pick.gridStyle?.isOwn == true
    val styles = songStylesOf(pick.text, builtIns, pick.timeSignature, withSongs = isOverOwnStyle)
    val played = pick.style.takeIf { it.isOwn }?.let { (it.origin as? StyleOrigin.BuiltIn)?.id ?: it.name }
    return SongStyleRows(
        defaultDescription = description,
        // A section naming by itself the style that is also the song's has no row of its own for it, the song's being it.
        isDefaultPlayed = !pick.style.isOwn || (pick.style.name == edited && styles.none { it.name == played }),
        defaultEdited = edited,
        styles = styles,
        played = played,
        songChoices = if (isOverOwnStyle) {
            emptyList()
        } else {
            songStylesOf(pick.text, builtIns, BackingDraftReading(pick.text).timeSignature)
        },
    )
}

/** The title the styles sheet lists [style], a grid's own, under ([songStylesOf]): a built-in's by its copy's name. */
private fun titleOf(text: String, style: SongGridStyle, builtIns: List<Pair<String, BackingStyle>>): String? {
    val id = (style.origin as? StyleOrigin.BuiltIn)?.id ?: return style.name
    return SongBackingText.builtInCopiesOf(text, builtIns)[id] ?: style.name
}
