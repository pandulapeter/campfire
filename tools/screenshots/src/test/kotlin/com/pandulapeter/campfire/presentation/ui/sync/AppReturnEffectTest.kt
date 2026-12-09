/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.sync

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
internal class AppReturnEffectTest {

    /** Saved and restored by hand: the skiko test's StateRestorationTester cannot encode what it saves. */
    @Test
    fun `a window recreated by a configuration change takes its first start as a return`() = runComposeUiTest {
        val owner = StartedOwner()
        var returns = 0
        var registry by mutableStateOf(SaveableStateRegistry(restoredValues = null) { true })
        var isShown by mutableStateOf(true)
        setContent {
            if (isShown) {
                CompositionLocalProvider(LocalSaveableStateRegistry provides registry, LocalLifecycleOwner provides owner) {
                    AppReturnEffect(onReturned = { returns++ })
                }
            }
        }
        waitForIdle()
        assertEquals(0, returns)

        val saved = runOnIdle { registry.performSave() }
        runOnIdle { isShown = false }
        runOnIdle {
            registry = SaveableStateRegistry(restoredValues = saved) { true }
            isShown = true
        }
        waitForIdle()

        assertEquals(1, returns)
    }

    @Test
    fun `leaving the front and coming back is a return while the launch is not`() = runComposeUiTest {
        val owner = StartedOwner()
        var returns = 0
        setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) { AppReturnEffect(onReturned = { returns++ }) }
        }
        waitForIdle()
        assertEquals(0, returns)

        owner.registry.currentState = Lifecycle.State.CREATED
        owner.registry.currentState = Lifecycle.State.STARTED
        waitForIdle()

        assertEquals(1, returns)
    }

    private class StartedOwner : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.STARTED }
        override val lifecycle: Lifecycle get() = registry
    }
}
