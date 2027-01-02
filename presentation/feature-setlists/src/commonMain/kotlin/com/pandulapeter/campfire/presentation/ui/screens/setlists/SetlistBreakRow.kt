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

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_coffee
import com.pandulapeter.campfire.presentation.ui.components.list.ListTopFade
import com.pandulapeter.campfire.presentation.ui.components.list.onContextClick
import com.pandulapeter.campfire.presentation.ui.components.menu.ActionsMenu
import com.pandulapeter.campfire.presentation.ui.components.menu.rememberOverflowMenuState
import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import com.pandulapeter.campfire.presentation.ui.components.songCard.CenteredSongCardContent
import com.pandulapeter.campfire.presentation.ui.components.songCard.draggedListItemContainerColor
import com.pandulapeter.campfire.presentation.ui.components.songCard.songCardPadding
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.platform.isDesktopPlatform
import com.pandulapeter.campfire.presentation.ui.state.setlists.SetlistWithSongs
import com.pandulapeter.campfire.presentation.ui.state.setlists.SetlistsController
import com.pandulapeter.campfire.presentation.ui.state.setlists.setlistBreakText
import org.jetbrains.compose.resources.painterResource

/**
 * A break of a setlist, the whole width of the list so that the songs around it read as two sets: what it is called and how long
 * it lasts, without a card of its own but while the setlist is in its reorder mode, where it is dragged as the songs are. Selecting
 * it opens its form where the setlist can be changed.
 *
 * @param isLastRow Whether the row is the last of its setlist, which leaves it no step down.
 * @param itemIds As [SetlistSongRow] takes them.
 */
@Composable
internal fun LazyGridItemScope.SetlistBreakRow(
    setlistsController: SetlistsController,
    dialogHost: DialogHost,
    setlistWithSongs: SetlistWithSongs,
    row: SetlistRow.Break,
    rowIndex: Int,
    isLastRow: Boolean,
    itemIds: () -> List<String>,
    listState: LazyGridState,
    hasLoadedLibrary: Boolean,
    topFade: ListTopFade,
    isReordering: Boolean,
    reorderingSetlistFileName: String?,
    isPerformanceModeEnabled: Boolean,
    reorder: SetlistReorder,
    contentAlpha: () -> Float,
) {
    val setlistFileName = setlistWithSongs.setlist.fileName
    val isEditable = !isPerformanceModeEnabled && !setlistWithSongs.isContentLocked
    val canMove = !isPerformanceModeEnabled && setlistWithSongs.canReorder
    val isReorderable = canMove && isReordering && reorderingSetlistFileName == setlistFileName
    // Above the frame, which composes the row anew whenever reorder mode starts or ends, as on a song's row.
    val handleVisibility = remember { MutableTransitionState(isReorderable) }.apply { targetState = isReorderable }
    val surfaceAlpha = animateFloatAsState(if (isReorderable) 1f else 0f)
    val menuState = rememberOverflowMenuState()
    val moves = rememberSetlistRowMoves(
        setlistsController = setlistsController,
        reorder = reorder,
        setlistFileName = setlistFileName,
        rowIndex = rowIndex,
        isLastRow = isLastRow,
        itemIds = itemIds,
        canMove = canMove,
        isReorderable = isReorderable,
    )
    val onEdit = { dialogHost.showDialog(DialogType.SetlistBreak(setlistFileName = setlistFileName, itemId = row.id, setlistBreak = row.setlistBreak)) }
    val cardPadding = songCardPadding(itemIndex = 0, columnCount = 1)
    SetlistRowFrame(
        key = SetlistItemKey(setlistFileName = setlistFileName, itemId = row.id),
        setlistFileName = setlistFileName,
        isReordering = isReordering,
        isReorderable = isReorderable,
        listState = listState,
        hasLoadedLibrary = hasLoadedLibrary,
        topFade = topFade,
        cardPadding = cardPadding,
        reorder = reorder,
        moves = moves,
        contentAlpha = contentAlpha,
    ) { card ->
        val containerColor = if (isReordering) draggedListItemContainerColor(card.isLifted) else MaterialTheme.colorScheme.surfaceContainerLow
        Surface(
            modifier = card.modifier.fillMaxWidth().padding(cardPadding),
            shape = MaterialTheme.shapes.medium,
            color = containerColor.copy(alpha = surfaceAlpha.value),
            shadowElevation = card.elevation,
        ) {
            CenteredSongCardContent(
                // A long press lifts the row in reorder mode, as it does a song's.
                modifier = if (!isEditable) Modifier else Modifier
                    .onContextClick(if (isReorderable) null else menuState::open)
                    .combinedClickable(onClick = onEdit, onLongClick = (menuState::open).takeUnless { isReorderable || isDesktopPlatform }),
                actions = if (isPerformanceModeEnabled) null else {
                    {
                        SetlistRowActions(hasActions = isEditable, handleVisibility = handleVisibility, handleModifier = card.handleModifier) {
                            ActionsMenu(state = menuState) {
                                setlistBreakActions(
                                    moves = moves,
                                    onEdit = onEdit,
                                    onRemove = { setlistsController.breakEditing.removeBreak(setlistFileName = setlistFileName, itemId = row.id) },
                                )
                            }
                        }
                    }
                },
                headlineContent = { SetlistBreakLabel(row.setlistBreak) },
                supportingContent = null,
            )
        }
    }
}

/** The mark of a break, its name, and its length, on one line while they fit. */
@Composable
private fun SetlistBreakLabel(setlistBreak: Setlist.Break) = Row(verticalAlignment = Alignment.CenterVertically) {
    Icon(
        modifier = Modifier.padding(start = 8.dp, end = 12.dp).size(20.dp),
        painter = painterResource(Res.drawable.ic_coffee),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
        text = setlistBreakText(setlistBreak),
        style = nameStyle(setlistBreak.title, MaterialTheme.typography.titleSmall),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}
