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

import com.pandulapeter.campfire.presentation.ui.components.rememberSearchHighlight
import com.pandulapeter.campfire.presentation.ui.components.LocalSearchHighlight
import androidx.compose.runtime.CompositionLocalProvider
import com.pandulapeter.campfire.presentation.ui.components.checklist.checklistHeading
import com.pandulapeter.campfire.presentation.ui.components.checklist.hiddenCountOf
import com.pandulapeter.campfire.presentation.ui.components.list.listItemTrailingKeylineAdjustment
import com.pandulapeter.campfire.presentation.ui.components.list.LocalListItemTrailingKeylineAdjustment
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.songs_select_multiple
import com.pandulapeter.campfire.presentation.ui.components.songCard.SONG_CARD_OUTER_PADDING
import com.pandulapeter.campfire.presentation.ui.components.songCard.SongCardOptions
import com.pandulapeter.campfire.presentation.ui.components.songCard.rememberSongCardPainters
import com.pandulapeter.campfire.presentation.ui.state.songs.SONG_CONTENT_TYPE
import com.pandulapeter.campfire.presentation.ui.state.songs.SONG_HEADER_CONTENT_TYPE
import com.pandulapeter.campfire.presentation.ui.state.songs.SongGroup
import com.pandulapeter.campfire.presentation.ui.state.songs.SongGroupHeader
import com.pandulapeter.campfire.presentation.ui.state.songs.SongGroups
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.domain.api.library.SongSection
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.firstRun.FirstRunController
import com.pandulapeter.campfire.presentation.ui.navigation.Navigator
import com.pandulapeter.campfire.presentation.ui.playing.PlayingOverridesSnapshot
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.state.LibraryState
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorSession
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportController
import com.pandulapeter.campfire.presentation.ui.state.importing.PastedSongController
import com.pandulapeter.campfire.presentation.ui.state.songs.RandomPicksDraw
import com.pandulapeter.campfire.presentation.ui.state.songs.SongFilesController
import com.pandulapeter.campfire.presentation.ui.state.songs.SongListState
import com.pandulapeter.campfire.presentation.ui.state.songs.SongSelection
import kotlinx.coroutines.flow.StateFlow
import com.pandulapeter.campfire.presentation.ui.components.appBar.AppBarOverlap
import com.pandulapeter.campfire.presentation.ui.components.list.FastScrollerColumn
import com.pandulapeter.campfire.presentation.ui.components.list.measuresFastScrollerColumn
import com.pandulapeter.campfire.presentation.ui.components.list.rememberFastScrollerColumn
import com.pandulapeter.campfire.presentation.ui.components.list.withSectionStartRoom
import com.pandulapeter.campfire.presentation.ui.components.list.FastScroller
import com.pandulapeter.campfire.presentation.ui.components.list.ListAnchor
import com.pandulapeter.campfire.presentation.ui.components.list.ListColumns
import com.pandulapeter.campfire.presentation.ui.components.Placeholder
import com.pandulapeter.campfire.presentation.ui.components.list.ScrollToTopWhenChanged
import com.pandulapeter.campfire.presentation.ui.components.appBar.belowAppBarOverlap
import com.pandulapeter.campfire.presentation.ui.components.list.anchoredTransition
import com.pandulapeter.campfire.presentation.ui.components.list.drawingAnchorDepartures
import com.pandulapeter.campfire.presentation.ui.components.list.fadingUnderListTop
import com.pandulapeter.campfire.presentation.ui.components.list.listItemAnimation
import com.pandulapeter.campfire.presentation.ui.components.list.listTopFadeViewport
import com.pandulapeter.campfire.presentation.ui.components.list.LocalListTopFade
import com.pandulapeter.campfire.presentation.ui.components.only
import com.pandulapeter.campfire.presentation.ui.components.list.rememberListTopFade
import com.pandulapeter.campfire.presentation.ui.components.rememberToday
import com.pandulapeter.campfire.presentation.ui.components.songCard.songCardPadding
import com.pandulapeter.campfire.presentation.ui.components.appBar.searchTravelSpec
import com.pandulapeter.campfire.presentation.ui.platform.LocalFilePicker
import com.pandulapeter.campfire.presentation.ui.platform.rememberClipboardTextReader
import com.pandulapeter.campfire.presentation.ui.components.bounceScrollableContent
import com.pandulapeter.campfire.presentation.ui.screens.rememberSongActionHandler
import com.pandulapeter.campfire.presentation.ui.components.FloatingControlVisibility
import androidx.compose.material3.FloatingActionButtonDefaults

