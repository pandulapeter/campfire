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

import com.pandulapeter.campfire.presentation.ui.dialogs.PreferencesContext
import com.pandulapeter.campfire.presentation.ui.components.appBar.ReadOnlyPillMark
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_filter
import com.pandulapeter.campfire.presentation.resources.ic_filter_outline
import com.pandulapeter.campfire.presentation.resources.songs_create_song
import com.pandulapeter.campfire.presentation.resources.songs_filter
import com.pandulapeter.campfire.presentation.resources.songs_filter_active
import com.pandulapeter.campfire.presentation.resources.songs_new_song
import com.pandulapeter.campfire.presentation.resources.songs_search
import com.pandulapeter.campfire.presentation.ui.components.appBar.AppBarOverlap
import com.pandulapeter.campfire.presentation.ui.components.appBar.PillIconButton
import com.pandulapeter.campfire.presentation.ui.components.HideKeyboardWhenScrolledDown
import com.pandulapeter.campfire.presentation.ui.components.list.ListLayout
import com.pandulapeter.campfire.presentation.ui.components.list.ListUnderAppBar
import com.pandulapeter.campfire.presentation.ui.components.menu.LocalOverlayState
import com.pandulapeter.campfire.presentation.ui.components.menu.NewItemMenu
import com.pandulapeter.campfire.presentation.ui.platform.rememberClipboardTextReader
import com.pandulapeter.campfire.presentation.ui.screens.rememberSongActionHandler
import com.pandulapeter.campfire.presentation.ui.state.songs.SongGroups
import com.pandulapeter.campfire.presentation.ui.components.appBar.SearchableTopAppBar
import com.pandulapeter.campfire.presentation.ui.components.menu.SongSortMenu
import com.pandulapeter.campfire.presentation.ui.components.list.allowsNewItemMenu
import com.pandulapeter.campfire.presentation.ui.components.appBar.animateAppBarReveal
import com.pandulapeter.campfire.presentation.ui.components.menu.overlappingAction
import com.pandulapeter.campfire.presentation.ui.components.Placeholder
import com.pandulapeter.campfire.presentation.ui.components.SearchState
import com.pandulapeter.campfire.presentation.ui.components.list.rememberHasLoadedLibrary
import com.pandulapeter.campfire.presentation.ui.components.list.animateScrollToTop
import com.pandulapeter.campfire.presentation.ui.components.rememberRetainedLazyGridState
import com.pandulapeter.campfire.presentation.ui.components.appBar.searchTravelSpec
import com.pandulapeter.campfire.presentation.ui.components.appBar.underAppBar
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.screens.belowTopInset
import com.pandulapeter.campfire.presentation.ui.screens.withoutTopInset
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import kotlinx.coroutines.flow.collectLatest
import org.jetbrains.compose.resources.painterResource

