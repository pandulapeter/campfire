/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.library

/**
 * The library's files a later version of the app wrote with something this one does not know, which the user is told to
 * update for.
 */
data class NewerVersionFiles(
    /** Setlists in a format this version cannot read: listed nowhere, and left as they are. */
    val unreadableSetlists: Set<String> = emptySet(),
    /** Songs and setlists that work as ever but for what they say they need. */
    val partlyRead: Set<String> = emptySet(),
) {
    val all get() = unreadableSetlists + partlyRead
}
