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

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.components.detectHeldDrag
import com.pandulapeter.campfire.presentation.ui.components.list.ListTopFade
import com.pandulapeter.campfire.presentation.ui.components.list.LocalStagedRemoval
import com.pandulapeter.campfire.presentation.ui.components.list.fadingUnderListTop
import com.pandulapeter.campfire.presentation.ui.components.list.listItemAnimation
import sh.calvin.reorderable.DragGestureDetector
import sh.calvin.reorderable.ReorderableCollectionItemScope
import sh.calvin.reorderable.ReorderableItem

/**
 * A row of a setlist as its card is drawn: [modifier] for the card, which places, fades, and lifts it, its [elevation] while it is
 * off the list ([isLifted]), and [handleModifier] for the grip that drags it.
 */
internal class SetlistRowCard(
    val modifier: Modifier,
    val handleModifier: Modifier,
    val isLifted: Boolean,
    val elevation: Dp,
)

/**
 * What every row of a setlist is held by, a song's or a break's: the grid's animations, the fades, and, while the setlist is in its
 * reorder mode, the lift of a drag ([reorder]).
 *
 * @param contentAlpha The fade of the setlist's rows as it folds away or opens ([SetlistFolding]), read while drawn.
 */
@Composable
internal fun LazyGridItemScope.SetlistRowFrame(
    key: SetlistItemKey,
    setlistFileName: String,
    isReordering: Boolean,
    isReorderable: Boolean,
    listState: LazyGridState,
    hasLoadedLibrary: Boolean,
    topFade: ListTopFade,
    cardPadding: PaddingValues,
    reorder: SetlistReorder,
    moves: SetlistRowMoves,
    contentAlpha: () -> Float,
    card: @Composable (SetlistRowCard) -> Unit,
) {
    val removal = LocalStagedRemoval.current
    val rowOffset = remember { DraggedRowOffset() }
    val onDragStarted: (Offset) -> Unit = { reorder.onDragStarted(setlistFileName, rowOffset) }
    val rowContent: @Composable (scope: ReorderableCollectionItemScope?, isBeingDragged: Boolean) -> Unit = { scope, isBeingDragged ->
        val rowModifier = moves.accessibilityActions()
            .graphicsLayer { alpha = contentAlpha() * removal.opacityOf(key.string.orEmpty()) }
            .fadingUnderListTop(fade = topFade, cardShape = MaterialTheme.shapes.medium, cardPadding = cardPadding)
        card(
            SetlistRowCard(
                modifier = if (scope == null) rowModifier else with(scope) {
                    rowModifier.then(rowOffset.rowModifier).draggableHandle(enabled = isReorderable, onDragStarted = onDragStarted, onDragStopped = reorder.onDragStopped, dragGestureDetector = longPressDetector)
                },
                handleModifier = if (isReorderable && scope != null) {
                    with(scope) { Modifier.draggableHandle(onDragStarted = onDragStarted, onDragStopped = reorder.onDragStopped, dragGestureDetector = pressDetector) }
                } else {
                    Modifier
                },
                isLifted = isBeingDragged,
                elevation = if (isReordering) animateDpAsState(if (isBeingDragged) 8.dp else 0.dp).value else 0.dp,
            ),
        )
    }
    // ReorderableItem's drag tracking, and the elevation and color it animates while a row is
    // lifted, are only paid for while reorder mode is on. Every row of every setlist is wrapped
    // until the grid has been narrowed to the one being reordered, which is what keeps the other
    // setlists' rows out of the drag's drop targets during the scroll that brings it to the top.
    // Outside the mode every row would otherwise carry an Animatable that never leaves its rest
    // value for as long as the row is on screen, which is the very per-row coroutine
    // draggedListItemContainerColor's own documentation says a list of this size cannot afford.
    if (isReordering) {
        ReorderableItem(
            state = reorder.reorderableState,
            key = key.string.orEmpty(),
            modifier = rowOffset.placeModifier,
            enabled = reorder.draggingSetlistFileName.let { it == null || it == setlistFileName },
            animateItemModifier = listItemAnimation(
                listState = listState,
                isEnabled = hasLoadedLibrary,
                isRearranging = reorder.isRearranging,
            ),
        ) { isBeingDragged -> rowContent(this, isBeingDragged) }
    } else {
        // On a box of its own, since the animation changes as a scroll starts and ends and would compose the card again.
        Box(modifier = listItemAnimation(listState = listState, isEnabled = hasLoadedLibrary)) { rowContent(null, false) }
    }
}

/** The library's own `Press` and `LongPress`, but for the list staying still under a finger held still ([detectHeldDrag]). */
private val pressDetector = heldDragDetector(isLongPress = false)
private val longPressDetector = heldDragDetector(isLongPress = true)

private fun heldDragDetector(isLongPress: Boolean) = DragGestureDetector { onDragStart, onDragEnd, onDragCancel, onDrag ->
    detectHeldDrag(isLongPress, onDragStart, onDragEnd, onDragCancel, onDrag)
}
