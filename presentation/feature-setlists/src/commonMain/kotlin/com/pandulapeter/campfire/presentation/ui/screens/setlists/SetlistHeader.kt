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

import com.pandulapeter.campfire.presentation.ui.components.list.onContextClick
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenuState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_archive
import com.pandulapeter.campfire.presentation.resources.setlists_archived
import com.pandulapeter.campfire.presentation.ui.components.actions.SetlistActionHandler
import com.pandulapeter.campfire.presentation.ui.components.actions.SetlistActions
import com.pandulapeter.campfire.presentation.ui.components.appBar.AppBarOverlap
import com.pandulapeter.campfire.presentation.ui.components.list.SectionHeader
import com.pandulapeter.campfire.presentation.ui.components.list.animateScrollToHeader
import com.pandulapeter.campfire.presentation.ui.components.list.isScrolledPastHeader
import com.pandulapeter.campfire.presentation.ui.components.list.listItemAnimation
import com.pandulapeter.campfire.presentation.ui.components.list.pinnedItemAnimation
import com.pandulapeter.campfire.presentation.ui.components.list.pinnedOverList
import com.pandulapeter.campfire.presentation.ui.components.list.heldAtTopWhilePulled
import com.pandulapeter.campfire.presentation.ui.components.list.rememberSectionHeaderState
import com.pandulapeter.campfire.presentation.ui.state.setlists.SetlistWithSongs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource

/**
 * The pinned header of a setlist in [SetlistList], with the setlist's menu outside performance mode.
 *
 * @param isExpanded Whether the setlist is the open one, where a click opens or folds it ([onToggle]); null where it is
 *   always open (listed alone, reordered, or in read only mode) and a click scrolls to it.
 */
internal fun LazyGridScope.setlistHeader(
    setlistWithSongs: SetlistWithSongs,
    listState: LazyGridState,
    hasLoadedLibrary: Boolean,
    isReordering: Boolean,
    headerEndPadding: () -> Dp,
    coroutineScope: CoroutineScope,
    isPerformanceModeEnabled: Boolean,
    setlistActions: SetlistActionHandler,
    reorderingSetlistFileName: String?,
    exportShortcutFileName: String?,
    folding: SetlistFolding,
    isExpanded: Boolean?,
    onToggle: () -> Unit,
    interactionSource: MutableInteractionSource,
    menuState: OverflowMenuState,
    onReorderingSetlistChanged: (String?) -> Unit,
    appBarOverlap: () -> AppBarOverlap,
) = stickyHeader(
    key = SetlistItemKey.header(setlistWithSongs.setlist.fileName),
    contentType = SetlistItemKey.HEADER_CONTENT_TYPE,
) { headerIndex ->
    val headerState = rememberSectionHeaderState(listState, headerIndex, continuationContentType = SetlistItemKey.SUMMARY_CONTENT_TYPE)
    // Only below the pinned place, whose header a placement animation would leave displaced (pinnedItemAnimation).
    val isBelowPinnedPlace by remember(listState, headerIndex) { derivedStateOf { headerIndex > listState.firstVisibleItemIndex } }
    // The open setlist read from inside it: a click goes to its top rather than folding it ([SetlistFolding.toggle]).
    val isScrolledPast by remember(listState, headerIndex) { derivedStateOf { listState.isScrolledPastHeader(headerIndex) } }
    val scrollToHeader: () -> Unit = { coroutineScope.launch { listState.animateScrollToHeader(headerIndex) } }
    SectionHeader(
        modifier = Modifier.pinnedOverList().then(
            if (folding.isStaging && isBelowPinnedPlace) listItemAnimation(listState, hasLoadedLibrary) else pinnedItemAnimation(listState, hasLoadedLibrary),
        ).heldAtTopWhilePulled(headerIndex).onContextClick(if (isPerformanceModeEnabled) null else menuState::open),
        state = { headerState.value },
        // The card fade and animated placement can settle on different frames near the top.
        // Keep the pinned row opaque throughout reordering.
        backgroundColor = if (isReordering) MaterialTheme.colorScheme.background else Color.Transparent,
        endPadding = headerEndPadding,
        text = setlistWithSongs.setlist.title,
        // A setlist is only ever on this screen archived because the filter was asked to show them,
        // so the mark is what tells it from the ones still in use.
        icon = if (setlistWithSongs.setlist.isArchived) painterResource(Res.drawable.ic_archive) else null,
        iconContentDescription = stringResource(Res.string.setlists_archived),
        onClick = if (isExpanded == null) scrollToHeader else onToggle,
        isExpanded = isExpanded,
        isChevronShown = !(isExpanded == true && isScrolledPast),
        interactionSource = interactionSource,
        action = if (isPerformanceModeEnabled) null else {
            { actionModifier, buttonModifier ->
                SetlistActions(
                    modifier = actionModifier,
                    buttonModifier = buttonModifier,
                    actions = setlistActions,
                    setlist = setlistWithSongs.setlist,
                    state = menuState,
                    isReordering = isReordering && reorderingSetlistFileName == setlistWithSongs.setlist.fileName,
                    isExportShortcut = exportShortcutFileName == setlistWithSongs.setlist.fileName,
                    onReorder = if (setlistWithSongs.entries.size > 1) {
                        {
                            onReorderingSetlistChanged(
                                if (reorderingSetlistFileName == setlistWithSongs.setlist.fileName) null
                                else setlistWithSongs.setlist.fileName,
                            )
                        }
                    } else null,
                )
            }
        },
        opacity = { if (headerState.value.visibleFraction < 1f) 0f else 1f },
        appBarOverlap = appBarOverlap,
    )
}
