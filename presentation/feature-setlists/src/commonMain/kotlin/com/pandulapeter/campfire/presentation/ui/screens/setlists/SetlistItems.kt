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

import com.pandulapeter.campfire.data.model.follow.FollowedLink
import com.pandulapeter.campfire.presentation.ui.components.list.LocalStagedRemoval
import com.pandulapeter.campfire.presentation.ui.components.list.fadingWithRemoval
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenuState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.toOffset
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.ic_coffee
import com.pandulapeter.campfire.presentation.resources.setlists_add_break
import com.pandulapeter.campfire.presentation.resources.setlists_choose_songs
import com.pandulapeter.campfire.presentation.ui.components.ActionListItem
import com.pandulapeter.campfire.presentation.ui.components.list.FastScrollerColumn
import com.pandulapeter.campfire.presentation.ui.components.list.ListTopFade
import com.pandulapeter.campfire.presentation.ui.components.list.fadingUnderListTop
import com.pandulapeter.campfire.presentation.ui.components.list.listItemAnimation
import com.pandulapeter.campfire.presentation.ui.components.songCard.SONG_CARD_VERTICAL_PADDING
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.state.LibraryState
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportController
import com.pandulapeter.campfire.presentation.ui.components.list.ListPlaceholder
import com.pandulapeter.campfire.presentation.ui.components.Placeholder
import com.pandulapeter.campfire.presentation.ui.platform.FilePicker
import com.pandulapeter.campfire.presentation.ui.share.followedStatusText
import com.pandulapeter.campfire.presentation.ui.state.setlists.SetlistWithSongs
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.painterResource

/**
 * Under the header of [setlistWithSongs] in [SetlistList]: the row names the setlist, then this is the first thing to
 * read about it. A folded setlist keeps its countdown and running time, the facts a list of setlists is scanned for,
 * and its description folds away with its songs.
 *
 * @param isExpanded As the header takes it ([setlistHeader]): where it is not null, a click on the summary folds the
 *   setlist away or opens it ([onToggle]), as one on the header does, pressing the header's [interactionSource] with it.
 * @param folding Fades the description as the setlist folds away or opens.
 * @param followedLink The link the setlist comes from, whose state the open setlist's summary starts with; null for the library's.
 * @param today Read in the item alone, so that midnight recomposes the summaries counting down and not the list.
 */
internal fun LazyGridScope.setlistSummary(
    setlistWithSongs: SetlistWithSongs,
    followedLink: FollowedLink?,
    isOpen: Boolean,
    isExpanded: Boolean?,
    onToggle: () -> Unit,
    interactionSource: MutableInteractionSource,
    menuState: OverflowMenuState,
    listState: LazyGridState,
    hasLoadedLibrary: Boolean,
    topFade: ListTopFade,
    today: () -> LocalDate,
    isPerformanceModeEnabled: Boolean,
    dialogHost: DialogHost,
    contentPadding: PaddingValues,
    scrollerColumn: FastScrollerColumn,
    folding: SetlistFolding,
) {
    if (!setlistWithSongs.hasSummary(isOpen)) return
    item(
        key = SetlistItemKey.summary(setlistWithSongs.setlist.fileName),
        span = { GridItemSpan(maxLineSpan) },
        contentType = SetlistItemKey.SUMMARY_CONTENT_TYPE,
    ) {
        SetlistSummary(
            modifier = listItemAnimation(listState, hasLoadedLibrary).fadingWithRemoval(SetlistItemKey.summary(setlistWithSongs.setlist.fileName), LocalStagedRemoval.current).fadingUnderListTop(topFade),
            isAnimated = hasLoadedLibrary,
            status = followedLink?.takeIf { isOpen }?.let { followedStatusText(it) },
            countdown = setlistWithSongs.setlist.countdownText(today()),
            // A locked setlist is not edited, as its menu offers no Edit either.
            onCountdownClick = if (isPerformanceModeEnabled || setlistWithSongs.isContentLocked) null else {
                { dialogHost.showDialog(DialogType.SetlistDate(setlistWithSongs.setlist)) }
            },
            runningTime = setlistWithSongs.runningTimeText(),
            setTimes = setlistWithSongs.setTimesText(),
            description = if (isOpen) setlistWithSongs.setlist.description else "",
            descriptionAlpha = { folding.contentAlpha(setlistWithSongs.setlist.fileName) },
            contentPadding = contentPadding,
            scrollerColumn = scrollerColumn,
            onClick = onToggle.takeIf { isExpanded != null },
            interactionSource = interactionSource,
            pressOrigin = { listState.summaryOffsetOf(setlistWithSongs.setlist.fileName) },
            onContextClick = if (isPerformanceModeEnabled) null else menuState::open,
        )
    }
}

