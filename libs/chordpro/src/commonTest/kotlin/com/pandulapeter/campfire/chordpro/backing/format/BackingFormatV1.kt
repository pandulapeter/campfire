/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.backing.format

/**
 * Files written in version 1 of the backing format (`documentation/BACKING_FORMAT.md`), the first released: frozen. They
 * are what the users' files hold, so they are never edited, reformatted, or regenerated; a later version of the format
 * adds its own object beside this one, and every version's files keep reading as `BackingFormatTest` says. Held as
 * strings since common tests read no files on every platform they run on.
 */
internal object BackingFormatV1 {

    /** A song using every directive, attribute, and token of the format. */
    const val SONG = """{title: Format one}
{key: G}
{time: 4/4}
{tempo: 96}
{x_campfire_groove: Every token}
{x_campfire_start_of_groove: label="Every token" time="4/4" swing="0.6"}
{x_campfire_track: kick:          x . . . X . . . | x . x . X . . .}
{x_campfire_fill: kick:           x x X X x x X X}
{x_campfire_track: hat:           x - x - x - x -}
{x_campfire_track: bass:          R 2 3 4 5 6 7 . | 8 . r . R - - .}
{x_campfire_track: rhythm guitar: . . X . u m X .}
{x_campfire_track: guitar:        strum}
{x_campfire_track: pad:           ~}
{x_campfire_end_of_groove}
{x_campfire_start_of_groove: label="Waltz" time="3/4"}
{x_campfire_track: bass:  R . .}
{x_campfire_track: keys:  . x x}
{x_campfire_end_of_groove}

{start_of_grid: Intro}
{x_campfire_groove: Waltz}
| G . . | C . . | D . . | G . . |
{end_of_grid}

{start_of_grid: Chords}
{x_campfire_groove: boom-chuck}
{x_campfire_hidden}
| G . . . | C . . . |
{end_of_grid}

{start_of_verse: Verse 1}
{x_campfire_over: label="Chords" times="2"}
{x_campfire_groove: folk}
[G]Words of the [C]verse
{end_of_verse}

{start_of_chorus}
{x_campfire_over: Intro}
[D]Words of the [G]chorus
{end_of_chorus}
"""

    /** A `.groove` file: exactly one groove block. */
    const val GROOVE_FILE = """{x_campfire_start_of_groove: label="Library groove" time="6/8"}
{x_campfire_track: kick: x . . x . .}
{x_campfire_track: bass: R . . 5 . .}
{x_campfire_end_of_groove}
"""

    /**
     * What a later version may write that this one reads only in part: an unknown attribute, an unknown token, a modified
     * token, a group, an unknown instrument, a track's attributes, an unknown directive inside the groove's block, an
     * unknown `x_campfire_` directive beside it, and a groove line in an environment this version plays nothing of.
     */
    const val LATER = """{x_campfire_groove: Later}
{x_campfire_start_of_groove: label="Later" time="4/4" humanize="0.2"}
{x_campfire_track: kick:  x . Q . x@60 . X? .}
{x_campfire_track: hat:   x x (x x x) x x x x x}
{x_campfire_track: sitar: R . . . 5 . . .}
{x_campfire_track: bass:  R . . . 5 . . . ; octave="-1" volume="0.8"}
{x_campfire_accent: kick 1 3}
{x_campfire_end_of_groove}
{x_campfire_future: label="Later"}

{start_of_grid}
| G . . . |
{end_of_grid}

{start_of_tab}
{x_campfire_groove: Later}
e|--0--|
{end_of_tab}
"""

    /** A groove naming a feature this version does not know: read only, played as the automatic groove. */
    const val REQUIRES = """{x_campfire_start_of_groove: label="Tuplets" time="4/4" requires="tuplets"}
{x_campfire_track: kick: x . (x x x) .}
{x_campfire_end_of_groove}
"""
}
