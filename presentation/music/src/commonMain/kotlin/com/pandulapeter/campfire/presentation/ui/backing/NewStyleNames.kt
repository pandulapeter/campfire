/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

/**
 * The names a new style of a song is given, in the app's language: [main] the one that becomes the song's own, playing
 * wherever no section names another ("Main style"); [section] one made for a section, named for its label ("Chorus
 * style", null for the song itself or a section without a label); [extra] any other started blank ("Extra style"). A
 * style held besides those and started from a starting point keeps the starting point's name, which says what it is.
 */
data class NewStyleNames(val main: String, val section: String?, val extra: String) {

    /** The name a style started from [start] is given before it is numbered apart, [isSongs] where it becomes the song's. */
    fun of(start: StyleStart, isSongs: Boolean) = when {
        isSongs -> main
        section != null -> section
        start is StyleStart.StartingPoint -> start.choice.style.normalized().name
        else -> extra
    }
}
