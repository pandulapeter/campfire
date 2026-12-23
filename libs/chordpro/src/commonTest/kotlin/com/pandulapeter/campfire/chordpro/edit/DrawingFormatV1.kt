/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

/** A song drawn on in version 1 of `documentation/DRAWING_FORMAT.md`, as the first version to release it writes it: never edited. */
internal object DrawingFormatV1 {

    const val SONG = """{title: Drawn on}

{x_campfire_mark: tool="pen" color="red" at="6" path="0 -40 12 3 40 -8"}
{x_campfire_mark: tool="highlighter" color="yellow" at="0" to="11" span="560" path="0 -30 560 0"}
[Am]There is a [C]house

{x_campfire_mark: tool="pen" color="red" at="0" down="2" drop="840" path="-60 -90 -25 10 0 960 25 10"}
They [Am]call the [C]Rising Sun
{x_campfire_mark: tool="pen" color="green" at="9" to="3" down="1" drop="300" path="-90 -90 180 0 0 480 -180 0 0 -480"}
And it's [Am]been the [C]ruin
{x_campfire_mark: tool="pen" color="blue" at="3" row="chords" path="-20 10 40 -70 40 60 -80 10"}
Of [D]many a poor [F]boy

{x_campfire_mark: tool="pen" color="blue" note="2" path="-40 0 40 -40 40 40 -40 40 -40 -40"}
{x_campfire_mark: tool="pen" color="green" note="0" to="3" span="720" path="-10 -60 750 4"}
{start_of_tab}
e|-0---2---|-12-|
B|---1-----|----|
{end_of_tab}

{x_campfire_mark: tool="highlighter" color="green" bar="0" to="1" span="600" path="-150 0 900 0"}
{start_of_grid}
| C . . . | G . . . |
{end_of_grid}

{x_campfire_mark: tool="pen" color="red" note="1" path="0 0"}
{start_of_abc}
X:1
K:C
"Am"C z [CEG] {a}d|
{end_of_abc}

{x_campfire_mark: tool="pen" color="red" line="1" path="5 5"}
{start_of_ly}
c d e

f g a
{end_of_ly}
"""

    /** What a version after this one may add: read as far as it is understood, and never lost. */
    const val LATER = """{x_campfire_mark: tool="pen" color="purple" width="3" note="0" path="0 0 10 10"}
{x_campfire_mark: tool="brush" color="red" note="0" path="0 0"}
{x_campfire_mark: tool="pen" color="red" string="2" path="0 0"}
{start_of_tab}
e|-0-1-|
{end_of_tab}
"""
}
