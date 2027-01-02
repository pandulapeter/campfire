/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.settingsPage

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.components.list.LIST_ITEM_KEYLINE

/**
 * One group of settings, under its [title]: each page of the settings screen is a column of these, and so are the
 * Metronome's and the Tuner's pages, so that every page of rows reads alike, and the title says what the rows have in
 * common rather than which page they are on.
 *
 * The rows lie on the screen itself rather than on a card of their own, so a row's ripple and its text keep the
 * keylines of the app bar and of every list in the app.
 *
 * On a page that pins its titles ([LocalStickySectionTitles]: the settings' pages, the Preferences' pages, the
 * Metronome, and the category pane) the title stays at the page's top while its rows are read ([StickySettingsSection]).
 *
 * @param titlePadding For rows that keep another keyline or gap than a list item's (the category pane's).
 */
@Composable
fun SettingsSection(
    modifier: Modifier = Modifier,
    title: String,
    titlePadding: PaddingValues = TITLE_PADDING,
    content: @Composable ColumnScope.() -> Unit,
) {
    val stickyTitles = LocalStickySectionTitles.current
    if (stickyTitles != null) {
        StickySettingsSection(modifier = modifier, title = title, titlePadding = titlePadding, titles = stickyTitles, content = content)
    } else {
        Column(modifier = modifier.fillMaxWidth()) {
            SettingsSectionTitle(text = title, contentPadding = titlePadding)
            content()
        }
    }
}

/**
 * Close to the first row, which pads itself like a list item: the gap between two stacked sections is what sets the
 * title apart from the section above it.
 */
private val TITLE_PADDING = PaddingValues(start = LIST_ITEM_KEYLINE, end = LIST_ITEM_KEYLINE, top = 8.dp)
