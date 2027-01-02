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

import com.pandulapeter.campfire.presentation.ui.dialogs.PreferencesContext
import com.pandulapeter.campfire.presentation.ui.components.appBar.ReadOnlyPillMark
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.pandulapeter.campfire.presentation.ui.screens.belowTopInset
import com.pandulapeter.campfire.presentation.ui.screens.rememberSetlistActionHandler
import com.pandulapeter.campfire.presentation.ui.screens.rememberSongActionHandler
import com.pandulapeter.campfire.presentation.ui.screens.withoutTopInset
import com.pandulapeter.campfire.presentation.ui.components.menu.LocalOverlayState
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.setlists_create_setlist
import com.pandulapeter.campfire.presentation.resources.setlists_new_setlist
import com.pandulapeter.campfire.presentation.resources.setlists_search
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.components.appBar.AppBarOverlap
import com.pandulapeter.campfire.presentation.ui.components.list.ListUnderAppBar
import com.pandulapeter.campfire.presentation.ui.components.menu.NewItemMenu
import com.pandulapeter.campfire.presentation.ui.components.HideKeyboardWhenScrolledDown
import com.pandulapeter.campfire.presentation.ui.components.Placeholder
import com.pandulapeter.campfire.presentation.ui.components.list.ListLayout
import com.pandulapeter.campfire.presentation.ui.components.appBar.SearchableTopAppBar
import com.pandulapeter.campfire.presentation.ui.components.menu.SetlistSortMenu
import com.pandulapeter.campfire.presentation.ui.components.list.allowsNewItemMenu
import com.pandulapeter.campfire.presentation.ui.components.appBar.animateAppBarReveal
import com.pandulapeter.campfire.presentation.ui.components.menu.overlappingAction
import com.pandulapeter.campfire.presentation.ui.components.list.animateScrollToTop
import com.pandulapeter.campfire.presentation.ui.components.rememberRetainedLazyGridState
import com.pandulapeter.campfire.presentation.ui.components.appBar.underAppBar
import com.pandulapeter.campfire.presentation.localization.stringResource
import kotlinx.coroutines.flow.collectLatest

