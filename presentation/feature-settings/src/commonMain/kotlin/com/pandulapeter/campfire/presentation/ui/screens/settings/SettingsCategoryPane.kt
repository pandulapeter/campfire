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

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Badge
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.ui.components.TOOL_PAGE_PADDING
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.collapsingVertically
import com.pandulapeter.campfire.presentation.ui.components.only
import com.pandulapeter.campfire.presentation.ui.components.shrinkToFit
import com.pandulapeter.campfire.presentation.ui.navigation.SettingsCategory
import com.pandulapeter.campfire.presentation.ui.settingsPage.LocalStickySectionTitles
import com.pandulapeter.campfire.presentation.ui.settingsPage.PAGE_TOP_PADDING
import com.pandulapeter.campfire.presentation.ui.settingsPage.SETTINGS_CATEGORY_PANE_WIDTH
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSection
import com.pandulapeter.campfire.presentation.ui.settingsPage.rememberStickySectionTitles
import com.pandulapeter.campfire.presentation.ui.settingsPage.stickySectionTitlesViewport

/**
 * The categories of the settings screen at its start, for a window wide enough to hold the open one's page next to them,
 * grouped as the [SettingsCategoryList] is but without its lines, the page itself saying what is in it. It is
 * [SETTINGS_CATEGORY_PANE_WIDTH] wide, so that the page beside it can be told how much room it has left, and scrolls on
 * its own where the window is too short for every category, its groups' titles pinned as the sections' of the page are.
 *
 * @param isKeyboard Whether the Chords category's icon is the keyboard's, as the Chords screen's is.
 * @param badgedCategory A category holding something that waits for an answer, marked with a dot.
 */
@Composable
internal fun SettingsCategoryPane(
    modifier: Modifier = Modifier,
    scrollState: ScrollState,
    contentPadding: PaddingValues,
    categories: List<SettingsCategory>,
    openCategory: SettingsCategory,
    badgedCategory: SettingsCategory?,
    isKeyboard: Boolean,
    onCategorySelected: (SettingsCategory) -> Unit,
) {
    val stickyTitles = rememberStickySectionTitles(
        scrollState = scrollState,
        backgroundColor = MaterialTheme.colorScheme.background,
        topInset = contentPadding.calculateTopPadding(),
        topRoom = PAGE_TOP_PADDING,
    )
    Column(
        modifier = modifier
            .fillMaxHeight()
            .stickySectionTitlesViewport(stickyTitles)
            .bounceVerticalScroll(scrollState)
            // The room at the top is one padding with the inset, rounded as the titles' pinned place is, or the first would
            // move by a pixel as it is pinned.
            .padding(contentPadding.only(start = true, top = true, end = true, bottom = true, extraTop = PAGE_TOP_PADDING))
            .width(SETTINGS_CATEGORY_PANE_WIDTH)
            .padding(start = TOOL_PAGE_PADDING, end = 12.dp, bottom = PAGE_TOP_PADDING),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CompositionLocalProvider(LocalStickySectionTitles provides stickyTitles) {
            rememberSettingsCategoryPresences(categories).groupBy { it.category.group }.forEach { (group, items) ->
                key(group) {
                    SettingsSection(title = stringResource(group.title), titlePadding = TITLE_PADDING) {
                        items.forEach { item ->
                            key(item.category) {
                                NavigationDrawerItem(
                                    // The gap is the item's own, so that it closes with the item.
                                    modifier = Modifier.collapsingVertically(item.presence).padding(top = 4.dp),
                                    label = {
                                        Text(text = item.category.label(), maxLines = 1, overflow = TextOverflow.Ellipsis, autoSize = LocalTextStyle.current.fontSize.shrinkToFit())
                                    },
                                    icon = { SettingsCategoryIcon(category = item.category, isKeyboard = isKeyboard) },
                                    selected = item.category == openCategory,
                                    // A drawer item cannot be disabled, and a category on its way out has no page left to open.
                                    onClick = { if (item.isShown) onCategorySelected(item.category) },
                                    badge = if (item.category == badgedCategory) ({ Badge() }) else null,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** On the keyline of the drawer items' icons. */
private val TITLE_PADDING = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp)
