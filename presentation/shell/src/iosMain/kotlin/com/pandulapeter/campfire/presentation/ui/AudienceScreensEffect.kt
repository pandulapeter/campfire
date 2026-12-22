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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.pandulapeter.campfire.presentation.ui.audience.AudienceController
import com.pandulapeter.campfire.presentation.ui.audience.AudienceTarget
import com.pandulapeter.campfire.presentation.ui.screens.audience.AudienceScreen
import kotlinx.coroutines.flow.StateFlow

/** The screen connected to the device, by cable or by AirPlay's mirroring, which UIKit has and the app module hands in. */
interface AudienceScreens {

    /** The screens iOS lets the app draw on now, at most one, or null where this iOS lets it draw on none. */
    val screens: StateFlow<List<AudienceTarget.Screen>?>

    /** Draws [content] on that screen, which mirrors the device until then. It never takes the keyboard. */
    fun show(content: @Composable () -> Unit)

    /** Gives the screen back to the device's mirroring. */
    fun hide()
}

/** The audience screen on the screen [audienceScreens] has. Until it is picked, it goes on mirroring the device. */
@Composable
internal fun AudienceScreensEffect(controller: AudienceController, audienceScreens: AudienceScreens) {
    LaunchedEffect(controller, audienceScreens) { audienceScreens.screens.collect { controller.onTargetsChanged(it) } }
    val target by controller.target.collectAsState()
    if (target != null) {
        DisposableEffect(controller, audienceScreens) {
            audienceScreens.show {
                val frame by controller.frame.collectAsState()
                AudienceScreen(frame = frame)
            }
            onDispose { audienceScreens.hide() }
        }
    }
}
