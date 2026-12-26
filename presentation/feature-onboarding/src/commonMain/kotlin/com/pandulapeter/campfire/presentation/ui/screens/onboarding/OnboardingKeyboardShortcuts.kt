/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.onboarding

import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.ui.components.horizontalArrowStep
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.navigation.Navigator
import com.pandulapeter.campfire.presentation.ui.navigation.OnboardingStep
import com.pandulapeter.campfire.presentation.ui.navigation.nextOnboardingStep
import com.pandulapeter.campfire.presentation.ui.navigation.previousOnboardingStep
import kotlinx.coroutines.launch

/**
 * Turns the onboarding's pages with Left and Right, to the page lying that way. Past the first and the last page they do
 * nothing, so that a press too many neither skips the onboarding nor finishes it. What has the focus hears them first,
 * so a focused slider is still moved by them.
 *
 * The screen takes the focus while nothing is drawn over it, and back when it is lost with the page that held it: without
 * it no key travels through here.
 */
@Composable
internal fun Modifier.onboardingKeyboardShortcuts(
    navigator: Navigator,
    dialogHost: DialogHost,
    steps: List<OnboardingStep>,
): Modifier {
    val focusRequester = remember { FocusRequester() }
    val coroutineScope = rememberCoroutineScope()
    val layoutDirection = LocalLayoutDirection.current
    val visibleDialog by dialogHost.visibleDialog.collectAsStateWithLifecycle()
    val isUncovered = visibleDialog == null && navigator.backStack.lastOrNull() is CampfireDestination.Onboarding
    val latestIsUncovered by rememberUpdatedState(isUncovered)
    LaunchedEffect(isUncovered) { if (isUncovered) focusRequester.requestFocus() }
    return this
        .focusRequester(focusRequester)
        .onFocusChanged { focusState ->
            if (!focusState.hasFocus) coroutineScope.launch {
                // Whatever took the focus, if anything, has it by the next frame.
                withFrameNanos {}
                if (latestIsUncovered && !dialogHost.overlayState.isAnyMenuOpen) focusRequester.requestFocus()
            }
        }
        .onKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
            if (!KeyShortcut.ONBOARDING_LEFT.matches(event) && !KeyShortcut.ONBOARDING_RIGHT.matches(event)) return@onKeyEvent false
            val direction = event.key.horizontalArrowStep(layoutDirection) ?: return@onKeyEvent false
            val step = navigator.onboardingStep
            val target = if (direction > 0) nextOnboardingStep(step, steps) else previousOnboardingStep(step, steps)
            target?.let(navigator::showOnboardingStepIfOpen)
            // Taken at either end too, or Compose would spend it on moving the focus.
            true
        }
        .focusable()
}
