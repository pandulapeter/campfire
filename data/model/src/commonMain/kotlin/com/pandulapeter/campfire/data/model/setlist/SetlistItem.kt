/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.setlist

import com.pandulapeter.campfire.data.model.library.LibraryFiles

/**
 * One row of a setlist in the order it is played: a song, or a break between two. [Setlist] keeps the breaks on the song
 * after them, as its file does, so everything that takes a song out or moves a row goes through [items] and [withItems],
 * which hand the breaks of a song that left to the one after it.
 */
sealed interface SetlistItem {

    /**
     * What a list of rows tells them apart by, unique within a setlist: a song's file name, and for a break what it says and
     * which of the breaks saying the same it is, so that nothing is written in the file to name it.
     */
    val id: String

    /** [entry] holds no breaks here: those before it are items of their own. */
    data class Song(val entry: Setlist.Entry) : SetlistItem {
        override val id get() = entry.songFileName
    }

    data class Break(val setlistBreak: Setlist.Break, private val occurrence: Int) : SetlistItem {
        override val id get() = "$ID_PREFIX$occurrence:${setlistBreak.length?.inWholeSeconds ?: ""}:${setlistBreak.title}"
    }

    private companion object {
        /** Holds characters no file name of a song can. */
        const val ID_PREFIX = "//break:"
    }
}

/** The songs and the breaks of the setlist, in the order they are played. */
val Setlist.items: List<SetlistItem> get() = setlistItemsOf(entries, closingBreaks)

/** How many [items] the setlist has. */
val Setlist.itemCount: Int get() = entries.sumOf { it.breaks.size + 1 } + closingBreaks.size

/** [Setlist.items] of a setlist of [entries] and [closingBreaks]. */
fun setlistItemsOf(entries: List<Setlist.Entry>, closingBreaks: List<Setlist.Break> = emptyList()): List<SetlistItem> {
    val occurrences = mutableMapOf<Setlist.Break, Int>()
    fun itemOf(setlistBreak: Setlist.Break): SetlistItem {
        // Counted without the members this version does not know, which the id does not say either.
        val counted = setlistBreak.copy(unknownFields = "")
        val occurrence = occurrences[counted] ?: 0
        occurrences[counted] = occurrence + 1
        return SetlistItem.Break(setlistBreak, occurrence)
    }
    return entries.flatMap { entry -> entry.breaks.map(::itemOf) + SetlistItem.Song(entry.copy(breaks = emptyList())) } + closingBreaks.map(::itemOf)
}

/** The songs of [items], each holding the breaks before it. */
fun setlistEntriesOf(items: List<SetlistItem>): List<Setlist.Entry> = entriesAndClosingBreaksOf(items).first

/** The setlist playing [items], each break kept on the song after it, and those after the last song as the closing ones. */
fun Setlist.withItems(items: List<SetlistItem>): Setlist =
    entriesAndClosingBreaksOf(items).let { (entries, closingBreaks) -> copy(entries = entries, closingBreaks = closingBreaks) }

private fun entriesAndClosingBreaksOf(items: List<SetlistItem>): Pair<List<Setlist.Entry>, List<Setlist.Break>> {
    val entries = mutableListOf<Setlist.Entry>()
    var breaks = emptyList<Setlist.Break>()
    items.forEach { item ->
        when (item) {
            is SetlistItem.Break -> breaks = breaks + item.setlistBreak
            is SetlistItem.Song -> {
                entries += item.entry.copy(breaks = breaks)
                breaks = emptyList()
            }
        }
    }
    return entries to breaks
}

/** The setlist without the songs that are not [isKept], the breaks before them staying where they stood. */
fun Setlist.keepingSongs(isKept: (Setlist.Entry) -> Boolean): Setlist {
    val kept = items.filter { it !is SetlistItem.Song || isKept(it.entry) }
    return if (kept.count { it is SetlistItem.Song } == entries.size) this else withItems(kept)
}

/** The setlist naming each song once, by its first mention as [keyOf] tells them apart. */
fun Setlist.withDistinctSongs(keyOf: (Setlist.Entry) -> String = { it.songFileName }): Setlist {
    val seen = hashSetOf<String>()
    return keepingSongs { seen.add(keyOf(it)) }
}

/** The setlist with [added] after everything it holds, its closing breaks included, which then stand before the first of them. */
fun Setlist.withSongsAtEnd(added: List<Setlist.Entry>): Setlist = withItems(items + added.map { SetlistItem.Song(it) })

/** The setlist with [setlistBreak] after the row [itemId] ([SetlistItem.id]), or at its end where that is null or has left the setlist. */
fun Setlist.withBreakAfter(itemId: String?, setlistBreak: Setlist.Break): Setlist {
    val items = items
    val index = itemId?.let { id -> items.indexOfFirst { it.key == keyOf(id) } } ?: -1
    return withItems(items.toMutableList().apply { add(if (index < 0) size else index + 1, SetlistItem.Break(setlistBreak, occurrence = 0)) })
}

/** The setlist with its break [itemId] made [transform]'s, or taken out where that is null; null where it has no such break. */
fun Setlist.withBreakChanged(itemId: String, transform: (Setlist.Break) -> Setlist.Break?): Setlist? {
    val items = items
    if (items.none { it is SetlistItem.Break && it.id == itemId }) return null
    return withItems(
        items.mapNotNull { item ->
            if (item is SetlistItem.Break && item.id == itemId) transform(item.setlistBreak)?.let { item.copy(setlistBreak = it) } else item
        },
    )
}

/**
 * The setlist with its rows in the order of [itemIds], the ids a screen was showing ([SetlistItem.id]), which another write may have
 * overtaken by now: the rows named are dealt back into the slots they hold, so one that reached the file meanwhile keeps its place,
 * and a name of one that left is passed over.
 */
fun Setlist.withItemOrder(itemIds: List<String>): Setlist {
    val items = items
    val itemsByKey = items.associateBy { it.key }
    val keys = itemIds.mapTo(linkedSetOf()) { keyOf(it) }
    val reordered = keys.mapNotNull { itemsByKey[it] }.iterator()
    return withItems(items.map { if (it.key in keys && reordered.hasNext()) reordered.next() else it })
}

/** A song's id told apart as its file is, whatever case and Unicode form names it. */
private val SetlistItem.key get() = if (this is SetlistItem.Song) LibraryFiles.identityKey(id) else id

private fun keyOf(id: String) = if (id.startsWith("//")) id else LibraryFiles.identityKey(id)
