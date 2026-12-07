/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.preferences

import com.pandulapeter.campfire.data.model.setlist.Setlist

/**
 * The order the setlists screen lists the setlists in. [BY_DATE] is [Setlist.date], the latest on top and the
 * setlists of one day by their title; an archived setlist comes after every other one whichever of these is
 * picked, since it is only on the screen at all because the user asked to see what has been put away.
 */
enum class SetlistSortingMode(val id: String) {
    BY_DATE("by_date"),
    BY_TITLE("by_title"),
}
