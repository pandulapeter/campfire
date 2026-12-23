/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.svg

/** The path data of an SVG picture (`M10 10h5v5z`), whatever wrote it. */
internal object SvgPathData {

    /**
     * [data] written out in full, every command before its own numbers and a space between any two (`M 10.0 10.0 h 5.0`), so
     * that no platform's own reader has to know the shorthand a tool that makes files small leaves; null where it is not
     * path data to its end.
     */
    fun normalized(data: String): String? {
        val reader = SvgNumberReader(data)
        val path = StringBuilder(data.length)
        reader.skipWhitespace()
        while (!reader.isAtEnd) {
            val command = reader.peek()
            val shape = ARGUMENTS[command.lowercaseChar()] ?: return null
            // A path that draws from nowhere is none.
            if (path.isEmpty() && command.lowercaseChar() != 'm') return null
            reader.skip()
            reader.skipWhitespace()
            var written = command
            do {
                path.append(written)
                shape.forEachIndexed { index, argument ->
                    if (index > 0) reader.skipSeparator()
                    path.append(' ')
                    if (argument == FLAG) path.append(if (reader.flag() ?: return null) '1' else '0') else path.append(reader.number() ?: return null)
                }
                path.append(' ')
                reader.skipSeparator()
                // The pairs after a move's first are lines.
                if (command == 'm') written = 'l' else if (command == 'M') written = 'L'
            } while (shape.isNotEmpty() && !reader.isAtEnd && !reader.peek().isLetter())
        }
        return path.trimEnd().toString()
    }

    private const val FLAG = 'f'

    /** What follows each command: a number ('n') or a [FLAG] for each argument. */
    private val ARGUMENTS = mapOf('m' to "nn", 'l' to "nn", 'h' to "n", 'v' to "n", 'c' to "nnnnnn", 's' to "nnnn", 'q' to "nnnn", 't' to "nn", 'a' to "nnnffnn", 'z' to "")
}