@Composable
fun SetlistsScreen(
    modifier: Modifier = Modifier,
    holders: SetlistsHolders,
    layout: ListLayout,
    contentPadding: PaddingValues,
) {
    val listState = rememberRetainedLazyGridState(holders.setlistsController.setlistsScrollPosition)
    val isPerformanceModeEnabled by holders.preferencesController.isPerformanceModeEnabled.collectAsStateWithLifecycle()
    val setlistsPlaceholder by holders.setlistsController.setlistsPlaceholder.collectAsStateWithLifecycle()
    val listedSetlists by holders.setlistsController.setlistsWithSongs.collectAsStateWithLifecycle()
    // The read rather than the placeholder: an import into a library with no setlists shows the loading placeholder
    // too, and the bar keyed on that would be built afresh as the import ends, an open search field with it.
    val isAwaitingSetlists = setlistsPlaceholder == Placeholder.LOADING && !listedSetlists.isLibraryRead
    val visibleDialog by holders.dialogHost.visibleDialog.collectAsStateWithLifecycle()
    val keyboardController = LocalSoftwareKeyboardController.current
    // Not saveable: returning to this screen always starts in browsing mode.
    val reorderingSetlistFileName = holders.setlistsController.reorderingSetlistFileName
    val isScreenActive by remember(holders) { derivedStateOf { holders.navigator.backStack.lastOrNull() == CampfireDestination.Setlists } }
    val isReordering = reorderingSetlistFileName != null && isScreenActive && !isPerformanceModeEnabled
    val isSearchOpen by holders.setlistsController.setlistsSearch.isOpen.collectAsStateWithLifecycle()
    val userPreferences by holders.userPreferences.collectAsStateWithLifecycle()
    LaunchedEffect(isSearchOpen) {
        if (isSearchOpen) holders.setlistsController.reorderingSetlistFileName = null
    }
    LaunchedEffect(userPreferences?.setlistSortingMode) {
        holders.setlistsController.reorderingSetlistFileName = null
    }
    HideKeyboardWhenScrolledDown(listState, isEnabled = visibleDialog == null)
    SetlistRevealEffect(listState, listedSetlists, isPerformanceModeEnabled, holders.setlistsController)
    LaunchedEffect(holders, listState) {
        // Latest, for the reason the settings screen gives.
        holders.navigator.scrollToTopRequests.collectLatest { if (it.destination == CampfireDestination.Setlists) listState.animateScrollToTop() }
    }
    // See the songs screen: how far the app bar's buttons reach in over a pinned header, which it narrows to clear.
    var appBarReach by remember { mutableStateOf(0.dp) }
    val appBarReveal = animateAppBarReveal(
        searchState = holders.setlistsController.setlistsSearch,
        isShownWithoutSearch = setlistsPlaceholder != null,
    )
    // Built lazily and read only while the lists lay out, so that the bar's spring moves the headers and the scroller
    // without recomposing the list on every one of its frames.
    val appBarOverlap: () -> AppBarOverlap = remember(appBarReveal) {
        { AppBarOverlap.of(reach = appBarReach, appBarReveal = appBarReveal.value) }
    }
    ListUnderAppBar(
        modifier = modifier.fillMaxSize().belowTopInset(contentPadding),
        list = {
            SetlistList(
                modifier = Modifier.fillMaxSize().underAppBar { appBarReveal.value },
                setlistsController = holders.setlistsController,
                libraryState = holders.libraryState,
                newerVersionItem = { state, hasLoaded, fade -> newerVersionItem(holders.newerVersionFiles, holders.openUrl, state, hasLoaded, fade) },
                sharedSetlistKeysFlow = holders.sharedSetlistKeys,
                userPreferencesFlow = holders.userPreferences,
                preferencesController = holders.preferencesController,
                playingOverridesFlow = holders.overrides.playingOverrides,
                dialogHost = holders.dialogHost,
                setlistActions = rememberSetlistActionHandler(holders.dialogHost, holders.setlistsController, holders.followedLinksController),
                songActions = rememberSongActionHandler(holders.editorSession, holders.songFilesController, holders.dialogHost, holders.followedLinksController),
                importController = holders.importController,
                songRenderer = holders.songRenderer,
                navigator = holders.navigator,
                listState = listState,
                columnCount = layout.columnCount,
                contentPadding = contentPadding.withoutTopInset(),
                appBarOverlap = appBarOverlap,
                reorderingSetlistFileName = reorderingSetlistFileName,
                isReordering = isReordering,
                isScreenActive = isScreenActive,
                onReorderingSetlistChanged = {
                    holders.setlistsController.reorderingSetlistFileName = it
                    if (it != null) {
                        keyboardController?.hide()
                        holders.setlistsController.setlistsSearch.close()
                    }
                },
            )
        },
    ) {
        // Built afresh once the setlists first arrive, for the reason the songs screen gives.
        key(isAwaitingSetlists) {
            SearchableTopAppBar(
                contentPadding = contentPadding.withoutTopInset(),
                appBarReveal = { appBarReveal.value },
                placeholder = stringResource(Res.string.setlists_search),
                searchState = holders.setlistsController.setlistsSearch,
                isSearchEnabled = !isReordering,
                onReachChanged = { appBarReach = it },
                areClosedSearchActionsShown = !isPerformanceModeEnabled && setlistsPlaceholder.allowsNewItemMenu,
                areClosedSearchActionsDetached = true,
                closedSearchActions = {
                    NewItemMenu(
                        contentDescription = stringResource(Res.string.setlists_new_setlist),
                        createLabel = stringResource(Res.string.setlists_create_setlist),
                        onCreate = { holders.dialogHost.showDialog(DialogType.NewSetlist) },
                        onImport = holders.importController::importFiles,
                        onItemSelected = { holders.setlistsController.reorderingSetlistFileName = null },
                        isEnabled = !isReordering,
                    )
                },
                actions = {
                    SetlistSortMenu(
                        modifier = Modifier.overlappingAction(),
                        selected = userPreferences?.setlistSortingMode,
                        onSelected = holders.setlistsController::setSetlistSortingMode,
                        onSortingModeChanged = { holders.setlistsController.reorderingSetlistFileName = null },
                        isEnabled = !isReordering,
                    )
                    ReadOnlyPillMark(isShown = isPerformanceModeEnabled) { holders.dialogHost.showDialog(DialogType.Preferences.forReadOnly(PreferencesContext.LISTS)) }
                },
            )
        }
    }
    val backGesture = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
    NavigationBackHandler(
        state = backGesture,
        isBackEnabled = isReordering && visibleDialog == null && !LocalOverlayState.current.isAnyMenuOpen,
        onBackCompleted = { holders.setlistsController.reorderingSetlistFileName = null },
    )
}
