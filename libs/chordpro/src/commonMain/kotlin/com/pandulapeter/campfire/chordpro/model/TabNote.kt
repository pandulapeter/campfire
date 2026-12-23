/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.model

/** A note of a tab: the [frets] sounding at one moment of the staff on the lines [staff] (indices among the tab's), its topmost first. */
public class TabNote(public val staff: List<Int>, public val frets: List<Fret>) {

    /** A fret number, on the tab's [line], at its [columns]. */
    public class Fret(public val line: Int, public val columns: IntRange)
}
