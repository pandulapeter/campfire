/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songs

import com.pandulapeter.campfire.presentation.ui.components.list.FastScrollerColumn
import com.pandulapeter.campfire.presentation.ui.components.list.fadingUnderListTop
import com.pandulapeter.campfire.presentation.ui.components.list.ListTopFade
import com.pandulapeter.campfire.presentation.ui.components.list.stickyItemAnimation
import com.pandulapeter.campfire.presentation.ui.components.list.LocalStagedRemoval
import com.pandulapeter.campfire.presentation.ui.components.list.fadingWithRemoval
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.components.Placeholder
import com.pandulapeter.campfire.presentation.ui.components.appBar.AppBarOverlap
import com.pandulapeter.campfire.presentation.ui.components.list.ListAnchor
import com.pandulapeter.campfire.presentation.ui.components.list.ListPlaceholder
import com.pandulapeter.campfire.presentation.ui.components.list.SectionHeader
import com.pandulapeter.campfire.presentation.ui.components.list.anchoredTransition
import com.pandulapeter.campfire.presentation.ui.components.list.listItemAnimation
import com.pandulapeter.campfire.presentation.ui.components.list.pinnedOverList
import com.pandulapeter.campfire.presentation.ui.components.list.heldAtTopWhilePulled
import com.pandulapeter.campfire.presentation.ui.components.list.animateScrollToHeader
import com.pandulapeter.campfire.presentation.ui.components.list.rememberSectionHeaderState
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.firstRun.FirstRunController
import com.pandulapeter.campfire.presentation.ui.platform.ClipboardTextReader
import com.pandulapeter.campfire.presentation.ui.platform.FilePicker
import com.pandulapeter.campfire.presentation.ui.state.LibraryState
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportController
import com.pandulapeter.campfire.presentation.ui.state.importing.PastedSongController
import com.pandulapeter.campfire.presentation.ui.state.importing.importOffer
import com.pandulapeter.campfire.presentation.ui.state.songs.RandomPicksDraw
import com.pandulapeter.campfire.presentation.ui.state.songs.SONG_HEADER_CONTENT_TYPE
import com.pandulapeter.campfire.presentation.ui.state.songs.SongGroupHeader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/** [SongList]'s [placeholder], with the ways into a library it offers outside performance mode. */
internal fun LazyGridScope.songListPlaceholder(
    placeholder: Placeholder?,
    listState: LazyGridState,
    scrollerColumn: FastScrollerColumn,
    hasLoadedLibrary: Boolean,
    itemPlacementSpec: FiniteAnimationSpec<IntOffset>,
    isPerformanceModeEnabled: Boolean,
    libraryState: LibraryState,
    dialogHost: DialogHost,
    firstRunController: FirstRunController,
    importController: ImportController,
    pastedSongController: PastedSongController,
    filePicker: FilePicker,
    clipboardReader: ClipboardTextReader,
) {
    placeholder?.let {
        item(
            key = "placeholder",
            span = { GridItemSpan(maxLineSpan) },
            contentType = "placeholder",
        ) {
            ListPlaceholder(
                modifier = listItemAnimation(listState, hasLoadedLibrary, placementSpec = itemPlacementSpec),
                placeholder = it,
                scrollerColumn = scrollerColumn,
                onRetry = libraryState::refresh,
                onNewSong = if (isPerformanceModeEnabled) null else {
                    { dialogHost.showDialog(DialogType.NewSong) }
                },
                onDemoLibrary = if (isPerformanceModeEnabled) null else {
                    { firstRunController.importDemoLibrary() }
                },
                onImport = if (isPerformanceModeEnabled) null else {
                    { importController.importFiles(filePicker) }
                },
                onPaste = if (isPerformanceModeEnabled) null else {
                    { pastedSongController.newSongFromClipboard(clipboardReader) }
                },
            )
        }
    }
}

/**
 * What [SongList] ends in while the library holds hardly any songs: in December the Christmas card, then the add songs
 * hint. They come after the songs rather than before them, so that the item indexes the scroller, the anchors, and the
 * search keep for the songs hold whether or not the cards are there.
 */
