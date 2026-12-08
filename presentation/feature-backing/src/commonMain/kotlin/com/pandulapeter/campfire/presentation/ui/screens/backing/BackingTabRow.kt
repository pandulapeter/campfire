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

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_tab_chart
import com.pandulapeter.campfire.presentation.resources.backing_tab_groove

/**
 * The Backing screen's tabs, each as wide as its name and starting where the screen's other rows start, as the Settings
 * tabs do: two equal halves of a wide window would put the names a hand's width apart. Material's indicator slides to
 * the tab picked; the tab row has no divider, as no bar of the app does.
 *
 * @param selectedTab The tab being headed for rather than the one on screen, so its name lights up the moment it is
 *   picked.
 */
@Composable
internal fun BackingTabRow(
    modifier: Modifier = Modifier,
    selectedTab: BackingTab,
    contentPadding: PaddingValues,
    onTabSelected: (BackingTab) -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    PrimaryScrollableTabRow(
        modifier = modifier.fillMaxWidth().padding(end = contentPadding.calculateEndPadding(layoutDirection)),
        selectedTabIndex = selectedTab.ordinal,
        containerColor = Color.Transparent,
        edgePadding = contentPadding.calculateStartPadding(layoutDirection),
        divider = {},
    ) {
        BackingTab.entries.forEach { tab ->
            Tab(
                // Material's tab draws its hover and press feedback as a rectangle; the app's controls round theirs.
                modifier = Modifier.clip(MaterialTheme.shapes.medium),
                selected = tab == selectedTab,
                onClick = { onTabSelected(tab) },
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                text = {
                    Text(
                        text = stringResource(
                            when (tab) {
                                BackingTab.GROOVE -> Res.string.backing_tab_groove
                                BackingTab.CHART -> Res.string.backing_tab_chart
                            },
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        }
    }
}
