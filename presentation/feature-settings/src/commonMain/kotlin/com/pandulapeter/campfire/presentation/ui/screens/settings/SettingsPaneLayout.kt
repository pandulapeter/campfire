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

import androidx.compose.animation.Crossfade
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.rememberTransition
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import com.pandulapeter.campfire.presentation.ui.components.only
import com.pandulapeter.campfire.presentation.ui.components.rememberRetainedScrollState
import com.pandulapeter.campfire.presentation.ui.navigation.Navigator
import com.pandulapeter.campfire.presentation.ui.navigation.SettingsCategory

/**
 * The settings screen where the window has room for a [SettingsCategoryPane] and a page beside it, the way a list and its
 * detail sit side by side. A category picked changes the page in place, a fade rather than a move, since the pane stays.
 *
 * @param backProgress How far a predictive back gesture towards the first category has come, or null while there is none.
 * @param onOpenCategoryPressed A press on the category already open, which takes its page to the top.
 */
@OptIn(ExperimentalAnimationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SettingsPaneLayout(
    modifier: Modifier = Modifier,
    navigator: Navigator,
    categories: List<SettingsCategory>,
    badgedCategory: SettingsCategory?,
    isKeyboard: Boolean,
    contentPadding: PaddingValues,
    backProgress: () -> Float?,
    onOpenCategoryPressed: (SettingsCategory) -> Unit,
    page: @Composable (SettingsCategory, PaddingValues) -> Unit,
) = Row(modifier = modifier.fillMaxSize()) {
    val openCategory = navigator.settingsCategory ?: SettingsCategory.HOME
    val pagePadding = contentPadding.only(top = true, bottom = true, extraEnd = contentPadding.calculateEndPadding(LocalLayoutDirection.current))
    SettingsCategoryPane(
        scrollState = rememberRetainedScrollState(navigator.settingsSession.pane),
        contentPadding = contentPadding.only(start = true, top = true, bottom = true),
        categories = categories,
        openCategory = openCategory,
        badgedCategory = badgedCategory,
        isKeyboard = isKeyboard,
        // The first one is what no category picked shows, see Navigator.settingsCategory.
        onCategorySelected = { if (it == openCategory) onOpenCategoryPressed(it) else navigator.settingsCategory = it.takeIf { category -> category != SettingsCategory.HOME } },
    )
    rememberTransition(rememberCategoryTransition(navigator = navigator, backProgress = backProgress)).Crossfade(
        modifier = Modifier.weight(1f),
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
    ) { category -> page(category ?: SettingsCategory.HOME, pagePadding) }
}