/** Where the grid has the summary of the setlist saved as [fileName] from that setlist's header, pinned or in its place. */
private fun LazyGridState.summaryOffsetOf(fileName: String): Offset {
    val items = layoutInfo.visibleItemsInfo
    val header = items.firstOrNull { it.key == SetlistItemKey.header(fileName) } ?: return Offset.Zero
    val summary = items.firstOrNull { it.key == SetlistItemKey.summary(fileName) } ?: return Offset.Zero
    return (summary.offset - header.offset).toOffset()
}

/**
 * Every open setlist ends in the way to more songs, which for an empty one is also all there is under its header, so
 * the way to them is where the songs will be rather than behind the header's menu. One with songs can have a break after them too.
 */
internal fun LazyGridScope.chooseSongsItem(
    setlistWithSongs: SetlistWithSongs,
    listState: LazyGridState,
    hasLoadedLibrary: Boolean,
    topFade: ListTopFade,
    dialogHost: DialogHost,
    folding: SetlistFolding,
) = item(
    key = SetlistItemKey.chooseSongs(setlistWithSongs.setlist.fileName),
    span = { GridItemSpan(maxLineSpan) },
    contentType = "setlist_action",
) {
    // The item animation goes on the item's root layout, the only one the grid animates, which is the visibility
    // wrapper here rather than the row inside it.
    AnimatedVisibility(
        modifier = listItemAnimation(listState, hasLoadedLibrary).fadingWithRemoval(SetlistItemKey.chooseSongs(setlistWithSongs.setlist.fileName), LocalStagedRemoval.current),
        visible = !setlistWithSongs.setlist.isArchived,
    ) {
        // Its presses keep as far from the last card above them and from the next header's as two cards are apart.
        Column(
            modifier = Modifier
                .graphicsLayer { alpha = folding.contentAlpha(setlistWithSongs.setlist.fileName) }
                .fadingUnderListTop(topFade)
                .padding(vertical = SONG_CARD_VERTICAL_PADDING),
        ) {
            ActionListItem(
                title = stringResource(Res.string.setlists_choose_songs),
                icon = painterResource(Res.drawable.ic_add),
                onClick = { dialogHost.showDialog(DialogType.SongPicker(setlistWithSongs.setlist)) },
            )
            AnimatedVisibility(visible = setlistWithSongs.entries.isNotEmpty()) {
                ActionListItem(
                    title = stringResource(Res.string.setlists_add_break),
                    icon = painterResource(Res.drawable.ic_coffee),
                    onClick = { dialogHost.showDialog(DialogType.SetlistBreak(setlistWithSongs.setlist.fileName)) },
                )
            }
        }
    }
}

/** [SetlistList]'s [placeholder], with the ways to a setlist it offers outside performance mode. */
internal fun LazyGridScope.setlistsPlaceholderItem(
    placeholder: Placeholder,
    listState: LazyGridState,
    scrollerColumn: FastScrollerColumn,
    hasLoadedLibrary: Boolean,
    isPerformanceModeEnabled: Boolean,
    libraryState: LibraryState,
    dialogHost: DialogHost,
    importController: ImportController,
    filePicker: FilePicker,
) = item(
    key = "placeholder",
    span = { GridItemSpan(maxLineSpan) },
    contentType = "placeholder",
) {
    ListPlaceholder(
        modifier = listItemAnimation(listState, hasLoadedLibrary),
        placeholder = placeholder,
        scrollerColumn = scrollerColumn,
        onRetry = libraryState::refresh,
        onNewSetlist = if (isPerformanceModeEnabled) null else {
            { dialogHost.showDialog(DialogType.NewSetlist) }
        },
        onImport = if (isPerformanceModeEnabled) null else {
            { importController.importFiles(filePicker) }
        },
    )
}
