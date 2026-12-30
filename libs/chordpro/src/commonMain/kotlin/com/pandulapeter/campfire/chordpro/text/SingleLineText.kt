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

/** Every line break Unicode names, Word's own (`\u000B`) among them. The pair is first, so that it is one break. */
private val LINE_BREAKS = arrayOf("\r\n", "\n", "\r", "\u000B", "\u000C", "\u0085", "\u2028", "\u2029")

/**
 * This text as a field of one line takes it when several are pasted: its lines a space apart, blank ones left out, and
 * no space where it only starts or ends with a line break. A text of one line is as it was, its spaces included.
 */
public fun String.asSingleLine(): String {
    val lines = split(*LINE_BREAKS)
    if (lines.size == 1) return this
    return lines.mapIndexed { index, line ->
        when (index) {
            0 -> line.trimEnd()
            lines.lastIndex -> line.trimStart()
            else -> line.trim()
        }
    }.filter { it.isNotEmpty() }.joinToString(" ")
}
