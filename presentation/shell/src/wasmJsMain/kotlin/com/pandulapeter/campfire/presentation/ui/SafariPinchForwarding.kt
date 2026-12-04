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

import kotlin.js.ExperimentalWasmJsInterop

/**
 * Turns a pinch on a Mac's touchpad in Safari, which reports it as gesture events of its own, into the Ctrl + scroll every
 * other browser reports it as, so that [BrowserZoomEffect] answers it, and the picture viewer hears of it, the same way.
 *
 * Whose the pinch is, is decided as it starts, by whether a scroll of no distance is prevented: Safari zooms the page by
 * every event nobody prevented, and one that changed hands halfway would leave it in the middle of a zoom.
 *
 * Not on a touchscreen, where Safari reports the same events beside the touches Compose already makes a pinch of.
 */
internal fun startForwardingSafariPinches() {
    js(
        """(function () {
            if (window.campfirePinchForwarder || navigator.maxTouchPoints > 0) return;
            var lastScale = 1;
            var isForwarding = false;
            // Answers whether the app kept the scroll from the browser.
            function scroll(event, ratio) {
                // The canvas is in a shadow root, outside of which the event names only the element holding that.
                return !event.composedPath()[0].dispatchEvent(new WheelEvent('wheel', {
                    deltaY: -100 * Math.log(ratio),
                    ctrlKey: true,
                    clientX: event.clientX,
                    clientY: event.clientY,
                    bubbles: true,
                    composed: true,
                    cancelable: true
                }));
            }
            window.campfirePinchForwarder = function (event) {
                if (event.type === 'gesturestart') {
                    lastScale = 1;
                    isForwarding = scroll(event, 1);
                } else if (isForwarding && event.scale > 0 && event.scale !== lastScale) {
                    scroll(event, event.scale / lastScale);
                    lastScale = event.scale;
                }
                if (isForwarding) event.preventDefault();
            };
            ['gesturestart', 'gesturechange', 'gestureend'].forEach(function (type) {
                window.addEventListener(type, window.campfirePinchForwarder, { passive: false, capture: true });
            });
        })()"""
    )
}

/** Undoes [startForwardingSafariPinches]. */
internal fun stopForwardingSafariPinches() {
    js(
        """(function () {
            if (!window.campfirePinchForwarder) return;
            ['gesturestart', 'gesturechange', 'gestureend'].forEach(function (type) {
                window.removeEventListener(type, window.campfirePinchForwarder, true);
            });
            window.campfirePinchForwarder = null;
        })()"""
    )
}