@Composable
fun SongsScreen(
    modifier: Modifier = Modifier,
    holders: SongsHolders,
    layout: ListLayout,
    contentPadding: PaddingValues,
) {
    val isSearchOpen by holders.songListState.songsSearch.isOpen.collectAsStateWithLifecycle()
    val songGroups by holders.songListState.songGroups.collectAsStateWithLifecycle()
    val placeholder by holders.songListState.songsPlaceholder.collectAsStateWithLifecycle()
    val isPerformanceModeEnabled by holders.preferencesController.isPerformanceModeEnabled.collectAsStateWithLifecycle()
    val visibleDialog = holders.dialogHost.visibleDialog.collectAsStateWithLifecycle()
    val isSongFilterActive by holders.songListState.isSongFilterActive.collectAsStateWithLifecycle()
    val hasSongFilters by holders.songListState.hasSongFilters.collectAsStateWithLifecycle()
    val listState = rememberRetainedLazyGridState(holders.songListState.songsScrollPosition)
    val isEditingSongs by holders.selectionEditing.isEditingSongs.collectAsStateWithLifecycle()
    // Snapshot state, read here so that a tick recomposes the screen it changes and nothing above it.
    val selection = holders.songSelection.selectedSongFileNames
    val isSelecting = selection != null && holders.songSelection.isSongSelecting && !isPerformanceModeEnabled
    val shownSongGroups = if (isSelecting) {
        key(holders.songSelection.session) { rememberSongGroupsWithSelection(songGroups, selection, holders.songSelection.selectAllCount) }
    } else {
        songGroups
    }
    val hasLoadedLibrary = rememberHasLoadedLibrary(isLoading = !songGroups.isLibraryRead)
    val sortChangeReveal = remember { SortChangeReveal() }
    RevealSortChange(reveal = sortChangeReveal, listState = listState, songGroups = shownSongGroups)
    val overlayState = LocalOverlayState.current
    val badgeRecession = songFilterBackRecession(
        isBackEnabled = { isSongFilterActive && !isSelecting && !isSearchOpen && visibleDialog.value == null &&
            !overlayState.isAnyMenuOpen && holders.navigator.backStack.size == 1 },
        isSongFilterActive = isSongFilterActive,
        onBackCompleted = holders.songListState::clearSongFilter,
    )
    HideKeyboardUnderNoDialog(listState = listState, visibleDialog = visibleDialog)
    LaunchedEffect(holders, listState) {
        // Latest, for the reason the settings screen gives.
        holders.navigator.scrollToTopRequests.collectLatest { if (it.destination == CampfireDestination.Songs) listState.animateScrollToTop() }
    }
    // A sync run can take the last tag out of the library under an open sheet, which would leave it empty.
    LaunchedEffect(hasSongFilters) {
        if (!hasSongFilters && visibleDialog.value == DialogType.SongFilters) holders.dialogHost.dismissDialog()
    }
    // The widest the app bar's buttons reach in over the list, which a pinned header keeps clear of - nothing once
    // the bar has filled in and moved the list down under itself.
    var appBarReach by remember { mutableStateOf(0.dp) }
    // The ranked results of a search come in one group with no header, and a placeholder has only the Selection's.
    val isHeaderless = shownSongGroups.groups.run { isLedByPlaceholder(placeholder) || none { it.header != null } }
    val appBarProgress = rememberAppBarProgress(songsSearch = holders.songListState.songsSearch, isSearchOpen = isSearchOpen, isHeaderless = isHeaderless)
    // The list inset and header height read one spring, which KeepCardsInPlaceAcrossSearch narrates its jump on, so
    // that the card it keeps stands still as the list moves under the bar.
    val appBarOverlap: () -> AppBarOverlap = remember(appBarProgress) {
        { AppBarOverlap.of(reach = appBarReach, appBarReveal = appBarProgress()) }
    }
    Box(modifier = modifier.fillMaxSize().belowTopInset(contentPadding)) {
        ListUnderAppBar(
            modifier = Modifier.fillMaxSize(),
            list = {
                SongList(
                    modifier = Modifier.fillMaxSize().underAppBar { 1f - appBarOverlap().coverage },
                    songListState = holders.songListState,
                    libraryState = holders.libraryState,
                    userPreferencesFlow = holders.userPreferences,
                    preferencesController = holders.preferencesController,
                    playingOverridesFlow = holders.overrides.playingOverrides,
                    sharedSongKeysFlow = holders.sharedSongKeys,
                    dialogHost = holders.dialogHost,
                    songActions = rememberSongActionHandler(holders.editorSession, holders.songFilesController, holders.dialogHost, holders.followedLinksController),
                    importController = holders.importController,
                    pastedSongController = holders.pastedSongController,
                    firstRunController = holders.firstRunController,
                    randomPicksDraw = holders.randomPicksDraw,
                    songSelection = holders.songSelection,
                    navigator = holders.navigator,
                    songRenderer = holders.songRenderer,
                    listState = listState,
                    placeholder = placeholder,
                    isSearchOpen = isSearchOpen,
                    latestSongGroups = shownSongGroups,
                    columnCount = layout.columnCount,
                    hasLoadedLibrary = hasLoadedLibrary,
                    contentPadding = contentPadding.withoutTopInset(),
                    appBarOverlap = appBarOverlap,
                    isSelecting = isSelecting,
                    selection = selection.orEmpty(),
                    sortChangeReveal = sortChangeReveal,
                )
            },
        ) {
            // Built afresh once the list first arrives rather than told about it: the New button and the pill's end
            // making room for it would otherwise still be on their way in, clipped, when the launch screen leaves.
            key(placeholder == Placeholder.LOADING && !hasLoadedLibrary) {
                SearchableTopAppBar(
                    contentPadding = contentPadding.withoutTopInset(),
                    appBarReveal = appBarProgress,
                    placeholder = stringResource(Res.string.songs_search),
                    searchState = holders.songListState.songsSearch,
                    onReachChanged = { appBarReach = it },
                    areClosedSearchActionsShown = isSelecting || !isPerformanceModeEnabled && placeholder.allowsNewItemMenu,
                    // The search is where most of a selection is put together, so its menu stays while the search is open.
                    areClosedSearchActionsKeptInSearch = isSelecting,
                    areClosedSearchActionsDetached = !isSelecting,
                    closedSearchActions = {
                        ClosedSearchActions(
                            holders = holders,
                            isSelecting = isSelecting,
                            songGroups = songGroups,
                            selection = selection,
                            layout = layout,
                            isEditingSongs = isEditingSongs,
                        )
                    },
                    actions = {
                        // Read here rather than by the screen, so that a preference changing recomposes the bar's
                        // actions alone.
                        val userPreferences by holders.userPreferences.collectAsStateWithLifecycle()
                        SongSortMenu(
                            modifier = Modifier.overlappingAction(),
                            selected = userPreferences?.sortingMode,
                            onSelected = { sortingMode ->
                                sortChangeReveal.onSortPicked(
                                    listState = listState,
                                    songGroups = shownSongGroups,
                                    isRevealed = !isSearchOpen, isReselected = sortingMode == userPreferences?.sortingMode,
                                )
                                holders.preferencesController.setSortingMode(sortingMode)
                            },
                        )
                        SongFiltersAction(
                            isShown = hasSongFilters,
                            hasLoadedLibrary = hasLoadedLibrary,
                            isSongFilterActive = isSongFilterActive,
                            badgeRecession = badgeRecession,
                            onClick = { holders.dialogHost.showDialog(DialogType.SongFilters) },
                        )
                        ReadOnlyPillMark(isShown = isPerformanceModeEnabled) { holders.dialogHost.showDialog(DialogType.Preferences.forReadOnly(PreferencesContext.LISTS)) }
                    },
                )
            }
        }
    }
    SelectionBackHandler(
        isBackEnabled = { isSelecting && !isSearchOpen && visibleDialog.value == null && !overlayState.isAnyMenuOpen },
        onBackCompleted = holders.songSelection::end,
    )
}

