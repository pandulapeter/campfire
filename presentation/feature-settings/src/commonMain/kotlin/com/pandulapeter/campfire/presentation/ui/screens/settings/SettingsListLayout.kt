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
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.presentation.ui.components.only
import com.pandulapeter.campfire.presentation.ui.navigation.Navigator
import com.pandulapeter.campfire.presentation.ui.navigation.SettingsCategory
import com.pandulapeter.campfire.presentation.ui.screens.withoutTopInset
import com.pandulapeter.campfire.presentation.ui.sync.SyncController

/**
 * The settings screen where the window is too narrow for a page beside its categories: the [SettingsCategoryList], and a
 * category's page in its place once one is picked, under a header that names it and leads back.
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
    rememberTransition(rememberCategoryTransition(navigator = navigator, backProgress = backProgress)).AnimatedContent(
        modifier = modifier.fillMaxSize(),
        transitionSpec = { categoryTransition(motionScheme) },
    ) { category ->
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

/**
 * A page comes from the end and the list gives way towards the start, and the other way round on the way back. Only a
 * short way, fading: the pages are part of one screen, so a whole one is not dealt over another as the app's screens are.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun AnimatedContentTransitionScope<SettingsCategory?>.categoryTransition(motionScheme: MotionScheme) =
    (if (targetState == null) SlideDirection.End else SlideDirection.Start).let { direction ->
        (slideIntoContainer(direction, motionScheme.defaultSpatialSpec()) { it / SLIDE_DIVISOR } + fadeIn(motionScheme.defaultEffectsSpec())) togetherWith
            (slideOutOfContainer(direction, motionScheme.defaultSpatialSpec()) { it / SLIDE_DIVISOR } + fadeOut(motionScheme.defaultEffectsSpec()))
    }

/** How many of its slides would make the screen's width. */
private const val SLIDE_DIVISOR = 8
