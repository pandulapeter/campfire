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
 * The shape of a real song: every verse line is its intro's four bars, so the verse is sung over the intro four times;
 * its chorus is sung over a hidden grid of its own.
 */
internal object BadMoonSong {

    val lines = arrayOf(
        "{start_of_intro}", "{start_of_grid}", "| D . . . | A . G . |", "| D . . . | D . . . |", "{end_of_grid}", "{end_of_intro}", "",
        "{start_of_verse}", "{x_campfire_over: name=\"Intro\" times=\"4\"}",
        "[D]I see the [A]bad [G]moon a-[D]rising,", "[D]I see [A]trouble [G]on the [D]way,",
        "[D]I see [A]earth[G]quakes and [D]lightning,", "[D]I see [A]bad [G]times to[D]day.", "{end_of_verse}", "",
        "{start_of_grid: label=\"Chorus\" x_campfire_hidden=\"true\"}",
        "| G . . . | G . . . | D . . . | D . . . |", "| A . . . | G . . . | D . . . | D . . . |", "{end_of_grid}", "",
        "{start_of_chorus}", "{x_campfire_over: Chorus}", "[G]Don’t go around tonight,", "Well, it’s [D]bound to take your life,",
        "[A]There’s a [G]bad moon on the [D]rise.", "{end_of_chorus}",
    )
}