@Composable
internal fun SongList(
    modifier: Modifier = Modifier,
    songListState: SongListState,
    libraryState: LibraryState,
    userPreferencesFlow: StateFlow<UserPreferences?>,
    preferencesController: PreferencesController,
    playingOverridesFlow: StateFlow<PlayingOverridesSnapshot>,
    dialogHost: DialogHost,
    editorSession: EditorSession,
    songFilesController: SongFilesController,
    importController: ImportController,
    pastedSongController: PastedSongController,
    firstRunController: FirstRunController,
    randomPicksDraw: RandomPicksDraw,
    songSelection: SongSelection,
    navigator: Navigator,
    songRenderer: SongRenderer,
    listState: LazyGridState,
    placeholder: Placeholder?,
    isSearchOpen: Boolean,
    songGroups: SongGroups,
    columnCount: Int,
    hasLoadedLibrary: Boolean,
    contentPadding: PaddingValues,
    appBarOverlap: () -> AppBarOverlap,
    isSelecting: Boolean,
    selection: Set<String>,
    sortChangeReveal: SortChangeReveal,
) {
    val songActions = rememberSongActionHandler(editorSession, songFilesController, dialogHost)
    val selectMultipleTitle = stringResource(Res.string.songs_select_multiple)
    val songCardPainters = rememberSongCardPainters()
    val searchOpening = rememberSearchOpening(listState, songGroups, isSearchOpen, columnCount, songListState.songsSearchOpening)
    val groups = rememberShownSongGroups(songGroups, isSearchOpen, searchOpening, columnCount)
    val coroutineScope = rememberCoroutineScope()
    val filterAnchor = remember { ListAnchor() }
    val itemPlacementSpec = searchTravelSpec(visibilityThreshold = IntOffset.VisibilityThreshold)
    val userPreferences by userPreferencesFlow.collectAsStateWithLifecycle()
    val songFilter by songListState.songFilter.collectAsStateWithLifecycle()
    val playingOverrides by playingOverridesFlow.collectAsStateWithLifecycle()
    val labelsOnEverySong by libraryState.labelsOnEverySong.collectAsStateWithLifecycle()
    val isPerformanceModeEnabled by preferencesController.isPerformanceModeEnabled.collectAsStateWithLifecycle()
    val songFileNamesInSetlists by libraryState.songFileNamesInSetlists.collectAsStateWithLifecycle()
    val librarySummary by libraryState.librarySummary.collectAsStateWithLifecycle()
    val isImporting by importController.isImporting.collectAsStateWithLifecycle()
    val today by rememberToday()
    val cardOptions = SongCardOptions.forSongs(userPreferences = userPreferences)
    val filePicker = LocalFilePicker.current
    val clipboardReader = rememberClipboardTextReader()
    val sectionIndex = rememberSongSectionIndex(groups)
    val isLedByPlaceholder = groups.isLedByPlaceholder(placeholder)
    val hiddenCount = remember(songGroups, selection) { hiddenCountOf(selection, songGroups.listedFileNames) { it } }
    val selectionHeading = checklistHeading(checkedCount = selection.size, hiddenCount = hiddenCount)
    val coveredHeightFraction = remember(appBarOverlap) { { appBarOverlap().coverage } }
    val firstCardIndex = remember(groups, isLedByPlaceholder) { groups.firstCardIndex(hasPlaceholder = isLedByPlaceholder) }
    val topFade = rememberListTopFade(
        listState = listState,
        coveredHeightFraction = coveredHeightFraction,
        firstCardIndex = firstCardIndex,
        sectionHeaderContentType = SONG_HEADER_CONTENT_TYPE,
    )
    // Remembered, since a new modifier every time the list recomposes would recompose the grid with it.
    val searchCardHold = remember { SearchCardHold() }
    val gridModifier = remember(searchCardHold, listState, filterAnchor) { songGridModifier(searchCardHold, listState, filterAnchor) }

    // A tag or a language tapped on a row is one the song carries, so the list it filters to still holds that song,
    // and the song stays where the tap left it rather than the list keeping whichever row happened to be first.
    val onTagClicked: (itemKey: String, String) -> Unit = remember(songListState, listState) {
        { itemKey, tag ->
            filterAnchor.set(listState, itemKey)
            songListState.toggleTagFilter(tag)
        }
    }
    val onLanguageClicked: (itemKey: String, String) -> Unit = remember(songListState, listState) {
        { itemKey, language ->
            filterAnchor.set(listState, itemKey)
            songListState.toggleLanguageFilter(language)
        }
    }
    ScrollToTopWhenChanged(
        listState = listState,
        // The key the list was built for rather than one read off the filter and the preferences, which change before
        // the list does: the two arrive together, so the anchor is taken and consumed in one composition, and a filter
        // that leaves every song where it was still delivers a list for it to be consumed by.
        key = songGroups.filterKey,
        contents = songGroups,
        anchor = filterAnchor,
        itemIndex = { key -> groups.itemIndexOf(key, hasPlaceholder = isLedByPlaceholder) },
        topKey = songGroups.orderKey,
        topIndex = { sortChangeReveal.topIndex(orderKey = songGroups.orderKey, groups = groups) },
    )
    KeepCardsInPlaceUnderTick(
        listState = listState,
        songGroups = songGroups,
        groups = groups,
        hasPlaceholder = isLedByPlaceholder,
        anchor = filterAnchor,
    )
    KeepCardsInPlaceAcrossSearch(
        listState = listState,
        isSearchOpen = isSearchOpen,
        songGroups = songGroups,
        groups = groups,
        opening = searchOpening,
        retained = songListState.songsSearchOpening,
        hasPlaceholder = isLedByPlaceholder,
        appBarOverlap = appBarOverlap,
        anchor = filterAnchor,
        hold = searchCardHold,
    )
    // The last row's box would otherwise end up under the Done button, which stands over the end of the list. Read by
    // the paddings while they are laid out, never here: it changes on every frame of its spring.
    val selectionBottomPaddingState = animateDpAsState(if (isSelecting) DONE_BUTTON_ROOM else 0.dp)
    val selectionBottomPadding = remember(selectionBottomPaddingState) { { selectionBottomPaddingState.value } }

    // A lazy grid holds on to the key of its first visible item across a change of its contents, which is right for
    // an edit and wrong for the library arriving: the read publishes a batch at a time in the order the files are
    // listed rather than the order they are sorted in, so a later batch lands songs above the ones already showing and
    // the grid follows its first row down, opening the app on a list that is already scrolled. Until the last batch
    // is in, the position is held by index instead - unless the user is scrolling it themselves, which a request
    // would cancel.
    if (!hasLoadedLibrary) {
        SideEffect {
            if (!listState.isScrollInProgress) {
                listState.requestScrollToItem(
                    index = listState.firstVisibleItemIndex,
                    scrollOffset = listState.firstVisibleItemScrollOffset,
                )
            }
        }
    }

    val scrollerColumn = rememberFastScrollerColumn(gridState = listState, position = songListState.songsScrollPosition)
    val headerEndPadding = rememberHeaderEndPadding(scrollerColumn, contentPadding)
    val trailingKeylineAdjustment = remember(scrollerColumn) { { listItemTrailingKeylineAdjustment(scrollerColumn.width()) } }
    val placeholderItem: LazyGridScope.() -> Unit = {
        songListPlaceholder(
            placeholder = placeholder,
            listState = listState,
            hasLoadedLibrary = hasLoadedLibrary,
            itemPlacementSpec = itemPlacementSpec,
            isPerformanceModeEnabled = isPerformanceModeEnabled,
            libraryState = libraryState,
            dialogHost = dialogHost,
            firstRunController = firstRunController,
            importController = importController,
            pastedSongController = pastedSongController,
            filePicker = filePicker,
            clipboardReader = clipboardReader,
        )
    }
    CompositionLocalProvider(LocalListItemTrailingKeylineAdjustment provides trailingKeylineAdjustment, LocalListTopFade provides topFade, LocalSearchHighlight provides rememberSearchHighlight(songListState.songsSearch, songRenderer::normalizeForSearch)) {
        Box(modifier = modifier) {
            LazyVerticalGrid(
                columns = ListColumns(columnCount),
                modifier = gridModifier.bounceScrollableContent(listState, pull = topFade.overscrollPull).listTopFadeViewport(topFade)
                    .measuresFastScrollerColumn(column = scrollerColumn, gridState = listState, isAnimated = hasLoadedLibrary),
                state = listState, overscrollEffect = topFade.overscrollEffect,
                contentPadding = contentPadding.only(
                    start = true,
                    end = true,
                    bottom = true,
                    extraBottom = 8.dp,
                    deferredExtraEnd = scrollerColumn.width,
                    deferredExtraBottom = selectionBottomPadding,
                ).withSectionStartRoom(appBarOverlap),
            ) {
                if (isLedByPlaceholder) placeholderItem()
                groups.forEachIndexed { groupIndex, group ->
                    // An open search takes the headers away, and the cards take their artists back from them.
                    val isArtistShown = isSearchOpen || (group.header as? SongGroupHeader.Section)?.header !is SongSection.Header.Artist
                    songGroupHeader(
                        groupHeader = group.header,
                        listState = listState,
                        hasLoadedLibrary = hasLoadedLibrary,
                        filterAnchor = filterAnchor,
                        headerEndPadding = headerEndPadding,
                        selectionHeading = selectionHeading,
                        isSearchOpen = isSearchOpen,
                        coroutineScope = coroutineScope,
                        randomPicksDraw = randomPicksDraw,
                        appBarOverlap = appBarOverlap,
                    )
                    if (group.leadingGap > 0) {
                        item(
                            key = SEARCH_GAP_KEY,
                            span = { GridItemSpan(group.leadingGap.coerceAtMost(maxLineSpan)) },
                            contentType = "search_gap",
                        ) {}
                    }
                    itemsIndexed(
                        items = group.songs,
                        key = { _, song -> group.itemKey(song) },
                        contentType = { _, _ -> SONG_CONTENT_TYPE },
                    ) { songIndex, song ->
                        val itemKey = group.itemKey(song)
                        // The placement animation changes as a scroll starts and ends, so it goes on a box of its own: on
                        // the row, it would be a new modifier each time, and the whole row would be composed again with it.
                        Box(
                            modifier = listItemAnimation(listState, hasLoadedLibrary, placementSpec = itemPlacementSpec)
                                .anchoredTransition(filterAnchor, listState, itemKey, canBePushedOff = true),
                        ) {
                            // Worked out here rather than inside the row's actions, so that they capture what changes for this row
                            // alone rather than the set that is new on every write to any setlist.
                            SongListRow(
                                songRenderer = songRenderer,
                                songSelection = songSelection,
                                navigator = navigator,
                                dialogHost = dialogHost,
                                songActions = songActions,
                                song = song,
                                itemKey = itemKey,
                                cardPadding = songCardPadding(group.leadingGap + songIndex, columnCount),
                                topFade = topFade,
                                playingOverrides = playingOverrides, lyricsMatch = songGroups.lyricsMatches[song.fileName],
                                cardOptions = cardOptions,
                                labelsOnEverySong = labelsOnEverySong,
                                isArtistShown = isArtistShown || song.artist != song.filedArtist,
                                songFilter = songFilter,
                                isInSetlist = song.fileName in songFileNamesInSetlists,
                                isTicked = song.fileName in selection,
                                isSelecting = isSelecting,
                                isPerformanceModeEnabled = isPerformanceModeEnabled,
                                areSetlistsEnabled = userPreferences?.areSetlistsEnabled != false,
                                selectMultipleTitle = selectMultipleTitle,
                                painters = songCardPainters,
                                onTagClicked = onTagClicked,
                                onLanguageClicked = onLanguageClicked,
                            )
                        }
                    }
                    if (group.isRandomPicksQuestionAfter) {
                        item(key = RANDOM_PICKS_QUESTION_KEY, span = { GridItemSpan(maxLineSpan) }, contentType = "random_picks_question") {
                            RandomPicksQuestionCard(
                                modifier = listItemAnimation(listState, hasLoadedLibrary, placementSpec = itemPlacementSpec)
                                    .anchoredTransition(filterAnchor, listState, RANDOM_PICKS_QUESTION_KEY)
                                    .fadingUnderListTop(topFade),
                                onKeep = { preferencesController.setRandomPicksEnabled(true) },
                                onTurnOff = { preferencesController.setRandomPicksEnabled(false) },
                            )
                        }
                    }
                    // The two parts are told apart the way the sheets tell them apart, and an open search takes away every
                    // header there is, the Selection one included, which leaves the divider the only thing between them.
                    if (groups.hasDividerAfter(groupIndex)) {
                        item(
                            key = group.dividerKey,
                            span = { GridItemSpan(maxLineSpan) },
                            contentType = "leading_group_divider",
                        ) {
                            // Faded under the top of the list like a card, or it would be drawn across the pinned header and
                            // the bar's pill as it scrolls under them.
                            HorizontalDivider(
                                modifier = listItemAnimation(listState, hasLoadedLibrary, placementSpec = itemPlacementSpec)
                                    .anchoredTransition(filterAnchor, listState, group.dividerKey)
                                    .fadingUnderListTop(topFade)
                                    .padding(horizontal = SONG_CARD_OUTER_PADDING, vertical = LEADING_GROUP_DIVIDER_PADDING),
                            )
                        }
                    }
                }
                // Under the Selection's header, which goes on counting songs none of which are listed.
                if (!isLedByPlaceholder) placeholderItem()
                smallLibraryItems(
                    itemModifier = { listItemAnimation(listState, hasLoadedLibrary, placementSpec = itemPlacementSpec).fadingUnderListTop(topFade) },
                    today = today,
                    userPreferences = userPreferences,
                    librarySongCount = librarySummary?.songCount,
                    placeholder = placeholder,
                    isSearchOpen = isSearchOpen,
                    isSelecting = isSelecting,
                    isPerformanceModeEnabled = isPerformanceModeEnabled,
                    isImporting = isImporting,
                    dialogHost = dialogHost,
                    preferencesController = preferencesController,
                    importController = importController,
                    pastedSongController = pastedSongController,
                    filePicker = filePicker,
                    clipboardReader = clipboardReader,
                )
            }
            // The grid clips at its top edge. Draw the outgoing header here while it is pushed, so its fade can continue
            // past that edge under the transparent app bar rather than ending at it; a bar that has filled in is drawn
            // over it.
            PushedSongSectionHeader(
                listState = listState,
                sectionIndex = sectionIndex,
                contentPadding = contentPadding,
                endPadding = headerEndPadding,
                selectionHeading = selectionHeading,
                appBarOverlap = appBarOverlap,
            )
            FloatingControlVisibility(
                isVisible = isSelecting,
                modifier = Modifier.align(Alignment.BottomEnd)
                    .padding(contentPadding.only(end = true, bottom = true))
                    .padding(DONE_BUTTON_MARGIN),
                shape = FloatingActionButtonDefaults.extendedFabShape,
            ) {
                SongSelectionDoneButton(
                    count = selection.size,
                    hiddenCount = if (isSearchOpen) hiddenCount else 0,
                    onClick = songSelection::end,
                )
            }
            // The track ends above the Done button, so that neither the thumb nor its letter bubble passes over it.
            FastScroller(
                modifier = Modifier.align(Alignment.TopEnd).belowAppBarOverlap(appBarOverlap)
                    .padding(contentPadding.only(top = true, end = true, bottom = true, deferredExtraBottom = selectionBottomPadding)),
                gridState = listState,
                column = scrollerColumn,
                labelForItem = { if (isSearchOpen) null else sectionIndex.labelForItem(it) },
            )
        }
    }
}

