/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalWasmJsInterop::class)

package com.pandulapeter.campfire.presentation.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import kotlinx.browser.window
import org.w3c.dom.AddEventListenerOptions
import org.w3c.dom.events.Event
import org.w3c.dom.events.KeyboardEvent
import org.w3c.dom.events.WheelEvent
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.unsafeCast
import kotlin.math.exp

/**
 * Turns the browser's zoom shortcuts into the text size of the song details screen while it is on top
 * (`FontScaleController.isSongTextZoomable`): Ctrl / Cmd + plus, minus and zero step it the way the app bar's buttons
 * do, and a Ctrl + scroll is kept from the browser so that the screen's own gesture handler can have it (see
 * fontScaleGestures). A zoomed page is the whole app grown around a song that stayed the same size, which is not what
 * anybody reading one asked for. Everywhere else the browser zooms the page as it always does, which is how the rest of
 * the app is made larger on the web.
 *
 * Every browser but Safari (see [startForwardingSafariPinches]) reports a pinch on a touchpad as a Ctrl + scroll too,
 * with Ctrl set although nobody holds it and a distance that is the logarithm of the pinch ([PIXELS_PER_PINCH_E]) -
 * which, taken for notches of a wheel, would move the text a few percent for a whole pinch. So a Ctrl + scroll arriving
 * while the Ctrl key is not down is taken for the pinch it is: it goes to [CampfireViewModel.magnifyByTouchpad] and is
 * stopped before the canvas hears of it - which is also how the page on preview of the PDF export screen is zoomed by a
 * pinch, while a real Ctrl + scroll there is left to the browser. Whether the key is down is only known from its own
 * key events, so one held since before the page had the focus reads as not held, and scrolling with it does what a
 * pinch does.
 *
 * A pinch neither of those screens answers does nothing. The browser would magnify the canvas as a picture, blurred and
 * with the app's bars out of view, and Compose would take it for a scroll of the list under the pointer. Only the picture
 * viewer, which counts as an open menu, still has to hear of it, since it zooms by the scroll. A page that is magnified
 * already (pinched while the app was loading) is left to the browser, or nothing could bring it back to its size.
 *
 * Window listeners in the capture phase, for the reasons [SearchShortcutEffect] gives. The wheel listener has to be
 * declared not passive, since a wheel listener on the window is passive unless it says otherwise and a passive one
 * cannot prevent anything.
 */
@Composable
internal fun BrowserZoomEffect(viewModel: CampfireViewModel) = DisposableEffect(viewModel) {
    startForwardingSafariPinches()
    var isControlKeyDown = false
    val keyDownListener: (Event) -> Unit = listener@{ event ->
        val keyEvent = event.unsafeCast<KeyboardEvent>()
        if (keyEvent.key == KEY_CONTROL) isControlKeyDown = true
        // key rather than code, as the browser's own zoom goes by it: the plus of a Hungarian layout is Shift + 3.
        val zoom = when (keyEvent.key) {
            "+", "=" -> AppShortcut.ZoomSongText(1)
            "-", "_" -> AppShortcut.ZoomSongText(-1)
            "0" -> AppShortcut.ZoomSongText(null)
            else -> return@listener
        }
        val chord = zoom.keyShortcut.chord
        val isZoom = chord.matches(key = chord.key, isCtrlOrMeta = keyEvent.ctrlKey || keyEvent.metaKey, isShift = keyEvent.shiftKey, isAlt = keyEvent.altKey)
        if (isZoom && viewModel.fontScaleController.zoomSongText(zoom.steps)) {
            keyEvent.preventDefault()
        }
    }
    val keyUpListener: (Event) -> Unit = { event ->
        if (event.unsafeCast<KeyboardEvent>().key == KEY_CONTROL) isControlKeyDown = false
    }
    // A key released while another window has the focus is never reported to this one.
    val blurListener: (Event) -> Unit = { isControlKeyDown = false }
    val wheelListener: (Event) -> Unit = { event ->
        val wheelEvent = event.unsafeCast<WheelEvent>()
        if (wheelEvent.ctrlKey) {
            if (viewModel.fontScaleController.isSongTextZoomable) event.preventDefault()
            val isPinch = !isControlKeyDown && wheelEvent.deltaMode == WheelEvent.DOM_DELTA_PIXEL
            if (isPinch) {
                val isAnswered = viewModel.magnifyByTouchpad(exp(-wheelEvent.deltaY / PIXELS_PER_PINCH_E).toFloat())
                if (isAnswered || !isPageMagnified()) event.preventDefault()
                if (isAnswered || !viewModel.dialogHost.overlayState.isAnyMenuOpen) event.stopPropagation()
            }
        }
    }
    window.addEventListener(EVENT_KEY_DOWN, keyDownListener, true)
    window.addEventListener(EVENT_KEY_UP, keyUpListener, true)
    window.addEventListener(EVENT_BLUR, blurListener)
    window.addEventListener(EVENT_WHEEL, wheelListener, AddEventListenerOptions(passive = false, capture = true))
    onDispose {
        stopForwardingSafariPinches()
        window.removeEventListener(EVENT_KEY_DOWN, keyDownListener, true)
        window.removeEventListener(EVENT_KEY_UP, keyUpListener, true)
        window.removeEventListener(EVENT_BLUR, blurListener)
        window.removeEventListener(EVENT_WHEEL, wheelListener, true)
    }
}

/** Whether the page is magnified by a pinch, which the browser's page zoom (Ctrl and plus) does not count as. */
private fun isPageMagnified(): Boolean = js("!!window.visualViewport && window.visualViewport.scale > 1.01")

private const val KEY_CONTROL = "Control"
private const val PIXELS_PER_PINCH_E = 100.0 // A pinch that moves the fingers e times farther apart scrolls by -100 px.
