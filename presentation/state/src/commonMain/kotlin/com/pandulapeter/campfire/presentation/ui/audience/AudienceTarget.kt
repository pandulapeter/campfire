/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.audience

/** Where the audience screen can be shown, as the platform offers it in the picker. */
sealed interface AudienceTarget {

    /**
     * A screen connected to the device, which the page fills.
     *
     * @param id Tells it from the others for as long as it is connected; the platform's own, which says nothing to a reader.
     * @param name What the system calls it, or blank where it does not say.
     * @param size Its width and height in pixels, or null where the system does not say.
     */
    data class Screen(
        val id: String,
        val name: String,
        val size: Pair<Int, Int>?,
    ) : AudienceTarget

    /** A window of its own, dragged to wherever it is wanted, for a screen the app cannot place a page on by itself. */
    data object NewWindow : AudienceTarget
}
