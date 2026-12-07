/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.backing

/**
 * An instrument a backing track can play, by the [id] a style's line names it with. The ids are stored values, written
 * into the user's files: never renamed.
 */
public enum class BackingInstrument(public val id: String) {
    KICK("kick"),
    SNARE("snare"),
    HAT("hat"),
    OPEN_HAT("openhat"),
    RIM("rim"),
    CLAP("clap"),
    BASS("bass"),
    GUITAR("guitar"),
    PAD("pad"),
    ;

    /** Whether the instrument is a drum, which plays hits where the others play the chord the grid names. */
    public val isDrum: Boolean get() = this != BASS && this != GUITAR && this != PAD

    public companion object {

        /** The instrument [id] names, in any case, or null for one Campfire does not play. */
        public fun of(id: String): BackingInstrument? = entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
    }
}
