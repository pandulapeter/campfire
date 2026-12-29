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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.use
import com.pandulapeter.campfire.presentation.ui.platform.LocalWindowPhase
import com.pandulapeter.campfire.presentation.ui.platform.WindowPhase
import kotlin.test.Test
import kotlin.test.assertEquals

class ProvideWindowPhaseTest {

    private val phase = mutableStateOf(WindowPhase.AT_REST)
    private val layouts = mutableListOf<Pair<IntSize, WindowPhase>>()

    @Test
    fun `a mouse moved right after the window has landed does not lay the content out before it knows`() = withScene { scene ->
        scene.resize(FULL_SCREEN, WindowPhase.LANDING)
        scene.moveMouse()
        assertEquals(emptyList(), layouts.toList())
        scene.render()
        assertEquals(listOf(FULL_SCREEN to WindowPhase.LANDING), layouts.toList())
    }

    @Test
    fun `a phase that is over before a frame has seen it leaves the content its new size`() = withScene { scene ->
        scene.resize(FULL_SCREEN, WindowPhase.LANDING)
        scene.moveMouse()
        phase.value = WindowPhase.AT_REST
        scene.render()
        assertEquals(listOf(FULL_SCREEN to WindowPhase.AT_REST), layouts.toList())
    }

    @Test
    fun `a window resized by its edge gives the content its size at once`() = withScene { scene ->
        scene.resize(FULL_SCREEN, WindowPhase.AT_REST)
        scene.moveMouse()
        assertEquals(listOf(FULL_SCREEN to WindowPhase.AT_REST), layouts.toList())
    }

    /** Runs [test] on a scene whose content has been drawn at the size of a window. */
    private fun withScene(test: (ImageComposeScene) -> Unit) = ImageComposeScene(width = FULL_SCREEN.width, height = FULL_SCREEN.height).use { scene ->
        scene.constraints = WINDOW.asConstraints()
        scene.setContent {
            ProvideWindowPhase(phase) {
                val composedPhase = LocalWindowPhase.current
                Box(modifier = Modifier.fillMaxSize().onSizeChanged { layouts += it to composedPhase })
            }
        }
        scene.render()
        assertEquals(listOf(WINDOW to WindowPhase.AT_REST), layouts.toList())
        layouts.clear()
        test(scene)
    }

    /** As the window's resize arrives: its new size and its new phase between two frames. */
    private fun ImageComposeScene.resize(size: IntSize, newPhase: WindowPhase) {
        constraints = size.asConstraints()
        phase.value = newPhase
    }

    private fun ImageComposeScene.moveMouse() {
        sendPointerEvent(PointerEventType.Move, Offset(10f, 10f))
    }

    private fun IntSize.asConstraints() = Constraints(maxWidth = width, maxHeight = height)

    private companion object {
        val WINDOW = IntSize(80, 60)
        val FULL_SCREEN = IntSize(128, 100)
    }
}
