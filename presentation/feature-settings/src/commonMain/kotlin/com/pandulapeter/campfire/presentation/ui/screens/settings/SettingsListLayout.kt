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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.rememberTransition
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.pandulapeter.campfire.presentation.ui.components.only
import com.pandulapeter.campfire.presentation.ui.components.cardPopTransition
import com.pandulapeter.campfire.presentation.ui.components.cardPushTransition
import com.pandulapeter.campfire.presentation.ui.components.coveredScreenScrimColor
import com.pandulapeter.campfire.presentation.ui.components.ignoringTouchesWhile
import com.pandulapeter.campfire.presentation.ui.components.predictiveCardPopTransition
import com.pandulapeter.campfire.presentation.ui.navigation.Navigator
import com.pandulapeter.campfire.presentation.ui.navigation.SettingsCategory
import com.pandulapeter.campfire.presentation.ui.screens.withoutTopInset
import com.pandulapeter.campfire.presentation.ui.sync.SyncController

/**
 * The settings screen where the window is too narrow for a page beside its categories: the [SettingsCategoryList], and a
 * category's page as a card over it once one is picked, under a header that names it and leads back. The navigation
 * chrome stays beside both, since the pages are still the Settings tab.
 *
 * @param backProgress How far a predictive back gesture towards the list has come, or null while there is none.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SettingsListLayout(
    modifier: Modifier = Modifier,
    navigator: Navigator,
    categories: List<SettingsCategory>,
    badgedCategory: SettingsCategory?,
    isKeyboard: Boolean,
    syncController: SyncController,
    listScrollState: ScrollState,
    contentPadding: PaddingValues,
    backProgress: () -> Float?,
    page: @Composable (SettingsCategory, PaddingValues) -> Unit,
) {
    val motionScheme = MaterialTheme.motionScheme
    val scrimColor = coveredScreenScrimColor(MaterialTheme.colorScheme.scrim)
    rememberTransition(rememberCategoryTransition(navigator = navigator, backProgress = backProgress)).AnimatedContent(
        modifier = modifier.fillMaxSize(),
        transitionSpec = { categoryTransition(motionScheme, scrimColor, isBackGesture = backProgress() != null) },
    ) { category ->
        // Opaque, or the list would show through the page sliding over it. Neither takes a touch while they move, or the
        // second tap of a double tap on Back would open whatever row of the list it landed on.
        Surface(
            modifier = Modifier.fillMaxSize().ignoringTouchesWhile { transition.isRunning || transition.currentState != transition.targetState },
            color = MaterialTheme.colorScheme.background,
        ) {
            if (category == null) {
                SettingsCategoryList(
                    categories = categories,
                    badgedCategory = badgedCategory,
                    isKeyboard = isKeyboard,
                    syncController = syncController,
                    scrollState = listScrollState,
                    contentPadding = contentPadding,
                    onCategorySelected = { navigator.settingsCategory = it },
                )
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    SettingsPageHeader(
                        modifier = Modifier.padding(contentPadding.only(start = true, top = true, end = true)),
                        title = category.label(),
                        onBack = navigator::navigateBack,
                    )
                    page(category, contentPadding.withoutTopInset())
                }
            }
        }
    }
}

/**
 * A page is dealt over the list, and taken off it again, as the app's other cards are (`CardTransitions.kt`), following
 * the finger where [isBackGesture].
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun AnimatedContentTransitionScope<SettingsCategory?>.categoryTransition(
    motionScheme: MotionScheme,
    scrimColor: Color,
    isBackGesture: Boolean,
) = when {
    targetState != null -> cardPushTransition(motionScheme, scrimColor, targetZIndex = PAGE_Z_INDEX)
    isBackGesture -> predictiveCardPopTransition(scrimColor, targetZIndex = LIST_Z_INDEX)
    else -> cardPopTransition(motionScheme, scrimColor, targetZIndex = LIST_Z_INDEX)
}

private const val LIST_Z_INDEX = 0f
private const val PAGE_Z_INDEX = 1f