/**
 * The room after a section header's content: the header row reaches through the grid's end padding to the edge the app
 * bar's reach is measured from, while cards stop before the scroller's touch column. Both follow the column's spring, so
 * they are read while laid out.
 */
@Composable
private fun rememberHeaderEndPadding(scrollerColumn: FastScrollerColumn, contentPadding: PaddingValues): () -> Dp {
    val layoutDirection = LocalLayoutDirection.current
    return remember(scrollerColumn, contentPadding, layoutDirection) {
        { scrollerColumn.width() + contentPadding.calculateEndPadding(layoutDirection) }
    }
}

/** The key of the empty cells that keep a card in its column as the search opens ([SongGroup.leadingGap]). */
private const val SEARCH_GAP_KEY = "search_gap"

/**
 * The key of the divider under this leading group ([hasDividerAfter]). The random picks keep one of their own under the
 * Selection's, so neither is a key the grid sees twice.
 */
/** The grid's own modifier: the card the search keeps in place, and the cards a change pushes off screen. */
private fun songGridModifier(searchCardHold: SearchCardHold, listState: LazyGridState, anchor: ListAnchor) = Modifier
    .fillMaxSize()
    .holdingSearchCard(searchCardHold, listState, anchor)
    .drawingAnchorDepartures(anchor, listState)

private val SongGroup.dividerKey get() = if (isRandomPicks) RANDOM_PICKS_DIVIDER_KEY else SELECTION_DIVIDER_KEY

/** The key of the divider under the Selection. */
private const val SELECTION_DIVIDER_KEY = "leading_group_divider"

/** The key of the divider under the random picks, which can follow the Selection. */
private const val RANDOM_PICKS_DIVIDER_KEY = "random_picks_divider"

/** The key of [RandomPicksQuestionCard]. */
private const val RANDOM_PICKS_QUESTION_KEY = "random_picks_question"

/** The room above and below the divider under a leading group. */
private val LEADING_GROUP_DIVIDER_PADDING = 8.dp

/** How far the Done button stands from the list's bottom and end edges, as the setlist reorder mode's does. */
private val DONE_BUTTON_MARGIN = 16.dp

/** What the Done button takes of the end of the list: an extended button's height and its margin. */
private val DONE_BUTTON_ROOM = 56.dp + DONE_BUTTON_MARGIN
