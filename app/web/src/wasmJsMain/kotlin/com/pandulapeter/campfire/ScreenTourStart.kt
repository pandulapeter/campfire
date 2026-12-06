/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalWasmJsInterop::class)

package com.pandulapeter.campfire

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.presentation.ui.CampfireViewModel
import com.pandulapeter.campfire.presentation.ui.CampfireWebApp
import com.pandulapeter.campfire.presentation.ui.ScreenTour
import org.koin.compose.viewmodel.koinViewModel
import kotlin.js.ExperimentalWasmJsInterop

/**
 * Whether `.github/scripts/start_web_release_build.mjs` asked this load to tour every screen (`ScreenTour`): a global it
 * sets through Chrome's DevTools protocol before the page's own scripts run, which no address, link, or page can set.
 */
internal fun isScreenTourRequested(): Boolean = js("globalThis.campfireScreenTour === true")

/** The app toured, which a page cannot end: it stays as the tour left it, the console holding how the tour went. */
@Composable
internal fun ScreenTourApp() {
    val viewModel = koinViewModel<CampfireViewModel>()
    ScreenTour(viewModel = viewModel, onFinished = {}) {
        CampfireWebApp(viewModel = viewModel)
    }
}
