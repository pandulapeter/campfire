/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.midi.implementation

/**
 * These names with a number after each that repeats one before it ("Synth", "Synth 2"), for a system that knows its outputs by
 * their names alone and may give several the same: with nothing to tell them apart, neither could ever be sent to. Only as
 * lasting as the order the system lists them in.
 */
internal fun List<String>.numberedWhereAlike(): List<String> {
    val taken = toMutableSet()
    val seen = mutableSetOf<String>()
    return map { name ->
        if (seen.add(name)) name else generateSequence(2) { it + 1 }.map { "$name $it" }.first(taken::add)
    }
}
