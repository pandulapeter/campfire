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

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.ui.unit.Dp
import com.pandulapeter.campfire.data.model.follow.FollowedLink
import com.pandulapeter.campfire.presentation.ui.components.actions.SetlistActionHandler
import com.pandulapeter.campfire.presentation.ui.components.appBar.AppBarOverlap
import com.pandulapeter.campfire.presentation.ui.components.list.FastScrollerColumn
import com.pandulapeter.campfire.presentation.ui.components.list.ListTopFade
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.state.setlists.SetlistWithSongs
import kotlinx.coroutines.CoroutineScope
import kotlinx.datetime.LocalDate

/**
 * A setlist's header and the summary under it in [SetlistList], which read as one row: a click anywhere on either opens
 * or folds the setlist, and a press or the pointer on either lights both up in one shape, through the press they share
 * ([shared]), which the header draws; a right click on either opens the header's menu.
 *
 * @param isExpanded As [setlistHeader] takes it; the summary takes the click only where it folds the setlist.
 */
internal fun LazyGridScope.setlistHeading(
    setlistWithSongs: SetlistWithSongs,
    isShared: Boolean,
    followedLink: FollowedLink?,
    isOpen: Boolean,
    isExpanded: Boolean?,
    onToggle: () -> Unit,
    shared: SetlistHeadingShared,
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
    onReorderingSetlistChanged: (String?) -> Unit,
    appBarOverlap: () -> AppBarOverlap,
    topFade: ListTopFade,
    today: () -> LocalDate,
    dialogHost: DialogHost,
    contentPadding: PaddingValues,
    scrollerColumn: FastScrollerColumn,
) {
    setlistHeader(
        setlistWithSongs = setlistWithSongs,
        isShared = isShared,
        followedLink = followedLink,
        listState = listState,
        hasLoadedLibrary = hasLoadedLibrary,
        isReordering = isReordering,
        headerEndPadding = headerEndPadding,
        coroutineScope = coroutineScope,
        isPerformanceModeEnabled = isPerformanceModeEnabled,
        setlistActions = setlistActions,
        reorderingSetlistFileName = reorderingSetlistFileName,
        exportShortcutFileName = exportShortcutFileName,
        folding = folding,
        isExpanded = isExpanded,
        onToggle = onToggle,
        interactionSource = shared.press,
        menuState = shared.menu,
        onReorderingSetlistChanged = onReorderingSetlistChanged,
        appBarOverlap = appBarOverlap,
    )
    setlistSummary(
        setlistWithSongs = setlistWithSongs,
        followedLink = followedLink,
        isOpen = isOpen,
        isExpanded = isExpanded,
        onToggle = onToggle,
        interactionSource = shared.press,
        menuState = shared.menu,
        listState = listState,
        hasLoadedLibrary = hasLoadedLibrary,
        topFade = topFade,
        today = today,
        isPerformanceModeEnabled = isPerformanceModeEnabled,
        dialogHost = dialogHost,
        contentPadding = contentPadding,
        scrollerColumn = scrollerColumn,
        folding = folding,
    )
}
