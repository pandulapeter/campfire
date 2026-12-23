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

import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.songView.SongPiece
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SectionItem

/** The [items] of the song's section of index [section] that are on the performer's page. */
internal data class ShownItems(
    val section: Int,
    val items: IntRange,
)

/** What the [pieces][SongPiece] on the performer's page hold, a section cut into several of them named once for each run. */
internal fun List<SongPiece>.toShownItems(): List<ShownItems> = fold(mutableListOf()) { shown, piece ->
    val last = shown.lastOrNull()
    if (last != null && last.section == piece.section && last.items.last + 1 == piece.items.first) {
        shown[shown.lastIndex] = last.copy(items = last.items.first..piece.items.last)
    } else {
        shown += ShownItems(section = piece.section, items = piece.items)
    }
    shown
}

/**
 * What of [chorded], the song with its chords, belongs on the page that shows [shown] of [bare], the same song as a reader
 * of the lyrics alone has it. The two hold the same sections under the same fold keys and the same sung lines in them, but
 * the lines and the sections that are nothing but chords are only in [chorded]: each of those goes with the sung line or the
 * section after it, which it leads into, or with the last one before it at the end, so that every one of them is on
 * exactly one page.
 */
internal fun shownWithChords(bare: List<RenderSection>, chorded: List<RenderSection>, shown: List<ShownItems>): List<ShownItems> {
    val places = chorded.withIndex().mapNotNull { (index, section) -> (section as? RenderSection.Lines)?.let { it.foldKey to index } }.toMap()
    val bareKeys = bare.mapNotNull { (it as? RenderSection.Lines)?.foldKey }.toSet()
    // A song of nothing but chords is a page with nothing on it to a performer who reads without them.
    if (bareKeys.isEmpty()) return chorded.mapIndexed { index, section -> ShownItems(index, section.allItems) }
    return shown.flatMap { part ->
        val section = bare.getOrNull(part.section) as? RenderSection.Lines ?: return@flatMap emptyList()
        val index = places[section.foldKey] ?: return@flatMap emptyList()
        val items = itemsWithChords(section, chorded[index] as RenderSection.Lines, part.items)
        val isFromStart = part.items.first <= 0
        // What stands between the section before this one and this one, which only a player reads.
        val leading = if (isFromStart) (index - 1 downTo 0).takeWhile { !chorded[it].isIn(bareKeys) }.reversed() else emptyList()
        val isLast = part.items.last >= section.itemCount - 1 && (index + 1..chorded.lastIndex).none { chorded[it].isIn(bareKeys) }
        val trailing = if (isLast) (index + 1..chorded.lastIndex).toList() else emptyList()
        leading.map { ShownItems(it, chorded[it].allItems) } + ShownItems(index, items) + trailing.map { ShownItems(it, chorded[it].allItems) }
    }
}

/**
 * Where [place] of [bare] is in [chorded], as [shownWithChords] has it: at the same sung line of the same section, or for a
 * place that is no part of a section, at the next one. Null where the song without its chords has no section.
 */
internal fun placeWithChords(bare: List<RenderSection>, chorded: List<RenderSection>, place: SongPlace): SongPlace? {
    val isInSection = bare.getOrNull(place.section) is RenderSection.Lines
    val index = (place.section..bare.lastIndex).firstOrNull { bare[it] is RenderSection.Lines } ?: bare.indexOfLast { it is RenderSection.Lines }
    val section = bare.getOrNull(index) as? RenderSection.Lines ?: return null
    val source = chorded.indexOfFirst { (it as? RenderSection.Lines)?.foldKey == section.foldKey }.takeIf { it >= 0 } ?: return null
    val item = place.item?.let { placed ->
        val sung = (chorded[source] as RenderSection.Lines).sectionItems.withIndex().filter { it.value.isSung }.map { it.index }
        val before = if (isInSection) section.sectionItems.take(placed).count { it.isSung } else 0
        sung.getOrNull(before) ?: sung.lastOrNull() ?: 0
    }
    return SongPlace(section = source, item = item)
}

/**
 * The index in [other], the same song laid out with or without some of its sections, of the section of index [index] of
 * these: the nearest one after it where [other] has none of it, else the nearest before. Null where it has no section.
 */
internal fun List<RenderSection>.sectionIn(other: List<RenderSection>, index: Int): Int? {
    if (this === other) return index
    val places = other.withIndex().mapNotNull { (place, section) -> (section as? RenderSection.Lines)?.let { it.foldKey to place } }.toMap()
    val placeOf = { at: Int -> (getOrNull(at) as? RenderSection.Lines)?.let { places[it.foldKey] } }
    return (index..lastIndex).firstNotNullOfOrNull(placeOf) ?: (index - 1 downTo 0).firstNotNullOfOrNull(placeOf)
}

/** The items of [chorded] that go with [items] of [bare], the same section without its chords. */
private fun itemsWithChords(bare: RenderSection.Lines, chorded: RenderSection.Lines, items: IntRange): IntRange {
    val sung = chorded.sectionItems.indices.filter { chorded.sectionItems[it].isSung }
    val before = (0 until items.first.coerceAtMost(bare.itemCount)).count { bare.sectionItems[it].isSung }
    val shown = items.count { bare.sectionItems.getOrNull(it)?.isSung == true }
    val first = if (before == 0) 0 else (sung.getOrNull(before - 1) ?: chorded.itemCount) + 1
    val last = if (before + shown >= sung.size) chorded.itemCount - 1 else sung.getOrNull(before + shown - 1) ?: -1
    return first..last
}

private fun RenderSection.isIn(foldKeys: Set<String>) = this is RenderSection.Lines && foldKey in foldKeys

private val RenderSection.allItems get() = 0 until ((this as? RenderSection.Lines)?.itemCount ?: 1)

private val SectionItem.isSung get() = ((this as? SectionItem.Line)?.line as? ChordProLine.Lyrics)?.text?.isNotBlank() == true
