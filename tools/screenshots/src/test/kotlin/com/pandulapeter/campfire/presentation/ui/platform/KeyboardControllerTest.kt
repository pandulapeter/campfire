/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** What the app's fields and lists hide the keyboard with, on a phone and on a computer, whose browser blurs the field on a hide. */
@OptIn(ExperimentalTestApi::class)
internal class KeyboardControllerTest {

    @AfterTest
    fun showTheMachineItself() {
        PlatformImpersonation.platform = null
    }

    @Test
    fun `hiding the keyboard hides it on a phone`() = assertEquals(listOf("show", "hide"), callsOn(ImpersonatedPlatform.ANDROID))

    @Test
    fun `hiding the keyboard leaves a field typed into on a computer alone`() = assertEquals(listOf("show"), callsOn(ImpersonatedPlatform.WINDOWS))

    /** What reaches the system's keyboard on [platform] of showing it and then hiding it. */
    private fun callsOn(platform: ImpersonatedPlatform): List<String> {
        PlatformImpersonation.platform = platform
        val calls = mutableListOf<String>()
        val system = object : SoftwareKeyboardController {

            override fun show() {
                calls += "show"
            }

            override fun hide() {
                calls += "hide"
            }
        }
        var controller: SoftwareKeyboardController? = null
        runComposeUiTest {
            setContent {
                CompositionLocalProvider(LocalSoftwareKeyboardController provides system) { controller = rememberKeyboardController() }
            }
            runOnIdle {
                controller?.show()
                controller?.hide()
            }
        }
        return calls
    }
}
