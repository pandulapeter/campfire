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

import androidx.activity.ComponentActivity
import com.pandulapeter.campfire.di.loadOfflineDefinitions
import com.pandulapeter.campfire.presentation.ui.CampfireAndroidApp
import com.pandulapeter.campfire.presentation.ui.CampfireViewModel
import com.pandulapeter.campfire.presentation.ui.ScreenTour
import com.pandulapeter.campfire.presentation.ui.setContentWithBoundedSavedState
import org.koin.compose.viewmodel.koinViewModel
import kotlin.system.exitProcess

/**
 * Whether `.github/scripts/start_android_release_build.sh` asked this start to tour every screen (`ScreenTour`): a
 * `debug.` system property, which only the shell sets (`adb shell setprop`), never an app, a link, or an intent, and
 * which a reboot forgets. Read through the platform's hidden `SystemProperties`, whose `get` is open to apps; any
 * failure to read it is no tour.
 */
internal fun isScreenTourRequested() = try {
    Class.forName("android.os.SystemProperties").getMethod("get", String::class.java).invoke(null, SCREEN_TOUR_PROPERTY) == "true"
} catch (exception: ReflectiveOperationException) {
    false
}

/**
 * The tour in place of the activity's own start: offline, the app composed with nothing of the system handed over (no
 * files, links, notifications, shortcuts, or widgets), and the process ended once the tour has said how it went in the
 * log, which is what the start script reads.
 */
internal fun ComponentActivity.startScreenTour() {
    loadOfflineDefinitions()
    setContentWithBoundedSavedState {
        val viewModel = koinViewModel<CampfireViewModel>()
        ScreenTour(
            viewModel = viewModel,
            onFinished = { result ->
                finishAndRemoveTask()
                exitProcess(if (result.failure == null) 0 else 1)
            },
        ) {
            CampfireAndroidApp(viewModel = viewModel, urlOpener = { _, _ -> false })
        }
    }
}

private const val SCREEN_TOUR_PROPERTY = "debug.campfire.screen_tour"
