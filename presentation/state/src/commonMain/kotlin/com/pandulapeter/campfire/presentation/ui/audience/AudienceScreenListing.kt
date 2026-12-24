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

/** Whether a screen connected would be among the targets offered, which not every browser or window system lets the app say. */
enum class AudienceScreenListing {
    /** Every screen is offered, so that none offered means none connected. */
    LISTED,

    /** Not known yet: the browser is asking the user, or has not answered. */
    PENDING,

    /** The browser has no way to tell a page of the screens. */
    UNSUPPORTED_BY_BROWSER,

    /** The browser could tell, but is not allowed to. */
    NOT_PERMITTED,

    /** The window system tells no window which screen it is on, nor lets it choose one. */
    UNSUPPORTED_BY_SYSTEM,
}
