/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

/**
 * A grid that writes one run of bars out several times in a row with no repeat sign (a riff on two rows), folded into
 * that run repeated: `| A | D |` twice becomes `|: A | D :|`, which plays the same at its own place and lets a part sung
 * over it play the run fewer times than the grid does, a pass being a round of the repeat.
 */
internal object GridFolds {

    /**
     * How many times [written] (a grid's lines, heard as [bars]) writes its shortest run of bars out, 1 where it cannot be
     * folded: it has repeats or a count of its own, a strum row, a label in a margin after its first line, text after a
     * line's bars, no chord sounding, or bars that are no run played over.
     */
    fun foldsOf(written: List<GridWrittenLine>, bars: List<GridPlayedBar>): Int {
        if (GridSectionPasses.passesOf(written) != 1) return 1
        if (written.any { it.isStrumRow || it.bars.isEmpty() || !it.trailing.isNullOrBlank() }) return 1
        if (written.drop(1).any { it.margin != null } || bars.size != written.sumOf { it.bars.size }) return 1
        val heard = bars.map { it.chords to it.cells }
        if (heard.all { (chords, _) -> chords.all { it.name == null } }) return 1
        val run = (1..heard.size / 2).firstOrNull { length -> heard.size % length == 0 && heard.indices.all { heard[it] == heard[it % length] } }
        return run?.let { heard.size / it } ?: 1
    }

    /**
     * [text] with the grid [environment] folded ([foldsOf]): the first run of its bars kept, a line cut after the run's last
     * bar where the run ends inside it, every later line of bars taken out, and the repeat written around what is left
     * ([GridSectionPasses.withPasses]), the lines from the one cut to the run's end broken again ([ChordProGridRowBreaks]).
     * Unchanged where the grid cannot be folded.
     */
    fun withFolded(text: String, environment: Int): String {
        val edit = GridEdit(text, environment)
        val folds = foldsOf(edit.written, ChordProGridPlayback.barsOf(edit.lines.map { it.text.tokens }))
        if (folds < 2) return text
        val kept = edit.chordBarCount / folds
        var seen = 0
        var lastKept = 0
        edit.written.forEachIndexed { line, writtenLine ->
            when {
                seen >= kept -> edit.write(line, null)
                seen + writtenLine.bars.size > kept -> edit.textOf(line)?.let { edit.write(line, cutAfter(it, bars = kept - seen)) }
            }
            if (seen < kept) lastKept = line
            seen += writtenLine.bars.size
        }
        return ChordProGridRowBreaks.withRunReflowed(GridSectionPasses.withPasses(edit.applied(), environment, folds), environment, lastKept)
    }

    /** The line up to the bar line closing its first [bars] bars. */
    private fun cutAfter(line: GridLineText, bars: Int): String {
        val closing = line.bars[bars - 1].closing?.let(line.words::get) ?: return line.raw
        return line.raw.substring(0, closing.range.last + 1)
    }
}
