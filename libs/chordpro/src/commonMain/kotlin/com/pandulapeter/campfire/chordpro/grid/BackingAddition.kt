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

/** What Add backing wrote ([ChordProAddedBacking]), or why it wrote nothing. */
public sealed interface BackingAddition {

    /** The [text] written: [newGrids] hidden grids written (none where a grid the song holds was used), [parts] sections played over them. */
    public data class Written(val text: String, val newGrids: Int, val parts: Int) : BackingAddition

    /** Nothing written, for [reason]. */
    public data class Refused(val reason: Reason) : BackingAddition

    /** Why nothing was written, as a breadcrumb names it. */
    public enum class Reason(public val breadcrumb: String) {
        NOT_A_LYRIC_SECTION("not a lyric section"),
        NO_CHORDS("no chords"),
        ALREADY_BACKED("already backed"),
        NO_FREE_NAME("no free name"),
        NOTHING_TO_BACK("nothing to back"),
        NOT_SIMILAR("bars no longer similar"),
    }
}
