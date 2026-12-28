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

import android.view.Window
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.util.WeakHashMap

/**
 * Hides the system bars of [types] in this window, which a swipe from an edge then shows for a moment, until the function
 * returned is called. A bar several have hidden comes back with the last of them: each only asks for its own, since what the
 * window's insets say of a bar lags behind what was last asked of it. To be called on the main thread.
 */
fun Window.hideSystemBars(@WindowInsetsCompat.Type.InsetsType types: Int): () -> Unit {
    val controller = WindowCompat.getInsetsController(this, decorView)
    val hidden = hiddenSystemBars.getOrPut(this) { HiddenSystemBars(behavior = controller.systemBarsBehavior) }
    val request = Any()
    hidden.requests[request] = types
    controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    controller.hide(types)
    return {
        if (hidden.requests.remove(request) != null) {
            controller.show(types and hidden.requests.values.fold(0, Int::or).inv())
            if (hidden.requests.isEmpty()) {
                controller.systemBarsBehavior = hidden.behavior
                hiddenSystemBars -= this
            }
        }
    }
}

/** What is asked for in one window, and the [behavior] its bars had before any of it. */
private class HiddenSystemBars(val behavior: Int) {
    val requests = mutableMapOf<Any, Int>()
}

private val hiddenSystemBars = WeakHashMap<Window, HiddenSystemBars>()
