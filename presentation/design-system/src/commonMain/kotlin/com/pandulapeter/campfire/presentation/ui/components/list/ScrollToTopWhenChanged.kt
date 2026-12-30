/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.list

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import kotlinx.coroutines.flow.dropWhile

/**
 * Scrolls a list back to the top whenever [topKey] changes - which is where its search and its sorting go - and keeps
 * the change of [contents] that follows it animated. A change of [key] alone - a filter, which only takes rows out of
 * the list or puts them back - leaves the list on the row it was reading, which the grid follows by its key.
 *
 * A lazy grid holds on to the key of its first visible item across a change of its contents, and a list that grows
 * has that item further down than it was: a filter taken off puts the songs it hid above the row at the top, and the
 * grid follows that row to its new index. Going back to the top from there is a jump to a different position, which
 * the grid answers by forgetting where every item was, so nothing slides out of the way and nothing fades in - the
 * rows are simply there. A list that is narrowed never runs into it, since the rows it keeps only ever move up.
 *
 * The position is therefore asked for by index, in the very composition the new contents arrive in, before the grid
 * measures them. That can be several frames after [key] changed, since the list is worked out outside the
 * composition, so every change of [contents] is held that way until the list is next scrolled - which is also where
 * holding it by index stops being right, and the grid goes back to following its first visible row through an edit.
 * The keys last seen are saved, so that coming back from another screen keeps the restored position rather than jumping
 * to the top.
 *
 * While the list [isLoading], the position it was composed with is asked for again with every change of [contents], and
 * once more as the loading ends: a process the system ended is started again on the position it was left at, which a
 * list still short of it would be cut back from, and the first read publishes a batch at a time in the order the files
 * are listed rather than the order they are sorted in, so the grid would follow its first row down and open the app on a
 * list already scrolled. A scroll, a change of [topKey], or anything else that has moved the list on ends that, and a scroll
 * that ends at the very top holds the top from there.
 *
 * A change of [key] that was asked for from a row of the list itself - a tag on a song, which narrows the list to the
 * songs carrying it - leaves that row where it was instead, since the row is what the user was looking at and it is
 * still in the list the change leads to. The row is put in [anchor] before the change is made, and the position is
 * asked for once the contents it changes arrive: by the row's new index, with the offset it had on screen, which the
 * grid honors as far as there is list above the row to fill it with and stops at the top where there is not. That
 * is a jump to a different position, so the grid animates none of it, and [anchor] narrates the change instead (see
 * [anchoredTransition]).
 *
 * @param key What the list was put together for, null while it has not been put together yet, which is no change of it.
 * @param isLoading Whether the list is not whole yet: the library being read for the first time, or a placeholder still
 * standing in for the rows.
 * @param contents What the grid is built from, compared by identity: a new instance is a change of the list. Where an
 * [anchor] is passed, a value that changes with [key] and carries it, so that the two arrive in one composition: the
 * anchor is only consumed by a change of [contents], and a key that changed without one - a filter that leaves the
 * list as it was - would leave the row pending until the list next changes for some unrelated reason.
 * @param itemIndex The index of the item with the given key in [contents], or null where it holds no such item.
 * @param topKey The part of [key] whose change sends the list to the top, all of it by default.
 * @param topIndex Where the top is that a change of [topKey] sends the list to, asked once per change in the
 * composition the new contents arrive in: the first item unless the list says otherwise.
 */
@Composable
fun ScrollToTopWhenChanged(
    listState: LazyGridState,
    key: String?,
    isLoading: Boolean,
    contents: Any?,
    anchor: ListAnchor? = null,
    itemIndex: (Any) -> Int? = { null },
    topKey: String? = key,
    scrollToTopOnKeyChange: Boolean = true,
    topIndex: () -> Int = { 0 },
) {
    var lastKey by rememberSaveable { mutableStateOf(key) }
    var lastTopKey by rememberSaveable { mutableStateOf(topKey) }
    val held = remember { HeldPosition(contents = contents, awaited = if (isLoading) listState.itemPosition else null) }
    val isStillLoading by rememberUpdatedState(isLoading)
    val coroutineScope = rememberCoroutineScope()
    // A side effect rather than a launched one, because it runs before the grid measures what this composition gave
    // it: a request made a frame later would come after the grid had already followed its first row down.
    SideEffect {
        val hasKeyChanged = key != null && lastKey != null && key != lastKey
        val shouldScrollToTop = topKey != null && lastTopKey != null && topKey != lastTopKey && scrollToTopOnKeyChange
        if (key != null) lastKey = key
        if (topKey != null) lastTopKey = topKey
        if (shouldScrollToTop || held.awaited.let { it != null && listState.firstVisibleItemIndex > it.index }) held.awaited = null
        if (hasKeyChanged) {
            // Not holding lets the grid retain its visible item by key, which is where a filter leaves the list.
            held.isHolding = shouldScrollToTop
            held.anchoredItem = anchor?.take()
        }
        val anchoredItem = held.anchoredItem
        if (anchoredItem != null) {
            if (contents !== held.contents) {
                held.anchoredItem = null
                held.awaited = null
                val index = itemIndex(anchoredItem.key)
                if (index == null) {
                    listState.requestScrollToItem(0)
                } else {
                    listState.requestScrollToItem(index = index, scrollOffset = -anchoredItem.offset)
                    anchor?.animateFrom(
                        listState = listState,
                        visibleOffsets = anchoredItem.visibleOffsets,
                        coroutineScope = coroutineScope,
                        listedAfter = { key -> itemIndex(key) != null },
                    )
                }
            }
        } else if (shouldScrollToTop) {
            listState.requestScrollToItem(topIndex())
        } else if (!listState.isScrollInProgress && (held.awaited != null || held.isHolding && contents !== held.contents)) {
            val position = held.awaited ?: listState.itemPosition
            listState.requestScrollToItem(index = position.index, scrollOffset = position.offset)
        }
        if (!isLoading && held.awaited != null) {
            // A list opened at its top stays there until it is scrolled, one further down follows its first visible row.
            held.isHolding = held.awaited == ItemPosition.Top
            held.awaited = null
        }
        held.contents = contents
    }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.dropWhile { !it }.collect { isScrolling ->
            if (!isScrolling) {
                // Left at its top while more of it is still to come, the list stays there, as one opened there does.
                if (isStillLoading && listState.itemPosition == ItemPosition.Top) held.awaited = ItemPosition.Top
                return@collect
            }
            held.isHolding = false
            held.awaited = null
            // A list scrolled before the change arrived has moved on from the row, and bringing it back would undo
            // the scroll.
            held.anchoredItem = null
            anchor?.stopTransition()
        }
    }
}

/** What [ScrollToTopWhenChanged] remembers between compositions, none of which is ever drawn. */
private class HeldPosition(var contents: Any?, var awaited: ItemPosition?) {
    var isHolding = false
    var anchoredItem: AnchoredItem? = null
}

private data class ItemPosition(val index: Int, val offset: Int) {
    companion object {
        val Top = ItemPosition(index = 0, offset = 0)
    }
}

/** Read without observing it, which would compose the list again with every scrolled pixel. */
private val LazyGridState.itemPosition
    get() = Snapshot.withoutReadObservation { ItemPosition(index = firstVisibleItemIndex, offset = firstVisibleItemScrollOffset) }
