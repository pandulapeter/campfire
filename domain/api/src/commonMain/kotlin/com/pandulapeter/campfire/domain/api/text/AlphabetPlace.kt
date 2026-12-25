/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.api.text

/**
 * Where a letter stands among all characters: by its code, except for the letters of Persian and Ukrainian (and the Russian
 * ё) that Unicode lists away from their alphabet, which would send a title in پ or in і past the last letter. Each stands
 * right after its neighbor in [NEIGHBORS]. No two characters share a place, so an order made of these is total.
 *
 * Persian has ه after و, and Arabic before it: Persian is the one of the two the app is written in.
 */
internal fun Char.alphabetPlace(): Int {
    // Every Latin text is compared without looking into the table.
    val index = if (this < FIRST_MOVED) -1 else MOVED_LETTERS.indexOf(this)
    if (index < 0) return code * PLACES_PER_CHARACTER
    val neighbor = NEIGHBORS[index]
    return neighbor.code * PLACES_PER_CHARACTER + index - NEIGHBORS.indexOf(neighbor) + 1
}

/** The letters that do not stand where their code does, those after one neighbor together and in their order. */
private const val MOVED_LETTERS = "ҐЁЄІЇґёєіїپچژکگهی"

/** The letter each of [MOVED_LETTERS] comes after, at the same index: one that stands where its own code does. */
private const val NEIGHBORS = "ГЕЕИИгееииبجزككوي"

private const val FIRST_MOVED = 'Ё'

/** Room after every character for the letters moved there, of which there are two at most. */
private const val PLACES_PER_CHARACTER = 3
