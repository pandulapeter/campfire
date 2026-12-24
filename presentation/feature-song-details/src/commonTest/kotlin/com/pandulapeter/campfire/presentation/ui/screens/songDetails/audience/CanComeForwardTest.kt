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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class CanComeForwardTest {

    @Test
    fun `only a window of the desktop app comes forward and never a browser’s`() = assertEquals(
        setOf(AppBuild.MACOS, AppBuild.WINDOWS, AppBuild.LINUX),
        AppBuild.entries.filter { canComeForward(target = AudienceTarget.NewWindow, build = it) }.toSet(),
    )

    @Test
    fun `a screen that is filled is not brought forward on any build`() = AppBuild.entries.forEach { build ->
        assertFalse(canComeForward(target = AudienceTarget.Screen(id = "1", name = "AirPlay", size = null), build = build), build.name)
        assertFalse(canComeForward(target = null, build = build), build.name)
    }
}
