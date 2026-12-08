/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch

/**
 * The Backing screen's tabs over a page each, both composed all along, so a page keeps where it was scrolled and the
 * sheets it hosts, and a switch never touches the player: the loop plays on through it. Only the tabs turn the pages,
 * never a swipe, since a sideways drag on the step grid scrolls its bars, and one past their end would otherwise turn
 * the page under the bar being edited.
 */
@Composable
internal fun BackingTabPager(
    modifier: Modifier = Modifier,
    pagerState: PagerState,
    contentPadding: PaddingValues,
    page: @Composable (BackingTab) -> Unit,
) = Column(modifier = modifier) {
    val coroutineScope = rememberCoroutineScope()
    BackingTabRow(
        selectedTab = BackingTab.entries[pagerState.targetPage],
        contentPadding = contentPadding,
        onTabSelected = { tab ->
            if (tab.ordinal != pagerState.targetPage) {
                println("Backing tab switched: ${tab.id}")
                coroutineScope.launch { pagerState.animateScrollToPage(tab.ordinal) }
            }
        },
    )
    HorizontalPager(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        state = pagerState,
        userScrollEnabled = false,
        beyondViewportPageCount = BackingTab.entries.size - 1,
        key = { BackingTab.entries[it] },
    ) {
        Box(modifier = Modifier.fillMaxSize(), propagateMinConstraints = true) { page(BackingTab.entries[it]) }
    }
}
