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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerKeyboardModifiers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What a scroll does to a page or a picture that can be zoomed, with and without Ctrl or Cmd. */
@OptIn(InternalComposeUiApi::class)
internal class ZoomAndPanTest {

    @Test
    fun `a plain scroll moves what is zoomed and never zooms it`() {
        val result = scrolled(canPan = true, modifiers = PointerKeyboardModifiers())
        assertEquals(1f, result.zoom)
        assertTrue(result.scrolled.y < 0f, "Scrolling down did not move the content up (${result.scrolled}).")
    }

    @Test
    fun `a plain scroll is left alone while there is nothing to move`() {
        assertEquals(Result(), scrolled(canPan = false, modifiers = PointerKeyboardModifiers()))
    }

    @Test
    fun `a scroll away from the user zooms in with Ctrl and with Cmd and moves nothing`() {
        listOf(PointerKeyboardModifiers(isCtrlPressed = true), PointerKeyboardModifiers(isMetaPressed = true)).forEach { modifiers ->
            val result = scrolled(canPan = true, modifiers = modifiers, notches = -1f)
            assertTrue(result.zoom > 1f, "It did not zoom in (${result.zoom}).")
            assertEquals(Offset.Zero, result.scrolled)
        }
    }

    private data class Result(val zoom: Float = 1f, val scrolled: Offset = Offset.Zero)

    private fun scrolled(canPan: Boolean, modifiers: PointerKeyboardModifiers, notches: Float = 1f): Result {
        var result = Result()
        val scene = ImageComposeScene(width = 400, height = 400) {
            Box(
                Modifier.fillMaxSize().zoomAndPan(
                    canPan = { canPan },
                    onTransform = { _, zoom, _ -> result = result.copy(zoom = result.zoom * zoom) },
                    onScroll = { pan ->
                        result = result.copy(scrolled = result.scrolled + pan)
                        true
                    },
                ),
            )
        }
        try {
            scene.render()
            val middle = Offset(200f, 200f)
            scene.sendPointerEvent(PointerEventType.Enter, middle)
            scene.sendPointerEvent(PointerEventType.Scroll, middle, scrollDelta = Offset(0f, notches), keyboardModifiers = modifiers)
            scene.render(FRAME_NANOS)
            scene.render(2 * FRAME_NANOS)
        } finally {
            scene.close()
        }
        return result
    }
}

private const val FRAME_NANOS = 16_000_000L
