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

import com.pandulapeter.campfire.data.model.follow.FollowedLink
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import com.pandulapeter.campfire.presentation.ui.components.appBar.AppBarOverlap
import com.pandulapeter.campfire.presentation.ui.components.list.SectionHeader
import com.pandulapeter.campfire.presentation.ui.components.list.SectionHeaderState
import com.pandulapeter.campfire.presentation.ui.components.actions.SetlistActionHandler
import com.pandulapeter.campfire.presentation.ui.components.actions.SetlistActions
import com.pandulapeter.campfire.presentation.ui.components.list.pushedSectionHeader
import com.pandulapeter.campfire.presentation.ui.components.list.pushedSectionHeaderPlacement
import com.pandulapeter.campfire.presentation.ui.components.list.fadingUpUnderStatusBar
import com.pandulapeter.campfire.presentation.ui.state.setlists.SetlistWithSongs

/**
 * The outgoing setlist header, drawn over the grid while the next one pushes it up. A composable of its own for the
 * reason the songs screen's is: the push restarts nothing but it, and it only once per setlist.
 */
@Composable
internal fun PushedSetlistHeader(
    setlistActions: SetlistActionHandler,
    listState: LazyGridState,
    setlistsWithSongs: List<SetlistWithSongs>,
    shownOpenFileName: String?,
    sharedSetlistKeys: Set<String>,
    followedLinks: Map<String, FollowedLink>,
    contentPadding: PaddingValues,
    endPadding: () -> Dp,
    isPerformanceModeEnabled: Boolean,
    reorderingSetlistFileName: String?,
    appBarOverlap: () -> AppBarOverlap,
) {
    val pushed = pushedSectionHeader(listState, contentType = SetlistItemKey.HEADER_CONTENT_TYPE)
    val key by remember(pushed) { derivedStateOf { pushed.value?.key } }
    val setlistsByKey = remember(setlistsWithSongs) { setlistsWithSongs.associateBy { SetlistItemKey.header(it.setlist.fileName) } }
    val setlistWithSongs = key?.let { setlistsByKey[it] } ?: return
    val setlist = setlistWithSongs.setlist
    SectionHeader(
        modifier = Modifier.pushedSectionHeaderPlacement(pushed, contentPadding).fadingUpUnderStatusBar(pushed).clearAndSetSemantics {},
        text = setlist.title,
        // Pinned for as long as it is being pushed away: it keeps the width it had in the bar's place rather than
        // widening again as it leaves.
        state = { SectionHeaderState(visibleFraction = 1f, pinnedFraction = 1f) },
        endPadding = endPadding,
        marks = { SetlistMarks(isArchived = setlist.isArchived, isShared = LibraryFiles.identityKey(setlist.fileName) in sharedSetlistKeys, followedMark = followedLinks.linkOf(setlist)?.mark) },
        onClick = null,
        // The header it copies, chevron included, as [setlistHeader] decides it: the open one pushed away is scrolled
        // past, and shows none.
        isExpanded = (setlist.fileName == shownOpenFileName).takeIf { setlistsWithSongs.size > 1 && reorderingSetlistFileName == null && !isPerformanceModeEnabled },
        isChevronShown = setlist.fileName != shownOpenFileName,
        action = if (isPerformanceModeEnabled) null else {
            { actionModifier, _ ->
                SetlistActions(
                    modifier = actionModifier,
                    actions = setlistActions,
                    setlist = setlist,
                    isDecorative = true,
                    isReordering = reorderingSetlistFileName == setlist.fileName,
                    onReorder = if (setlistWithSongs.canReorder) ({}) else null,
                )
            }
        },
        appBarOverlap = appBarOverlap,
    )
}
