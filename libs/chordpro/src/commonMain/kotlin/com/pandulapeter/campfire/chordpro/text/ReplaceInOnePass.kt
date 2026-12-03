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
 * [input] with every match of this expression replaced by what [transform] makes of it, as [Regex.replace] does, in time
 * growing with [input]'s length alone: [Regex.replace] with a transform looks for each match the way [Regex.findAll] does,
 * which [findAllInOnePass] is there to avoid.
 */
public fun Regex.replaceInOnePass(input: CharSequence, transform: (MatchResult) -> CharSequence): String = buildString {
    var end = 0
    findAllInOnePass(input).forEach { match ->
        appendRange(input, end, match.range.first)
        append(transform(match))
        end = match.range.last + 1
    }
    appendRange(input, end, input.length)
}
