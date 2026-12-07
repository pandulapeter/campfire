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

import androidx.compose.ui.window.ComposeUIViewController
import com.pandulapeter.campfire.di.loadOfflineDefinitions
import com.pandulapeter.campfire.presentation.ui.CampfireIosApp
import com.pandulapeter.campfire.presentation.ui.CampfireViewModel
import com.pandulapeter.campfire.presentation.ui.ScreenTour
import com.pandulapeter.campfire.presentation.ui.platform.endProcessLog
import org.koin.compose.viewmodel.koinViewModel
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIViewController
import kotlin.system.exitProcess

/**
 * Whether `.github/scripts/start_ios_release_build.sh` asked this start to tour every screen (`ScreenTour`): the launch
 * argument `-CampfireScreenTour YES`, which only a developer's tools (Xcode, simctl, devicectl) pass, as with
 * `-CampfireOpenLink`, and which the app never writes into its own defaults.
 */
internal fun isScreenTourRequested() = NSUserDefaults.standardUserDefaults.boolForKey(SCREEN_TOUR_ARGUMENT)

/**
 * The tour in place of the app's own controller: offline, the app composed with nothing of the system handed over (no
 * files, links, shares, notifications, quick actions, or widgets), and the process ended once the tour has said how it
 * went in the log, which is what the start script reads.
 */
internal fun screenTourViewController(): UIViewController {
    loadOfflineDefinitions()
    var controller: UIViewController? = null
    return ComposeUIViewController {
        val viewModel = koinViewModel<CampfireViewModel>()
        ScreenTour(viewModel = viewModel, onFinished = {
            endProcessLog()
            exitProcess(if (it.failure == null) 0 else 1)
        }) {
            CampfireIosApp(
                viewModel = viewModel,
                urlOpener = {},
                filePicker = IosFilePicker { requireNotNull(controller) },
                fileOpener = IosFileOpener { requireNotNull(controller) },
            )
        }
    }.also { controller = it }
}

private const val SCREEN_TOUR_ARGUMENT = "CampfireScreenTour"
