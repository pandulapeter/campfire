/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.audience

import com.pandulapeter.campfire.presentation.ui.audience.AudienceFrame

/**
 * A [section] of a frame with where it is from: the song's section of index [source], of which its lines are the [items],
 * one each.
 */
internal data class PlacedAudienceSection(val section: AudienceFrame.Section, val source: Int, val items: List<Int>)

/**
 * These sections, the whole song's, joined into the parts it is shown in by the section: each of the song's own whole, all
 * its stanzas, and whatever has nothing to sing or to play in it (the name of a solo, a note to the band) with what comes
 * after it, which whoever waits through it sings next.
 */
internal fun List<PlacedAudienceSection>.joinedInParts(): List<PlacedAudienceSection> {
    val last = indexOfLast { it.isPlayed }
    return mapIndexed { index, placed ->
        val before = getOrNull(index - 1)
        val isContinued = before != null && (before.source == placed.source || !before.isPlayed || index > last)
        if (isContinued) placed.copy(section = placed.section.copy(isContinued = true)) else placed
    }
}

/**
 * Where [place] of the song is among these, or null where there is nothing to sing or to play: at the line itself, or at
 * the next one there is of a line, or a section, that is not among them. After the last of them it stays there.
 */
internal fun List<PlacedAudienceSection>.placeOf(place: SongPlace): AudienceFrame.Place? {
    val index = indexOfFirst { placed -> placed.isPlayed && (placed.source > place.section || placed.source == place.section && placed.items.last() >= (place.item ?: 0)) }
        .takeIf { it >= 0 } ?: return indexOfLast { it.isPlayed }.takeIf { it >= 0 }?.let { last -> AudienceFrame.Place(section = last, line = place.item?.let { this[last].items.lastIndex }) }
    val placed = this[index]
    return AudienceFrame.Place(
        section = index,
        line = place.item?.let { item -> if (placed.source == place.section) placed.items.indexOfFirst { it >= item } else 0 },
    )
}

/** Whether it holds a word to sing or a chord to play, rather than its heading or an instruction alone. */
private val PlacedAudienceSection.isPlayed get() = section.lines.any { it.kind != AudienceFrame.LineKind.NOTE }
