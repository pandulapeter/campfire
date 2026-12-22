/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.formats.musicxml

/** Where the tuplets of a measure start, as ABC opens them: `(3:2:4` is three in the time of two over the next four notes. */
internal object AbcTuplets {

    /** What to write before each event of [events] a tuplet starts on, by its index. */
    fun startsIn(events: List<AbcVoice.Event>): Map<Int, String> {
        val starts = mutableMapOf<Int, String>()
        var index = 0
        while (index < events.size) {
            val tuplet = events[index].note?.tuplet
            if (tuplet == null) {
                index++
                continue
            }
            var run = index + 1
            while (run < events.size && events[run].note?.tuplet?.let { it.actual == tuplet.actual && it.normal == tuplet.normal } == true) run++
            val end = endOf(events, index, run, tuplet.actual)
            starts[index] = "(${tuplet.actual}:${tuplet.normal}:${end - index}"
            index = end
        }
        return starts
    }

    /** The end of the tuplet at [start]: where its bracket stops, the next one's starts, or, unmarked, where its notes fill it. */
    private fun endOf(events: List<AbcVoice.Event>, start: Int, run: Int, actual: Int): Int {
        val unit = (start until run).minOf { events[it].shapes.first() }
        var filled = 0
        for (index in start until run) {
            val tuplet = events[index].note!!.tuplet!!
            if (index > start && tuplet.isStart) return index
            filled += events[index].shapes.first()
            if (tuplet.isStop) return index + 1
            if (!events[start].note!!.tuplet!!.isStart && filled % (unit * actual) == 0) return index + 1
        }
        return run
    }
}
