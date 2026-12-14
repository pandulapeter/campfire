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

/**
 * How the platform's overscroll effect moves the content it is applied to, which what follows the content's pull (a fade
 * under a header above all) has to follow.
 */
enum class OverscrollMotion {
    /** Android's glow before 12 only tints the edge, and the desktop and the web have no effect at all. */
    None,

    /** Android's stretch from 12 on, followed as far as the finger has pulled. */
    Stretch,

    /** iOS's bounce, which carries the content by less than the finger travels, ever less the farther it is pulled. */
    Bounce,
}

/** The [OverscrollMotion] of the platform's overscroll effect. */
expect val overscrollMotion: OverscrollMotion
