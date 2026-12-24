/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.audience

import com.pandulapeter.campfire.presentation.ui.audience.AudienceTarget
import com.pandulapeter.campfire.presentation.ui.platform.AppBuild

/**
 * Whether the audience screen on [target] is a window that others can cover and [build] can bring forward: one of the
 * desktop app's own. A screen it fills, AirPlay's too, has nothing to be brought in front of, and a browser's window is
 * the browser's.
 */
internal fun canComeForward(target: AudienceTarget?, build: AppBuild) = target == AudienceTarget.NewWindow && when (build) {
    AppBuild.MACOS, AppBuild.WINDOWS, AppBuild.LINUX -> true
    AppBuild.ANDROID, AppBuild.IOS, AppBuild.WEB -> false
}
