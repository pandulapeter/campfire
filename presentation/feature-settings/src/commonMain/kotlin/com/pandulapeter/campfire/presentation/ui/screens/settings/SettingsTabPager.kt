/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.settings

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalLayoutDirection
import com.pandulapeter.campfire.presentation.ui.components.rememberRetainedScrollState
import com.pandulapeter.campfire.presentation.ui.navigation.Navigator
import com.pandulapeter.campfire.presentation.ui.navigation.SettingsTab
import com.pandulapeter.campfire.presentation.ui.components.bounceScrollableContent
import com.pandulapeter.campfire.presentation.ui.components.holdingVerticalWheelScrolls
import com.pandulapeter.campfire.presentation.ui.components.only
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/**
 * The tabs of the settings screen where the window is too narrow for [SettingsCategoryPane]: a row of tabs with one
 * page of a pager under each. It keeps its own pager state, so that the tab set by the pane is what it opens on when a
 * window narrows and the pane's choice is never overwritten by a pager that was left behind.
 *
 * Every page is composed with the screen ([HorizontalPager]'s `beyondViewportPageCount` covers them all), so a tab is
 * never first composed as it is swiped to.
 *
 * @param contentPadding The window insets left to the screen: the pager stands below the top one, and its row of tabs
 *   keeps clear of the start and the end ones.
 * @param backProgress How far a predictive back gesture towards the first tab has come, or null while there is none. The
 *   pages follow it the whole way from the open tab to the first, the tabs between them passing by the way a press on
 *   the first tab passes them.
 */
@Composable
internal fun SettingsTabPager(
    modifier: Modifier = Modifier,
    navigator: Navigator,
    tabs: List<SettingsTab>,
    badgedTab: SettingsTab?,
    contentPadding: PaddingValues,
    backProgress: () -> Float?,
    onSelectedTabPressed: (SettingsTab) -> Unit,
    page: @Composable (SettingsTab) -> Unit,
) {
    val pagerState = rememberPagerState(initialPage = tabs.indexOf(navigator.settingsTab).coerceAtLeast(0)) { tabs.size }
    // What the effects read: they outlive a change of the tabs, which a feature switched on or off in here makes.
    val latestTabs by rememberUpdatedState(tabs)
    val coroutineScope = rememberCoroutineScope()
    // Every time the pages come to rest rather than once as the screen is left, because the web build's address names
    // the tab that is open. The settled page, so that a swipe is one change of address rather than two.
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page -> latestTabs.getOrNull(page)?.let { navigator.settingsTab = it } }
    }
    // The other direction: the wide layout's pane and the web build's address set the tab from outside, and the pager
    // has to follow it, which it only does for a value it did not settle on itself. Latest, so that a swipe interrupting
    // the animation ends that animation rather than the collector (see the settings screen's scroll to top requests).
    LaunchedEffect(pagerState) {
        snapshotFlow { navigator.settingsTab }.collectLatest {
            val page = latestTabs.indexOf(it)
            if (page >= 0 && page != pagerState.targetPage) pagerState.animateScrollToPage(page)
        }
    }
    // The gesture scrolls the pages inside one scroll that lasts as long as it does, rather than snapping them frame by
    // frame, since the settled page only stays put while a scroll is in progress and would otherwise write every tab
    // passed on the way into settingsTab - the first tab among them, which would end the gesture's handler halfway through.
    // Letting go ends that scroll wherever the pages are, and they animate on from there: to the first tab, which the handler
    // has just made the tab, or back to the tab the gesture started on when it was cancelled.
    LaunchedEffect(pagerState) {
        snapshotFlow { backProgress() != null }.collectLatest { isGestureInProgress ->
            val tabPage = latestTabs.indexOf(navigator.settingsTab).coerceAtLeast(0)
            if (isGestureInProgress) {
                pagerState.scroll {
                    snapshotFlow { backProgress() }.filterNotNull().collect { progress ->
                        val pageWidth = pagerState.layoutInfo.pageSize + pagerState.layoutInfo.pageSpacing
                        val position = pagerState.currentPage + pagerState.currentPageOffsetFraction
                        scrollBy((tabPage * (1f - progress) - position) * pageWidth)
                    }
                }
            } else if (pagerState.currentPage != tabPage || pagerState.currentPageOffsetFraction != 0f) {
                pagerState.animateScrollToPage(tabPage)
            }
        }
    }
    val layoutDirection = LocalLayoutDirection.current
    Column(modifier = modifier.fillMaxSize().padding(contentPadding.only(top = true))) {
        // The tab being headed for rather than the one on screen, so that its name lights up the moment it is pressed
        // instead of waiting for the pages to pass the halfway point; the indicator follows the pages themselves.
        SettingsTabRow(
            scrollState = rememberRetainedScrollState(navigator.settingsSession.tabRow),
            tabs = tabs,
            selectedTab = tabs[pagerState.targetPage],
            indicatorPosition = { pagerState.currentPage + pagerState.currentPageOffsetFraction },
            // The library is not synced until a run that stopped to ask whether its deletions are meant has been
            // answered, and the question is in the sync section, which may be a tab away.
            badgedTab = badgedTab,
            label = { it.label() },
            startPadding = contentPadding.calculateStartPadding(layoutDirection),
            endPadding = contentPadding.calculateEndPadding(layoutDirection),
            onTabSelected = {
                val page = tabs.indexOf(it)
                if (page == pagerState.targetPage) onSelectedTabPressed(it) else coroutineScope.launch { pagerState.animateScrollToPage(page) }
            },
        )
        HorizontalPager(
            modifier = Modifier.bounceScrollableContent(pagerState, Orientation.Horizontal)
                .weight(1f)
                .fillMaxWidth(),
            state = pagerState,
            beyondViewportPageCount = tabs.size - 1,
            key = { tabs[it] },
        ) { index ->
            // A page at the end of its scroll would hand a trackpad's vertical swipe to the pager, which turns pages by
            // the swipe's sideways drift. Every page is composed and placed, so Tab and Shift+Tab past the open page's
            // ends would go on into another one's rows, the pager turning to it under the keyboard: focus enters only the
            // page being headed for, and leaves the open one for the tab row or the chrome instead.
            Box(
                modifier = Modifier.fillMaxSize()
                    .holdingVerticalWheelScrolls()
                    .focusProperties { onEnter = { if (index != pagerState.targetPage) cancelFocusChange() } }
                    .focusGroup(),
                propagateMinConstraints = true,
            ) { page(tabs[index]) }
        }
    }
}
