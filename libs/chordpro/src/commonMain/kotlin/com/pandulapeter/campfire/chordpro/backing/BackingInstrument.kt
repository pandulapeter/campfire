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
 *
 * @property isDrum Whether the instrument is a drum, which plays hits where the others play the chord the grid names.
 */
public enum class BackingInstrument(public val id: String, public val isDrum: Boolean) {
    KICK("kick", isDrum = true),
    SNARE("snare", isDrum = true),
    HAT("hat", isDrum = true),
    OPEN_HAT("openhat", isDrum = true),
    RIM("rim", isDrum = true),
    CLAP("clap", isDrum = true),
    LOW_TOM("lowtom", isDrum = true),
    MID_TOM("midtom", isDrum = true),
    HIGH_TOM("hightom", isDrum = true),
    CRASH("crash", isDrum = true),
    RIDE("ride", isDrum = true),
    SHAKER("shaker", isDrum = true),
    TAMBOURINE("tambourine", isDrum = true),
    COWBELL("cowbell", isDrum = true),
    BASS("bass", isDrum = false),
    GUITAR("guitar", isDrum = false),
    UKULELE("ukulele", isDrum = false),
    MANDOLIN("mandolin", isDrum = false),
    BANJO("banjo", isDrum = false),
    PAD("pad", isDrum = false),
    KEYS("keys", isDrum = false),
    ORGAN("organ", isDrum = false),
    VIBRAPHONE("vibraphone", isDrum = false),
    MARIMBA("marimba", isDrum = false),
    ;

    public companion object {

        /** The instrument [id] names, in any case, or null for one Campfire does not play. */
        public fun of(id: String): BackingInstrument? = entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
    }
}
