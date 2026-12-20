/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor.backing

import com.pandulapeter.campfire.chordpro.edit.ChordProLyricEdits

/**
 * A memo of [transform], a rewrite of a song's text that copies the words of its lyric lines as they are, line by line,
 * and decides everything else from what a lyric edit cannot change ([ChordProLyricEdits]): a notation's conversion, a
 * built-in style opened as a copy or named by its id again. Asked for the text it was last asked for, given the [key]
 * its answer was worked out with, it answers at once; asked for that text changed by a lyric edit, it answers the last
 * answer with the edited line and everything after it taken from the new text, where the last answer ended with exactly
 * that stretch of the last text (the rewrite left the line and all below it as written), so that a letter typed costs
 * comparisons rather than reading the song again. Anything else, a `♯` or `♭` typed or taken out included (which a
 * conversion reads across the whole text), is rewritten from scratch, so the answer is always [transform]'s.
 */
internal class LineWiseMemo(private val transform: (String) -> String) {

    private val edits = ChordProLyricEdits()
    private var input: String? = null
    private var output: String? = null
    private var key: Any? = null

    fun of(text: String, key: Any? = null): String {
        val lastInput = input
        val lastOutput = output
        if (lastInput != null && lastOutput != null && key == this.key) {
            if (text === lastInput || text == lastInput) return lastOutput
            val lineStart = edits.follow(text)
            if (lineStart != null && !hasAccidentalSign(lastInput, lineStart) && !hasAccidentalSign(text, lineStart)) {
                val tail = lastInput.length - lineStart
                val kept = lastOutput.length - tail
                if (kept >= 0 && lastOutput.regionMatches(kept, lastInput, lineStart, tail)) {
                    return (lastOutput.substring(0, kept) + text.substring(lineStart)).also { remember(text, it, key) }
                }
            }
        } else {
            edits.clear()
            edits.follow(text)
        }
        // The edits follow the text from here on, so its answer must be the one kept, or nothing at all.
        input = null
        output = null
        return transform(text).also { remember(text, it, key) }
    }

    private fun remember(text: String, transformed: String, key: Any?) {
        input = text
        output = transformed
        this.key = key
    }

    /** Whether the line of [text] starting at [lineStart] holds a sign the notation's conversion reads in any line. */
    private fun hasAccidentalSign(text: String, lineStart: Int): Boolean {
        val end = text.indexOf('\n', lineStart).let { if (it < 0) text.length else it }
        for (offset in lineStart until end) if (text[offset] == '♯' || text[offset] == '♭') return true
        return false
    }
}