/**
 * How far the app bar is filled in ([animateAppBarReveal]), except that before the search has ever opened it is there or
 * not at once: loading can replace a headerless placeholder with the first section, which is laid out fully expanded on
 * its first frame, so that the grid cannot retain a collapsed first row.
 *
 * One lambda for good, which reads what changes where the list is laid out and drawn: every row is handed what is made of
 * it, so a new one would compose them all again in the frames the search is opening in.
 */
@Composable
private fun rememberAppBarProgress(songsSearch: SearchState, isSearchOpen: Boolean, isHeaderless: Boolean): () -> Float {
    val appBarReveal = animateAppBarReveal(
        searchState = songsSearch,
        isShownWithoutSearch = isHeaderless,
    )
    val hasOpenedSearch = remember { mutableStateOf(isSearchOpen) }
    SideEffect { if (isSearchOpen) hasOpenedSearch.value = true }
    val isHeaderlessBeforeSearch = rememberUpdatedState(isHeaderless)
    return remember(appBarReveal) {
        { if (hasOpenedSearch.value) appBarReveal.value else if (isHeaderlessBeforeSearch.value) 1f else 0f }
    }
}

/**
 * In a scope of its own, as are the back handlers: the open dialog is read only where it is needed, never by the screen,
 * so that a sheet opening recomposes these alone rather than the screen and its list.
 */
@Composable
private fun HideKeyboardUnderNoDialog(listState: LazyGridState, visibleDialog: State<DialogType?>) =
    HideKeyboardWhenScrolledDown(listState, isEnabled = visibleDialog.value == null)

/** Ends the selection mode on back, in a scope of its own for the same reason. */
@Composable
private fun SelectionBackHandler(isBackEnabled: () -> Boolean, onBackCompleted: () -> Unit) = NavigationBackHandler(
    state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
    isBackEnabled = isBackEnabled(),
    onBackCompleted = onBackCompleted,
)

