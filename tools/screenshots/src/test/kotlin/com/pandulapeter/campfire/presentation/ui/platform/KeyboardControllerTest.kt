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
import androidx.compose.ui.window.Popup
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame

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

    @Test
    fun `a field in a sheet on a phone hides the keyboard of its own layer`() {
        PlatformImpersonation.platform = ImpersonatedPlatform.IOS
        var root: SoftwareKeyboardController? = null
        var inPopup: SoftwareKeyboardController? = null
        runComposeUiTest {
            setContent {
                root = LocalSoftwareKeyboardController.current
                CompositionLocalProvider(*keyboardLocals()) {
                    Popup { inPopup = LocalSoftwareKeyboardController.current }
                }
            }
            waitForIdle()
        }
        assertNotNull(inPopup)
        assertNotSame(root, inPopup, "The layer hides the keyboard of the window under it.")
    }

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
