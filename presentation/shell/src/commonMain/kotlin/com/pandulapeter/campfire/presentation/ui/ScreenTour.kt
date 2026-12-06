/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import com.pandulapeter.campfire.presentation.ui.components.menu.LocalMenuTour
import com.pandulapeter.campfire.presentation.ui.components.menu.MenuTour
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType

/**
 * What a [ScreenTour] came to: [failure] is null where every stop appeared and came back, and [dialogs] is what it
 * opened, for a test to compare with every kind there is.
 */
class ScreenTourResult(
    val failure: String?,
    val dialogs: List<DialogType>,
)

/**
 * [app], toured: every destination and every dialog opened in turn ([screenTourStops]), every menu each of them shows
 * opened and closed ([MenuTour]), each stop covered by another screen and uncovered, and the whole of [app] taken out of
 * the composition and put back with its saved state, as Android recreates an activity, so that a screen whose state does
 * not survive being saved and restored fails here rather than in a user's hands. [onFinished] is told once, and the app stays as the tour left it.
 *
 * Run by the release builds the start scripts in `.github/scripts` launch with the tour's argument, and by the UI test
 * of the same name; nothing else composes it. It writes nothing of the library (an import is reviewed and dropped, a form
 * opened and closed) and is offline only where the caller made it so.
 */
@Composable
fun ScreenTour(
    viewModel: CampfireViewModel,
    onFinished: (ScreenTourResult) -> Unit,
    app: @Composable () -> Unit,
) {
    val saveableStateHolder = rememberSaveableStateHolder()
    val menuTour = remember { MenuTour() }
    var isAppComposed by remember { mutableStateOf(true) }
    if (isAppComposed) {
        CompositionLocalProvider(LocalMenuTour provides menuTour) {
            saveableStateHolder.SaveableStateProvider(key = APP_STATE_KEY, content = app)
        }
    }
    LaunchedEffect(viewModel) {
        val recreate = suspend {
            isAppComposed = false
            // A frame without the app is what disposes it, and so writes its saved state.
            repeat(2) { withFrameNanos { } }
            isAppComposed = true
        }
        onFinished(ScreenTourDriver(viewModel = viewModel, menuTour = menuTour, recreate = recreate).run())
    }
}

private const val APP_STATE_KEY = "app"
