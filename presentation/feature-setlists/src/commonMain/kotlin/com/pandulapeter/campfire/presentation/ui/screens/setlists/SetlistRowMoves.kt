/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.setlists

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.setlists_move_down
import com.pandulapeter.campfire.presentation.resources.setlists_move_up
import com.pandulapeter.campfire.presentation.ui.state.setlists.SetlistsController

/**
 * How a setlist's row can be moved from its menu, each null where it cannot: [onReorder] starts the setlist's reorder
 * mode, where the row is dragged; [onMoveUp] and [onMoveDown] are the drag written as two steps, for whoever cannot drag:
 * a screen reader, a keyboard. Each of those is the same single write a finished drag makes.
 */
internal class SetlistRowMoves(
    val onReorder: (() -> Unit)?,
    val onMoveUp: (() -> Unit)?,
    val onMoveDown: (() -> Unit)?,
)

/**
 * The [SetlistRowMoves] of the row at [rowIndex] of the setlist [setlistFileName], none unless it [canMove]. The move
 * actions remain available while browsing: only drag gestures require the mode, which a row already in it
 * ([isReorderable]) does not offer.
 */
@Composable
internal fun rememberSetlistRowMoves(
    setlistsController: SetlistsController,
    reorder: SetlistReorder,
    setlistFileName: String,
    rowIndex: Int,
    isLastRow: Boolean,
    songFileNames: () -> List<String>,
    canMove: Boolean,
    isReorderable: Boolean,
): SetlistRowMoves {
    val onReorder: (() -> Unit)? = if (canMove && !isReorderable) {
        { reorder.startReordering(setlistFileName) }
    } else null
    val onMoveUp: (() -> Unit)? = if (canMove && rowIndex > 0) {
        { setlistsController.reorderSetlist(setlistFileName = setlistFileName, songFileNames = songFileNames().movedOnePlace(rowIndex, by = -1)) }
    } else null
    val onMoveDown: (() -> Unit)? = if (canMove && !isLastRow) {
        { setlistsController.reorderSetlist(setlistFileName = setlistFileName, songFileNames = songFileNames().movedOnePlace(rowIndex, by = 1)) }
    } else null
    return remember(onReorder, onMoveUp, onMoveDown) { SetlistRowMoves(onReorder = onReorder, onMoveUp = onMoveUp, onMoveDown = onMoveDown) }
}

/**
 * The drag written as two steps, for whoever cannot drag. Merged so that a missing song's row, which has no clickable of
 * its own, is still the one node a screen reader lands on; a present row is merged by its own click handling already.
 */
@Composable
internal fun SetlistRowMoves.accessibilityActions(): Modifier {
    val moveUpLabel = stringResource(Res.string.setlists_move_up)
    val moveDownLabel = stringResource(Res.string.setlists_move_down)
    return Modifier.semantics(mergeDescendants = true) {
        customActions = listOfNotNull(
            onMoveUp?.let { CustomAccessibilityAction(moveUpLabel) { it(); true } },
            onMoveDown?.let { CustomAccessibilityAction(moveDownLabel) { it(); true } },
        )
    }
}
