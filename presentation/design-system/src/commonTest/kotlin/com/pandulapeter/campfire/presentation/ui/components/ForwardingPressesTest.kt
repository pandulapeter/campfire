/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ForwardingPressesTest {

    @Test
    fun `a press whose area leaves the screen while held is cancelled rather than left drawn`() = runTest(UnconfinedTestDispatcher()) {
        val interactionSource = MutableInteractionSource()
        val interactions = mutableListOf<Interaction>()
        backgroundScope.launch { interactionSource.interactions.collect { interactions += it } }
        val press = PressInteraction.Press(Offset.Zero)
        val held = launch { forwardPress(interactionSource, press) { awaitCancellation() } }
        held.cancel()
        assertEquals(listOf("press", "cancel"), interactions.map { it.namedFor(press) })
    }

    @Test
    fun `a press let go of is released`() = runTest(UnconfinedTestDispatcher()) {
        val interactionSource = MutableInteractionSource()
        val interactions = mutableListOf<Interaction>()
        backgroundScope.launch { interactionSource.interactions.collect { interactions += it } }
        val press = PressInteraction.Press(Offset.Zero)
        forwardPress(interactionSource, press) { true }
        assertEquals(listOf("press", "release"), interactions.map { it.namedFor(press) })
    }

    /** What this interaction does to [press], since interactions are told apart by identity alone. */
    private fun Interaction.namedFor(press: PressInteraction.Press) = when {
        this === press -> "press"
        this is PressInteraction.Release && this.press === press -> "release"
        this is PressInteraction.Cancel && this.press === press -> "cancel"
        else -> toString()
    }
}
