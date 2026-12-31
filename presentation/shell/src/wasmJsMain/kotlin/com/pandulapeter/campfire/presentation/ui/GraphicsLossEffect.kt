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
import androidx.lifecycle.viewModelScope
import com.pandulapeter.campfire.presentation.ui.platform.findAppCanvas
import kotlinx.coroutines.launch
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny

/**
 * Starts the page again once the browser has taken its graphics context away (the graphics process crashing, a driver
 * reset, a laptop switching graphics cards, a phone's sleep). Compose draws on the one context it made at the start and
 * never makes another, so the app would go on running behind a blank canvas for good.
 *
 * What the page alone holds is written first, as on the way out of a desktop process, the editor's unsaved text among
 * it, which the next start restores; an import cut off is told of there. A sync run is stopped rather than waited for, since nothing can be seen meanwhile
 * and the next start runs one. Not in the composition's own scope, which lives by the frames of that canvas.
 *
 * When the page is loaded, and whether it is, is index.html's to decide (`campfireRestart`).
 *
 * @param onRestarting Called right before the page is left, which must not ask the user about unsaved text.
 */
@Composable
internal fun GraphicsLossEffect(
    viewModel: CampfireViewModel,
    onRestarting: () -> Unit,
) = DisposableEffect(viewModel) {
    startWatchingGraphics(findAppCanvas()) {
        showLoadingScreen()
        println("The browser took the graphics context away, starting the page again.")
        viewModel.viewModelScope.launch {
            viewModel.appExitController.settleBeforeRestart()
            restartPage(onRestarting)
        }
    }
    onDispose { stopWatchingGraphics() }
}

/** The event stays on the canvas, and one lost before this listens sends none, so that is asked for too. */
internal fun startWatchingGraphics(canvas: JsAny?, onLost: () -> Unit): Unit = js(
    """{
        if (!canvas) return;
        var isLost = false;
        var lose = function () {
            if (isLost) return;
            isLost = true;
            onLost();
        };
        canvas.addEventListener('webglcontextlost', lose);
        window.campfireStopWatchingGraphics = function () { canvas.removeEventListener('webglcontextlost', lose); };
        var context = canvas.getContext('webgl2');
        if (context && context.isContextLost()) lose();
    }"""
)

internal fun stopWatchingGraphics(): Unit = js(
    """{
        if (window.campfireStopWatchingGraphics) window.campfireStopWatchingGraphics();
        window.campfireStopWatchingGraphics = null;
    }"""
)

private fun showLoadingScreen(): Unit = js("{ if (window.campfireGraphicsLost) window.campfireGraphicsLost(); }")

private fun restartPage(onRestarting: () -> Unit): Unit = js("{ if (window.campfireRestart) window.campfireRestart(onRestarting); }")