internal fun LazyGridScope.smallLibraryItems(
    itemModifier: @Composable LazyGridItemScope.() -> Modifier,
    scrollerColumn: FastScrollerColumn,
    today: LocalDate,
    userPreferences: UserPreferences?,
    librarySongCount: Int?,
    placeholder: Placeholder?,
    isSearchOpen: Boolean,
    isSelecting: Boolean,
    isPerformanceModeEnabled: Boolean,
    isImporting: Boolean,
    dialogHost: DialogHost,
    preferencesController: PreferencesController,
    importController: ImportController,
    pastedSongController: PastedSongController,
    filePicker: FilePicker,
    clipboardReader: ClipboardTextReader,
) {
    if (
        isChristmasCardShown(
            today = today,
            // Preferences not read yet may say it was closed, and the card must not flash up until they do.
            isDismissed = userPreferences?.isChristmasCardDismissed != false,
            librarySongCount = librarySongCount,
            placeholder = placeholder,
            isSearchOpen = isSearchOpen,
            isSelecting = isSelecting,
            isPerformanceModeEnabled = isPerformanceModeEnabled,
        )
    ) {
        christmasCardItem(
            itemModifier = itemModifier,
            scrollerColumn = scrollerColumn,
            isEnabled = !isImporting,
            onImport = { importController.importOffer(it) },
            onClose = { preferencesController.dismissChristmasCard() },
        )
    }
    if (
        isAddSongsHintShown(
            librarySongCount = librarySongCount,
            hasPlaceholder = placeholder != null,
            isSearchOpen = isSearchOpen,
            isSelecting = isSelecting,
            isPerformanceModeEnabled = isPerformanceModeEnabled,
        )
    ) {
        addSongsHintItem(
            itemModifier = itemModifier,
            isEnabled = !isImporting,
            canReadLinks = pastedSongController.isPageLoadingSupported && userPreferences?.isPageLinkLoadingEnabled != false,
            onPaste = { pastedSongController.newSongFromClipboard(clipboardReader) },
            onImport = { importController.importFiles(filePicker) },
            onNewSong = { dialogHost.showDialog(DialogType.NewSong) },
        )
    }
}

/** The question under the random picks, whether to go on drawing them. */
internal fun LazyGridScope.randomPicksQuestion(
    preferencesController: PreferencesController,
    listState: LazyGridState,
    hasLoadedLibrary: Boolean,
    itemPlacementSpec: FiniteAnimationSpec<IntOffset>,
    filterAnchor: ListAnchor,
    topFade: ListTopFade,
    scrollerColumn: FastScrollerColumn,
) = item(key = RANDOM_PICKS_QUESTION_KEY, span = { GridItemSpan(maxLineSpan) }, contentType = "random_picks_question") {
    RandomPicksQuestionCard(
        modifier = listItemAnimation(listState, hasLoadedLibrary, placementSpec = itemPlacementSpec)
            .anchoredTransition(filterAnchor, listState, RANDOM_PICKS_QUESTION_KEY)
            .fadingUnderListTop(topFade),
        isWidthSettled = scrollerColumn.hasMeasuredWidth,
        onKeep = { preferencesController.setRandomPicksEnabled(true) },
        onTurnOff = { preferencesController.setRandomPicksEnabled(false) },
    )
}

/**
 * The pinned header of a group of [SongList], if it has one, which scrolls the list to its group while the search is
 * closed.
 */
internal fun LazyGridScope.songGroupHeader(
    groupHeader: SongGroupHeader?,
    listState: LazyGridState,
    hasLoadedLibrary: Boolean,
    itemPlacementSpec: FiniteAnimationSpec<IntOffset>,
    filterAnchor: ListAnchor,
    headerEndPadding: () -> Dp,
    selectionHeading: String,
    isSearchOpen: Boolean,
    coroutineScope: CoroutineScope,
    randomPicksDraw: RandomPicksDraw,
    appBarOverlap: () -> AppBarOverlap,
) {
    groupHeader?.let { header ->
        stickyHeader(
            key = header.itemKey,
            contentType = SONG_HEADER_CONTENT_TYPE,
        ) { headerIndex ->
            val headerState = rememberSectionHeaderState(listState, headerIndex)
            SectionHeader(
                modifier = Modifier.pinnedOverList()
                    .then(stickyItemAnimation(listState, headerIndex, hasLoadedLibrary, LocalStagedRemoval.current.isStaged, itemPlacementSpec))
                    .anchoredTransition(filterAnchor, listState, header.itemKey)
                    .fadingWithRemoval(header.itemKey, LocalStagedRemoval.current)
                    .heldAtTopWhilePulled(headerIndex),
                state = { headerState.value },
                endPadding = headerEndPadding,
                text = header.displayText(selectionHeading = selectionHeading),
                isSearched = header.isSearched(),
                onClick = if (isSearchOpen) null else { { coroutineScope.launch { listState.animateScrollToHeader(headerIndex) } } },
                isPressDrawn = false,
                action = if (header == SongGroupHeader.RandomPicks) {
                    { actionModifier, buttonModifier ->
                        RandomPicksRefreshButton(
                            modifier = actionModifier,
                            buttonModifier = buttonModifier,
                            onRefresh = randomPicksDraw::reshuffle,
                        )
                    }
                } else {
                    null
                },
                opacity = { if (headerState.value.visibleFraction < 1f) 0f else appBarOverlap().coverage },
                appBarOverlap = appBarOverlap,
            )
        }
    }
}

/** The key of [RandomPicksQuestionCard]. */
private const val RANDOM_PICKS_QUESTION_KEY = "random_picks_question"