/** The New button, or in the selection mode the selection's menu, which the bar's closed search shows. */
@Composable
private fun ClosedSearchActions(
    holders: SongsHolders,
    isSelecting: Boolean,
    songGroups: SongGroups,
    selection: Set<String>?,
    layout: ListLayout,
    isEditingSongs: Boolean,
) = AnimatedContent(
    targetState = isSelecting,
    // Unclipped, so that the New button's circle shrinks away whole rather than cut by the narrower
    // menu, and scaled, so that it is out of the way of the menu fading in where it stood. Resized on the
    // search's spring, which the bar moves the search action and the pill's end on as the two swap.
    transitionSpec = {
        fadeIn() + scaleIn(initialScale = SELECTION_MENU_SWAP_SCALE) togetherWith
            fadeOut(tween(SELECTION_MENU_FADE_OUT_MILLIS)) + scaleOut(targetScale = SELECTION_MENU_SWAP_SCALE) using
            SizeTransform(clip = false) { _, _ -> searchTravelSpec(visibilityThreshold = IntSize.VisibilityThreshold) }
    },
) { isShowingSelectionMenu ->
    if (isShowingSelectionMenu) {
        val userPreferences by holders.userPreferences.collectAsStateWithLifecycle()
        val selectableFileNames = remember(songGroups) { songGroups.selectableFileNames }
        val ticked = selection.orEmpty()
        SongSelectionMenu(
            isRoomy = layout.columnCount > 1,
            canSelectAll = selectableFileNames.any { it !in ticked },
            hasSelection = ticked.isNotEmpty(),
            areActionsEnabled = ticked.isNotEmpty() && !isEditingSongs,
            areSetlistsEnabled = userPreferences?.areSetlistsEnabled != false,
            onSelectAll = { holders.songSelection.select(selectableFileNames) },
            onDeselectAll = holders.songSelection::deselectAll,
            onChooseSetlists = holders.showSelectionSetlists,
            onManageTags = holders.showSelectionTags,
            onManageLanguages = holders.showSelectionLanguages,
            onExport = holders.exportSelection,
        )
    } else {
        val clipboardReader = rememberClipboardTextReader()
        NewItemMenu(
            contentDescription = stringResource(Res.string.songs_new_song),
            createLabel = stringResource(Res.string.songs_create_song),
            onCreate = { holders.dialogHost.showDialog(DialogType.NewSong) },
            onImport = holders.importController::importFiles,
            onPaste = { holders.pastedSongController.newSongFromClipboard(clipboardReader) },
        )
    }
}

/**
 * The action that opens the filters in a sheet, on every screen size. While a filter is on its funnel is filled in and
 * carries a badge in the accent color, since a filter hides songs for the moment rather than as a standing preference,
 * and a list that is shorter than the library with nothing on screen saying why reads as songs having gone missing. The
 * badge is not Material's default error red: nothing is wrong, the list is only narrowed. A back gesture that would
 * reset the filters fades the badge and the fill with the finger ([badgeRecession], see [songFilterBackRecession]).
 */
@Composable
private fun SongFiltersAction(
    isShown: Boolean,
    hasLoadedLibrary: Boolean,
    isSongFilterActive: Boolean,
    badgeRecession: () -> Float,
    onClick: () -> Unit,
) = AnimatedVisibility(
    // The last tag leaving the library takes the filters with it while the list is being looked at, but the first one
    // arriving with the library is no change anybody made.
    modifier = Modifier.overlappingAction(),
    visible = isShown,
    enter = if (hasLoadedLibrary) fadeIn() + expandHorizontally() else EnterTransition.None,
) {
    SongFiltersButton(isSongFilterActive = isSongFilterActive, badgeRecession = badgeRecession, onClick = onClick)
}

/** The funnel itself, filled and badged while a filter is on. */
@Composable
private fun SongFiltersButton(
    isSongFilterActive: Boolean,
    badgeRecession: () -> Float,
    onClick: () -> Unit,
) = PillIconButton(
    tooltip = stringResource(Res.string.songs_filter),
    onClick = onClick,
) {
    BadgedBox(
        badge = {
            AnimatedVisibility(
                visible = isSongFilterActive,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut(),
            ) {
                Badge(
                    modifier = Modifier.graphicsLayer { alpha = 1f - badgeRecession() },
                    containerColor = MaterialTheme.colorScheme.primary,
                )
            }
        },
    ) {
        // The two funnels are faded by hand rather than by a Crossfade, so that a back gesture can take the fill away
        // with the finger and the fade a completed one starts carries on from wherever the gesture left it.
        val activeFill = animateFloatAsState(
            targetValue = if (isSongFilterActive) 1f else 0f,
            animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        )
        val fill = { minOf(activeFill.value, 1f - badgeRecession()) }
        Box {
            Icon(
                modifier = Modifier.graphicsLayer { alpha = 1f - fill() },
                painter = painterResource(Res.drawable.ic_filter_outline),
                contentDescription = if (isSongFilterActive) null else stringResource(Res.string.songs_filter),
            )
            Icon(
                modifier = Modifier.graphicsLayer { alpha = fill() },
                painter = painterResource(Res.drawable.ic_filter),
                // The badge and the fill are drawn and nothing else, so a screen reader would otherwise never hear that
                // the list is narrowed.
                contentDescription = if (isSongFilterActive) stringResource(Res.string.songs_filter_active) else null,
            )
        }
    }
}

/** How small the New button and the selection menu are as they cross fade into each other. */
private const val SELECTION_MENU_SWAP_SCALE = 0.6f

/** How long the outgoing one of the two takes to fade, quicker than the pill reaches under it. */
private const val SELECTION_MENU_FADE_OUT_MILLIS = 120
