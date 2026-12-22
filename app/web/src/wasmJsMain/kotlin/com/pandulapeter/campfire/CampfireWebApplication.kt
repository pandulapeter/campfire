/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import com.pandulapeter.campfire.di.loadOfflineDefinitions
import com.pandulapeter.campfire.di.startCampfireDependencyGraph
import com.pandulapeter.campfire.presentation.ui.CampfireWebApp
import com.pandulapeter.campfire.presentation.ui.CampfireWebAudience
import com.pandulapeter.campfire.presentation.ui.isAudienceDisplay
import com.pandulapeter.campfire.presentation.ui.platform.installProcessLog

// Compose empties the element it is given, so it gets one of its own: the loading screen next to it in
// index.html has to outlive the handover, and it is CampfireWebApp that decides when that is.
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    // The audience's window is this same page, drawing what the app's own page tells it to: nothing of the app is started
    // in it, whose library is the other page's alone.
    if (isAudienceDisplay()) {
        ComposeViewport(viewportContainerId = "app") { CampfireWebAudience() }
        return
    }
    installProcessLog()
    startCampfireDependencyGraph()
    val isScreenTour = isScreenTourRequested()
    if (isScreenTour) loadOfflineDefinitions()
    ComposeViewport(viewportContainerId = "app") {
        if (isScreenTour) ScreenTourApp() else CampfireWebApp()
    }
}
