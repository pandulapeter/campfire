/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro

import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricEdits
import com.pandulapeter.campfire.chordpro.model.ChordProSummary

/**
 * [ChordProParser.summarize] for a text that is edited one keystroke at a time, which is how the editor keeps its title,
 * artist and key current as they are typed. Most keystrokes are lyrics, and the only things a lyric line - not a
 * directive, not a comment, outside any tab, grid or environment that reads its lines differently - hands the summary
 * are the chord names in its brackets and whether it is blank. So a lyric edit ([ChordProLyricEdits]: one that stays
 * inside one such line, outside its brackets, adds or removes no syntax, and leaves the line a non-blank lyric line)
 * returns the summary it had, chords on the line or not. Anything the cache cannot prove to be that is summarized again
 * from scratch: the answer is always exactly what a full parse would give.
 *
 * One instance follows one text; it is not safe to share between threads.
 */
public class ChordProSummaryCache internal constructor(
    private val summarize: (String) -> ChordProSummary,
) {
    /** Follows a text written in [notation], see [ChordProParser.summarize]. */
    public constructor(notation: ChordNotation = ChordNotation.STANDARD) : this({ text -> ChordProParser.summarize(text, notation) })

    private var previousText: String? = null
    private var previousSummary: ChordProSummary? = null
    private val edits = ChordProLyricEdits()

    /** Forgets the text followed so far, so that the next [summaryOf] is a full parse. */
    public fun clear() {
        previousText = null
        previousSummary = null
        edits.clear()
    }

    /** The summary of [text], equal to what [ChordProParser.summarize] returns for it. */
    public fun summaryOf(text: String): ChordProSummary {
        val oldSummary = previousSummary
        if (oldSummary != null && (text === previousText || text == previousText)) return oldSummary
        previousText = text
        if (edits.follow(text) != null && oldSummary != null) return oldSummary
        return summarize(text).also { previousSummary = it }
    }
}
