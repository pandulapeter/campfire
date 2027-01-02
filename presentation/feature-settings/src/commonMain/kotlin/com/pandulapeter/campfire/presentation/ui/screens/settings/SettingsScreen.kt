/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.settings

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.components.rememberRetainedScrollState
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.navigation.SettingsCategory
import com.pandulapeter.campfire.presentation.ui.settingsPage.AnimatedSettingsRow
import com.pandulapeter.campfire.presentation.ui.settingsPage.PageWidthLayout
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * The settings of the app by [SettingsCategory]. Once the screen has room for a page beside them, the categories are the
 * entries of a [SettingsCategoryPane] at its start with the picked one's page next to it ([SettingsPaneLayout]);
 * anywhere narrower they are a list, whose pages open in its place ([SettingsListLayout]). A row of tabs would hide most
 * of the categories past the window's edge, and say nothing of what is in them. Either way there is no app bar above
 * them: the screen has nothing to put in one but its name, which the navigation bar or rail already says.
 *
 * Everything a section draws is a state the view model already holds by the time its page opens, so the first frame of a
 * page is the page as it is rather than a guess that the next frame corrects - and what does change afterwards (a sync
 * run starting, the demo songs arriving) is animated inside its section by [AnimatedSettingsRow].
 *
 * @param layout What the width the screen settles at decides: whether the categories are a pane or a list.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    holders: SettingsHolders,
    layout: PageWidthLayout,
    contentPadding: PaddingValues,
    urlOpener: (String) -> Unit,
) {
    val userPreferences by holders.userPreferences.collectAsStateWithLifecycle()
    val categories = settingsCategories(userPreferences = userPreferences, isAudienceScreenSupported = holders.audienceController.targets.collectAsStateWithLifecycle().value != null, isMidiSupported = holders.midiController.isSupported)
    val navigator = holders.navigator
    LaunchedEffect(categories, layout.isWide) {
        // A category that cannot work is left out, and an address that names it, or one whose feature is switched off
        // while it is open, opens what the screen starts on. The wide layout starts on its first category.
        snapshotFlow { navigator.settingsCategory }.collect {
            if (it != null && (it !in categories || layout.isWide && it == SettingsCategory.HOME)) navigator.settingsCategory = null
        }
    }
    val listScrollState = rememberRetainedScrollState(navigator.settingsSession.list)
    val pageScrollStates = SettingsCategory.entries.associateWith { rememberRetainedScrollState(navigator.settingsSession.pages.getValue(it)) }
    LaunchedEffect(navigator, pageScrollStates, layout.isWide) {
        val startScrollState = if (layout.isWide) pageScrollStates.getValue(SettingsCategory.HOME) else listScrollState
        // Latest rather than plain collect: a finger that touches the page while it scrolls takes the scroll over, and
        // the animation it interrupts ends in a CancellationException, which inside a plain collect would end the whole
        // collector, and every later press of the item with it, without a word. collectLatest runs each request in a
        // child of its own, so an interruption ends that request alone.
        // A page scrolled down is first taken to its top, and only one already there goes on to where the screen starts.
        navigator.scrollToTopRequests.collectLatest {
            if (it.destination == CampfireDestination.Settings) {
                val currentScrollState = navigator.settingsCategory?.let(pageScrollStates::getValue) ?: startScrollState
                if (currentScrollState.canScrollBackward) {
                    currentScrollState.animateScrollTo(0)
                } else if (navigator.settingsCategory != null) {
                    navigator.settingsCategory = null
                    startScrollState.animateScrollTo(0)
                }
            }
        }
    }
    // Claims the gesture rather than leaving it to the back stack's handler, which would preview the screen giving way to
    // the songs while the finger is still down and then only close the category once it lifts. Registered whether or not
    // it is enabled, since a handler that comes and goes changes the order the dispatcher picks between handlers in.
    val backGesture = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
    NavigationBackHandler(
        state = backGesture,
        isBackEnabled = navigator.isSettingsBackToStart,
        onBackCompleted = navigator::navigateBack,
    )
    // How far a predictive back gesture out of the category has come, or null while there is none: both layouts preview
    // the step with it, so that the drag says what letting go will do, and the animation that follows a release picks
    // up from wherever the drag left the pages.
    val backProgress = remember(backGesture) {
        {
            (backGesture.transitionState as? NavigationEventTransitionState.InProgress)
                ?.takeIf { it.direction == NavigationEventTransitionState.TRANSITIONING_BACK }
                ?.latestEvent
                ?.progress
        }
    }
    val isSyncWaitingForUser by holders.syncController.isWaitingForUser.collectAsStateWithLifecycle()
    val badgedCategory = SettingsCategory.SYNC.takeIf { isSyncWaitingForUser }
    val isKeyboard = userPreferences?.instrument == UserPreferences.Instrument.KEYBOARD
    val coroutineScope = rememberCoroutineScope()
    val page: @Composable (SettingsCategory, PaddingValues) -> Unit = { category, pagePadding ->
        SettingsCategoryContent(
            holders = holders,
            category = category,
            scrollState = pageScrollStates.getValue(category),
            contentPadding = pagePadding,
            userPreferences = userPreferences,
            urlOpener = urlOpener,
        )
    }
    // Both layouts are drawn through the fade while a window is resized across the line between them.
    Crossfade(
        modifier = modifier.fillMaxSize(),
        targetState = layout.isWide,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
    ) { isWide ->
        if (isWide) {
            SettingsPaneLayout(
                navigator = navigator,
                categories = categories,
                badgedCategory = badgedCategory,
                isKeyboard = isKeyboard,
                contentPadding = contentPadding,
                backProgress = backProgress,
                onOpenCategoryPressed = { coroutineScope.launch { pageScrollStates.getValue(it).animateScrollTo(0) } },
                page = page,
            )
        } else {
            SettingsListLayout(
                navigator = navigator,
                categories = categories,
                badgedCategory = badgedCategory,
                isKeyboard = isKeyboard,
                syncController = holders.syncController,
                listScrollState = listScrollState,
                contentPadding = contentPadding,
                backProgress = backProgress,
                page = page,
            )
        }
    }
}
