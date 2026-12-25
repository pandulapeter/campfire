/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.importing

/**
 * The strumming patterns a chord site draws beside a song: a caption ending in the pattern's tempo (`Main Pattern 84 bpm`)
 * over its beats, one a line (`1`, `&`, `2`, …). The beats are what tells the caption from a list of other songs with their
 * tempos and from a site's own metronome, so the song may be told its tempo by it, and neither line is ever the song's.
 *
 * [lines] are the captions and the beats, [tempo] the first pattern's: the ones after it are played slower or in double
 * time at places the page does not always say.
 */
internal data class PageStrumming(val lines: Set<Int>, val tempo: Int?) {

    companion object {

        fun of(lines: List<String>): PageStrumming {
            val printed = lines.indices.filter { lines[it].isNotBlank() }
            val patterns = printed.indices.mapNotNull { at ->
                val tempo = caption.matchEntire(lines[printed[at]].trim())?.groupValues?.get(1)?.toInt()?.takeIf { it in TEMPOS } ?: return@mapNotNull null
                val beats = printed.subList(at + 1, printed.size).takeWhile { beat.matches(lines[it].trim()) }
                val marks = beats.map { lines[it].trim() }
                if (marks.firstOrNull() == "1" && "2" in marks) tempo to beats + printed[at] else null
            }
            return PageStrumming(lines = patterns.flatMap { it.second }.toSet(), tempo = patterns.firstOrNull()?.first)
        }

        private val caption = Regex("^(?:.*\\s)?([0-9]{2,3}) ?bpm$", RegexOption.IGNORE_CASE)
        private val beat = Regex("^(?:[0-9]{1,2}|[&+ea])$")

        /** The tempos a metronome counts, outside of which a number is some other one. */
        private val TEMPOS = 20..300
    }
}
