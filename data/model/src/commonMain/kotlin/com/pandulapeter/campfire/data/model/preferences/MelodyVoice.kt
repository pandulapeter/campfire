/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.preferences

/**
 * What an ABC tune's melody is played on over its backing ([BackingMixer.melodyVoice]), in the order offered. The default
 * is a struck voice, since a held one under a band's own held chords is hard to tell from them. The [id] is stored: never
 * renamed.
 */
enum class MelodyVoice(val id: String) {
    VIBRAPHONE("vibraphone"),
    KEYS("keys"),
    GUITAR("guitar"),
    ORGAN("organ"),

    /** The tuner's plain held tone. */
    TONE("tone"),
}
