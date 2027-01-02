/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.setlists

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.setlist.SetlistItem
import com.pandulapeter.campfire.data.model.setlist.itemCount
import com.pandulapeter.campfire.data.model.setlist.items
import com.pandulapeter.campfire.data.model.setlist.withItemOrder
import com.pandulapeter.campfire.presentation.ui.state.setlists.SetlistWithSongs

/**
 * One setlist's rows in the order they are drawn, which is the order a drag in flight has put them in rather than
 * the setlist's own ([dragOrder], by `SetlistItem.id`). Each song takes the number of the place it now has among the songs, a break
 * taking none, so that the rows a drag passes are renumbered as it passes them, and the numbers do not change again when
 * `SetlistsController.reorderSetlist` writes the same order to the file.
 */
internal fun SetlistWithSongs.rows(dragOrder: List<String>?): List<SetlistRow> {
    val items = setlist.items
    val ordered = if (dragOrder == null) items else items.associateBy { it.id }.let { byId -> dragOrder.mapNotNull { byId[it] } }
    val entriesBySongFileName = entries.associateBy { it.songFileName }
    var songCount = 0
    var songsSinceBreak = 0
    return ordered.mapNotNull { item ->
        when (item) {
            is SetlistItem.Break -> SetlistRow.Break(id = item.id, setlistBreak = item.setlistBreak).also { songsSinceBreak = 0 }
            is SetlistItem.Song -> entriesBySongFileName[item.id]?.let { entry ->
                SetlistRow.Song(entry = entry, index = songCount++, note = item.entry.note, gridIndex = songsSinceBreak++)
            }
        }
    }
}

/** A [SetlistRowsCache] that holds rows only for [setlists], the ones listed now. */
@Composable
internal fun rememberSetlistRowsCache(setlists: List<SetlistWithSongs>) = remember { SetlistRowsCache() }.also { it.retainOnly(setlists) }

/** Keeps unchanged setlists' row objects through each drag update. */
internal class SetlistRowsCache {
    private val cached = mutableMapOf<String, CachedRows>()

    fun retainOnly(setlists: List<SetlistWithSongs>) {
        cached.keys.retainAll(setlists.mapTo(mutableSetOf()) { it.setlist.fileName })
    }

    fun rowsFor(setlist: SetlistWithSongs, draggedSetlist: DraggedSetlist?): SetlistRows {
        val dragOrder = draggedSetlist?.takeIf { it.setlistFileName == setlist.setlist.fileName }?.itemIds
        val previous = cached[setlist.setlist.fileName]
        if (previous != null && previous.setlist === setlist && previous.dragOrder == dragOrder) return previous.rows

        val rows = setlist.rows(dragOrder)
        val result = SetlistRows(rows = rows, itemIds = rows.map { it.id })
        cached[setlist.setlist.fileName] = CachedRows(setlist = setlist, dragOrder = dragOrder, rows = result)
        return result
    }

    private class CachedRows(
        val setlist: SetlistWithSongs,
        val dragOrder: List<String>?,
        val rows: SetlistRows,
    )
}

internal class SetlistRows(
    val rows: List<SetlistRow>,
    val itemIds: List<String>,
)

/** One row of a setlist as it is drawn, known by its `SetlistItem.id`. */
internal sealed interface SetlistRow {

    val id: String

    /**
     * A song of the setlist, with the [note] on its place there.
     *
     * @param index The place it has among the songs right now.
     * @param gridIndex The same since the break before it, which takes a line of the grid's whole width: what its column is told by.
     */
    data class Song(val entry: SetlistWithSongs.Entry, val index: Int, val note: String, val gridIndex: Int) : SetlistRow {
        override val id get() = entry.songFileName
    }

    data class Break(override val id: String, val setlistBreak: Setlist.Break) : SetlistRow
}

/** The rows of one setlist (`SetlistItem.id`) in the order a drag has put them, which nothing outside this screen knows about yet. */
internal data class DraggedSetlist(
    val setlistFileName: String,
    val itemIds: List<String>,
)

