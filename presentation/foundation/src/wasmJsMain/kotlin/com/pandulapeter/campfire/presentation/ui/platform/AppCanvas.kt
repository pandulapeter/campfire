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

package com.pandulapeter.campfire.presentation.ui.platform

import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny

/** The canvas Compose draws the app on, which lies in the shadow root Compose attaches, or null before there is one. */
fun findAppCanvas(): JsAny? = js(
    """(function find(root) {
        var canvas = root.querySelector('canvas');
        if (canvas) return canvas;
        var elements = root.querySelectorAll('*');
        for (var i = 0; i < elements.length; i++) {
            canvas = elements[i].shadowRoot && find(elements[i].shadowRoot);
            if (canvas) return canvas;
        }
        return null;
    })(document)"""
)

/** Whether the browser has taken away what [canvas] is drawn with, which is so before the canvas is told and until the page is gone. */
internal fun isGraphicsContextLost(canvas: JsAny?): Boolean = js(
    """{
        var context = canvas && canvas.getContext('webgl2');
        return !!context && context.isContextLost();
    }"""
)
