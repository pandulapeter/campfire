/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

/** The shape of a real song every verse of which is sung over its intro's sixteen bars, an unlabelled grid in `{start_of_intro}`. */
internal object OhioSong {

    private val verse = listOf(
        "Megkértem [D]őt, szép kedve[A]sem,",
        "Jöjjön ve[A7]lem, sétáljon ve[D]lem.",
        "Vár ránk a [D7]part, hív a nagy fo[G]lyó,  [Gm]",
        "Csobban a [D]víz,[A7] hív az Ohi[D]o.",
    )

    val text = (
        listOf(
            "{title: Ohio}",
            "{start_of_intro}",
            "{start_of_grid}",
            "| D . . . | D . . . | A . . . | A . . . |",
            "| A7 . . . | A7 . . . | D . . . | D . . . |",
            "| D7 . . . | D7 . . . | G . . . | Gm . . . |",
            "| D . . . | A7 . . . | D . . . | D . . . |",
            "{end_of_grid}",
            "{end_of_intro}",
            "",
            "{start_of_verse}",
            "{x_campfire_bars: Intro}",
        ) + verse + listOf("{end_of_verse}", "", "{x_campfire_bars: Intro}") + verse
        ).joinToString("\n")
}