/**
 * The index the grid holds a setlist's header at, counted the way [SetlistList] emits the items of the setlists before
 * it: each one's header and summary, and only for the open one ([openFileName]) its rows and the button that adds songs
 * to it, which read only mode ([isPerformanceModeEnabled], off whenever a setlist is being reordered) does not offer
 * ([hasChooseSongs]).
 */
internal fun List<SetlistWithSongs>.headerIndexOf(setlistFileName: String?, openFileName: String?, isPerformanceModeEnabled: Boolean = false): Int? {
    var index = 0
    forEach { setlistWithSongs ->
        if (setlistWithSongs.setlist.fileName == setlistFileName) return index
        val isOpen = setlistWithSongs.setlist.fileName == openFileName
        index += 1 + (if (setlistWithSongs.hasSummary(isOpen)) 1 else 0) +
            if (isOpen) setlistWithSongs.setlist.itemCount + (if (setlistWithSongs.hasChooseSongs(isPerformanceModeEnabled)) 1 else 0) else 0
    }
    return null
}

/**
 * Whether the open setlist's rows end in an item for the way to more songs: not in read only mode, nor in a followed one,
 * whose songs are its sender's to choose.
 */
internal fun SetlistWithSongs.hasChooseSongs(isPerformanceModeEnabled: Boolean) = !isPerformanceModeEnabled && !isFollowed

/** Swap the row at [from] with its neighbor in the already checked direction. */
internal fun List<String>.movedOnePlace(from: Int, by: Int): List<String> {
    val result = toMutableList()
    val to = from + by
    val neighbor = result[to]
    result[to] = result[from]
    result[from] = neighbor
    return result
}

/** Whether the setlist is of a followed link, and so its sender's to change. */
internal val SetlistWithSongs.isFollowed get() = FollowedName.isFollowed(setlist.fileName)

/** Whether what the setlist holds cannot be changed here: an archived one until it is taken out again, a followed one at all. */
internal val SetlistWithSongs.isContentLocked get() = setlist.isArchived || isFollowed

/** Whether a setlist's songs and breaks can be put in another order: one that is locked cannot, and one row has none. */
internal val SetlistWithSongs.canReorder get() = !isContentLocked && setlist.itemCount > 1

/**
 * The order a drag's move from [from] to [to] leaves the rows in, taken from the order the drag has put this setlist in
 * already or else from [setlists]; null for a move that changes nothing, since rows can only be reordered within their
 * own setlist.
 */
internal fun DraggedSetlist?.afterMove(from: SetlistItemKey, to: SetlistItemKey, setlists: List<SetlistWithSongs>): DraggedSetlist? {
    val setlistFileName = from.setlistFileName ?: return null
    val fromId = from.itemId ?: return null
    val toId = to.itemId ?: return null
    if (setlistFileName != to.setlistFileName) return null
    val itemIds = this?.takeIf { it.setlistFileName == setlistFileName }?.itemIds
        ?: setlists.firstOrNull { it.setlist.fileName == setlistFileName }?.setlist?.items?.map { it.id }
        ?: return null
    return DraggedSetlist(
        setlistFileName = setlistFileName,
        itemIds = itemIds.toMutableList().apply {
            val fromIndex = indexOf(fromId)
            val toIndex = indexOf(toId)
            if (fromIndex >= 0 && toIndex >= 0) add(toIndex, removeAt(fromIndex))
        },
    )
}

/**
 * Whether the drawn order can be given up for [setlist], the dragged one as the library has it now: once the library
 * agrees with it, and just as readily when the setlist turns out to hold different rows than the drag was working
 * from, when it has gone or when it has been archived, since an archived setlist is never reordered. Agreeing is
 * the order changing nothing rather than naming the same ids: two breaks that read the same swap theirs as they swap places,
 * which is not for the row still under the finger ([isDragging]) to follow.
 */
internal fun DraggedSetlist.isSettledBy(setlist: SetlistWithSongs?, isDragging: Boolean): Boolean {
    if (setlist == null || setlist.setlist.isArchived) return true
    val libraryOrder = setlist.setlist.items.map { it.id }
    if (libraryOrder == itemIds || libraryOrder.toSet() != itemIds.toSet()) return true
    return !isDragging && setlist.setlist.withItemOrder(itemIds).items.map { it.id } == libraryOrder
}
