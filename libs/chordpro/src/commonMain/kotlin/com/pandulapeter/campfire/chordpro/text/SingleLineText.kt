/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.text

/**
 * This text as a field of one line takes it when several are pasted: its lines a space apart, blank ones left out, and
 * no space where it only starts or ends with a line break. A text of one line is as it was, its spaces included.
 */
public fun String.asSingleLine(): String {
    val lines = lines()
    if (lines.size == 1) return this
    return lines.mapIndexed { index, line ->
        when (index) {
            0 -> line.trimEnd()
            lines.lastIndex -> line.trimStart()
            else -> line.trim()
        }
    }.filter { it.isNotEmpty() }.joinToString(" ")
}
