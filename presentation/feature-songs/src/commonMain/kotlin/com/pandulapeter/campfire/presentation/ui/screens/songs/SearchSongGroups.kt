/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songs

import com.pandulapeter.campfire.presentation.ui.state.songs.SongCardSlot
import com.pandulapeter.campfire.presentation.ui.state.songs.SongGroup

/**
 * The groups of an open search: the sections run together under no header, so that the cards of one fill the columns the
 * one before it left open instead of each section ending in a short row. The Selection group loses its header too and
 * keeps the divider after it ([SongGroup.isSelection]), which is what tells its songs apart from the rest; with none of
 * them listed it goes altogether. Its header cannot stay: the list moves down by the row a pinned header leaves
 * ([KeepCardsInPlaceAcrossSearch]), and the card kept in place would be under it. The random picks go: they are copies of
 * songs the search runs through anyway.
 *
 * Running the sections together moves every card after the first short row into another column, the one the eye is on
 * included. With [anchor], the group it is in starts with as many empty cells as keep its card in the column it was in
 * ([SongGroup.leadingGap]), so the cards around it close up on it rather than it moving; the gap is at the start of the
 * results, which is as far from where the list is read as it can be put.
 *
 * With no section to run together, the list is the one it was given, the same instance.
 */
internal fun List<SongGroup>.withoutSectionHeaders(anchor: SongCardSlot? = null): List<SongGroup> {
    if (none { it.header != null }) return this
    val selection = filter { it.isSelection && it.songs.isNotEmpty() }.map { it.copy(header = null) }
    // Whatever is not the selection, the ranked results of a query (which have no header) as well as the sections.
    val rest = filterNot { it.isSelection || it.isRandomPicks }
    val merged = if (rest.isEmpty()) selection else selection + SongGroup(header = null, songs = rest.flatMap { it.songs })
    if (anchor == null) return merged
    return merged.map { group ->
        val position = group.indexOfItem(anchor.key)
        if (position < 0) group else group.copy(leadingGap = (anchor.column - position).mod(anchor.columnCount))
    }
}

/** Where the card with [key] is in a grid of [columnCount] columns showing these groups, or null if none shows it. */
internal fun List<SongGroup>.slotOf(key: Any, columnCount: Int): SongCardSlot? = firstNotNullOfOrNull { group ->
    group.indexOfItem(key).takeIf { it >= 0 }?.let { position -> SongCardSlot(key = key, column = (group.leadingGap + position) % columnCount, columnCount = columnCount) }
}

/**
 * The card an open search keeps where it is on screen, given the keys of the cards in sight in item order: the first of
 * them, unless the random picks lead it, which the search takes away. Then it is the first card in sight after them, or,
 * where the picks fill the screen, the first card they are followed by: kept from the top left of a pick, the card would
 * be nowhere in the results, and the grid would hold the index it was at instead, a row of other songs.
 */
internal fun List<SongGroup>.cardKeptAcrossSearch(cardsInSight: List<Any>): Any? {
    val picksIndex = indexOfFirst { it.isRandomPicks }
    if (picksIndex < 0) return cardsInSight.firstOrNull()
    if (cardsInSight.isEmpty()) return null
    return cardsInSight.firstOrNull { this[picksIndex].indexOfItem(it) < 0 }
        ?: getOrNull(picksIndex + 1)?.let { group -> group.songs.firstOrNull()?.let(group::itemKey) }
}
