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

/**
 * The shape of a real song up to its first chorus, as its parts are meant to be written: a riff of four bars played twice
 * where it stands (`|: … :|`), verses sung over one pass of it each with no `times`, opening on a pickup the riff's last
 * bar sounds, and a pre-chorus and a chorus that write no directive, bound by their labels to hidden grids of their own.
 */
internal object ShookSong {

    val text = listOf(
        "{title: You Shook Me All Night Long}",
        "{key: G}",
        "{tempo: 128}",
        "{x_campfire_start_of_groove: label=\"Pre-chorus\" time=\"4/4\"}",
        "{x_campfire_track: kick:   x . . . x . . . x . . . x . . .}",
        "{x_campfire_end_of_groove}",
        "",
        "{start_of_intro: Intro}",
        "{start_of_grid: x_campfire_backing=\"strum\"}",
        "| G . . . | G . . . |",
        "| D . . . | D . . . |",
        "| G . . . | G . . . |",
        "| D . . . | . . . . |",
        "{end_of_grid}",
        "{end_of_intro}",
        "",
        "{start_of_grid: Riff}",
        "|: G . . . . . . C | . . G . C . G D |",
        "|  D . . . . . . G | . . D . G . D . :|",
        "{end_of_grid}",
        "",
        "{start_of_grid: label=\"Pre-chorus\" x_campfire_hidden=\"true\" x_campfire_backing=\"Pre-chorus\"}",
        "| G . . . . . . C | . . G . C . G D |",
        "| D . . . . . . . | D7 . . . . . . . |",
        "{end_of_grid}",
        "",
        "{start_of_grid: label=\"Chorus\" x_campfire_hidden=\"true\"}",
        "| G . . . | G/C . G/B . | D . . . | G/C . G/B . |",
        "{end_of_grid}",
        "",
        "{start_of_verse}",
        "{x_campfire_over: Riff}",
        "She [D]was a [G]fast machine,",
        "She kept her [C]moto[G]r cl[C]ean,",
        "She [G]was the [D]best damn woman I had[G] ev[D]er s[G]een.",
        "{end_of_verse}",
        "",
        "{start_of_verse}",
        "{x_campfire_over: Riff}",
        "She [D]had the [G]sightless eyes,",
        "Telling [C]me [G]no l[C]ies,  [G]",
        "[D]Knockin' me out with those A[G]meri[D]can t[G]highs.",
        "{end_of_verse}",
        "",
        "{start_of_verse}",
        "{x_campfire_over: Riff}",
        "[D]Taking [G]more than her share,",
        "Had me [C]fighting [G]for [C]air,  [G]",
        "She [D]told me to come but I was [G]alre[D]ady th[G]ere.",
        "{end_of_verse}",
        "",
        "{start_of_prechorus}",
        "[D]'Cause the [G]walls start shaking,",
        "The [C]earth [G]was [C]quaking,",
        "[G]My m[D]ind was aching,",
        "And [D7]we were making it and...",
        "{end_of_prechorus}",
        "",
        "{start_of_chorus}",
        "[G]You shook me[G/C] all ni[G/B]ght lo[D]ng,   [G/C]    [G/B]",
        "Yeah [G]you shook me[G/C] all ni[G/B]ght lo[D]ng.   [G/C]    [G/B]",
        "{end_of_chorus}",
    ).joinToString("\n")
}
