/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.tabs

import com.pandulapeter.campfire.chordpro.ChordProTime
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.grid.ChordProGridPlayback
import com.pandulapeter.campfire.chordpro.grid.blockKeys
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.chordpro.syntax.ChordProTokens

/**
 * A song's tabs as music to play: each `{start_of_tab}` environment's notes at the moments its columns put them on, and
 * the chords named over its staff, read the way the tab convention writes time.
 *
 * - **Bars** are the spans between the columns where every staff line of a system has a bar line, each a bar of the time
 *   signature in force at the tab's first line (4/4 where the song names none). A system with no bar line is one bar,
 *   silent where it is wider than a bar is written and nothing closes it, as is a bar only some strings have a bar line in.
 * - **Moments** are the columns where a fret number starts on any string, fret numbers sharing a column (`10` over `-8`)
 *   being one, at the first of them; the letters between frets are techniques.
 * - **A bar is read on a lattice** ([TabBarLattice]): even steps of a division the meter offers
 *   ([BackingStyle.resolutionsOf]), from the bar's first or second column, filling it to within one step (or exactly
 *   after a wider pad), every moment on a step; the coarsest that places them all, unless two placements of it disagree,
 *   which makes the bar unreadable.
 * - **A note sounds its system's tuning as written** ([ChordProTabRetuner.systemsOf]: a named staff, else the standard
 *   tuning [TabPlayer.assumedTuning] picks), on its own instrument, never moved to the reader's.
 * - **A key change** (`{transpose}` further down) is told beside each bar ([TabPlayedBar.keyChange]), never moved into it.
 * - **Repeats**: a count after a system's last bar line (`x3`) plays the system that many times, and a `|:` … `:|` pair
 *   inside a system plays its bars twice. Any other repeat sign is a bar line.
 * - **Chord names** over the staff take effect at the first step at or after their first column within their bar (a
 *   name on a bar line opens the bar after it); a name repeated is no change, and before the first one nothing sounds.
 */
public object ChordProTabPlayback {

    /**
     * Every tab environment of [song] that holds a staff, in the order the song writes them, read for [player] only as far
     * as which standard tuning an unnamed staff is in. [song] should be the one parsed, not moved for a reader
     * (`ChordProTransposer.transpose` with a tab player rewrites the staff for the reader's strings): a tab is heard as
     * written. A chorus recalled later adds nothing, its tab being the one written. Every tab is read, whatever its
     * selector; whether its reader hears it is `ChordProPlays.playsOf`'s.
     */
    public fun tabsOf(song: ChordProSong, player: TabPlayer): List<PlayableTab> {
        val builders = linkedMapOf<Int, Builder>()
        var tempo = song.metadata.tempo
        var time = song.metadata.time
        val blockKeys = song.blockKeys()
        var isBroken: Boolean
        var lastEnvironment = -1
        song.blocks.forEachIndexed { index, block ->
            isBroken = true
            when (block) {
                is ChordProBlock.Timing -> {
                    tempo = block.tempo
                    time = block.time
                }
                is ChordProBlock.Section -> block.lines.forEach { line ->
                    when (line) {
                        is ChordProLine.Tab -> {
                            val builder = builders.getOrPut(line.environment) { Builder(line, tempo, time) }
                            builder.add(line.text, blockKeys[index], isNewRun = isBroken || lastEnvironment != line.environment)
                            lastEnvironment = line.environment
                            isBroken = false
                        }
                        else -> isBroken = true
                    }
                }
                else -> Unit
            }
        }
        return builders.values.mapNotNull { it.build(player) }
    }

    /** One tab environment's lines as they are found. */
    private class Builder(private val first: ChordProLine.Tab, private val tempo: String?, private val time: String?) {

        /** Its lines, an empty one where a run ends and the next begins, as a run's blank lines arrive at the retuning. */
        private val lines = mutableListOf<String>()

        /** The index of each of [lines] among the tab's lines, blank ones not counted, -1 for a run's end. */
        private val tabLines = mutableListOf<Int>()

        /** The key change each of the tab's lines stands in, by its index among them. */
        private val keyChanges = mutableListOf<Int>()

        fun add(text: String, keyChange: Int, isNewRun: Boolean) {
            if (isNewRun && lines.isNotEmpty()) {
                lines += ""
                tabLines += -1
            }
            lines += text
            tabLines += keyChanges.size
            keyChanges += keyChange
        }

        fun build(player: TabPlayer): PlayableTab? {
            val isStaffLine = lines.map(ChordProTokens::isStaffLine)
            if (isStaffLine.none { it }) return null
            val (beats, unit) = ChordProTime.parse(time) ?: ChordProTime.UNNAMED
            val resolutions = BackingStyle.resolutionsOf(beats, unit)
            val systems = ChordProTabRetuner.systemsOf(lines, isStaffLine, first.selector, player).filter { it.staff.isNotEmpty() }
            var held: String? = null
            val written = mutableListOf<TabPlayedBar>()
            val heard = mutableListOf<TabPlayedBar>()
            val plainRepeats = mutableListOf<TabPlace>()
            systems.forEachIndexed { index, system ->
                val reading = TabSystemBars.read(lines, system, index, tabLines, resolutions, held)
                held = reading.heldChord
                written += reading.bars.map { it.bar }
                plainRepeats += reading.voltas
                val once = heardOnce(reading.bars, plainRepeats)
                repeat(reading.count) { heard += once }
            }
            if (written.isEmpty()) return null
            return PlayableTab(
                environment = first.environment,
                label = first.label,
                selector = first.selector,
                tuning = systems.first().tuning,
                isPlayed = first.isPlayed,
                style = first.style,
                tempo = tempo,
                time = time,
                writtenBars = written.map(::inItsKey),
                bars = heard.take(ChordProGridPlayback.MAX_BARS).map(::inItsKey),
                plainRepeats = plainRepeats.sortedWith(compareBy({ it.lines.first }, { it.columns.first })),
            )
        }

        private fun inItsKey(bar: TabPlayedBar) = keyChanges[bar.lines.first].let { if (it == 0) bar else bar.copy(keyChange = it) }
    }

    /**
     * A system's [bars] in the order heard once: a `:|` goes back to the last `|:` before it and repeats once; a sign
     * without its pair is a bar line, added to [plainRepeats].
     */
    private fun heardOnce(bars: List<TabSystemBars.Written>, plainRepeats: MutableList<TabPlace>): List<TabPlayedBar> {
        val heard = mutableListOf<TabPlayedBar>()
        var repeatStart: Int? = null
        bars.forEachIndexed { index, written ->
            if (written.opensRepeat) {
                repeatStart?.let { plainRepeats += bars[it].repeatOpening!! }
                repeatStart = index
            }
            heard += written.bar
            val start = repeatStart
            written.repeatClosing?.let { closing ->
                if (start == null) {
                    plainRepeats += closing
                } else {
                    bars.subList(start, index + 1).forEach { heard += it.bar }
                    repeatStart = null
                }
            }
        }
        repeatStart?.let { plainRepeats += bars[it].repeatOpening!! }
        return heard
    }
}
