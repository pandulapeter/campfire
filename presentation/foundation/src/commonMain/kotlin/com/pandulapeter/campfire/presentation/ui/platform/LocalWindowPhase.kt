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

import androidx.compose.runtime.compositionLocalOf

/**
 * Where the app's window is on its way to another size the system gives it, as into its full screen and out of it. macOS
 * animates pictures of the window meanwhile, so nothing the app moves then is seen.
 */
enum class WindowPhase {

    /** The window has the size it is staying at: always, but on the desktop. */
    AT_REST,

    /** The system animates the window, and the app keeps the size it had: what the new one rearranges waits for [LANDING]. */
    ANIMATING,

    /**
     * The app has just got its new size. The bars and docks are to be at their rest at once rather than staged, so that the
     * content between them is laid out once, for that rest, and travels there in one move.
     */
    LANDING,
}

/** The [WindowPhase] of the app's window. */
val LocalWindowPhase = compositionLocalOf { WindowPhase.AT_REST }
