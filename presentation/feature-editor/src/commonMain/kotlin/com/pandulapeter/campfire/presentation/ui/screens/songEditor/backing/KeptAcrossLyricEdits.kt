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
 * A memo of [compute], worked out of a song's text from nothing a lyric edit can change ([ChordProLyricEdits]): the
 * built-in styles a song names by id, read off its style lines and style blocks. Its answer is kept across the text's
 * lyric edits and worked out again for any other change, so it is always [compute]'s.
 */
internal class KeptAcrossLyricEdits<T>(private val compute: (String) -> T) {

    private val edits = ChordProLyricEdits()
    private var input: String? = null
    private var output: T? = null

    fun of(text: String): T {
        val lastInput = input

        @Suppress("UNCHECKED_CAST")
        val lastOutput = output as T
        if (lastInput != null) {
            if (text === lastInput || text == lastInput) return lastOutput
            if (edits.follow(text) != null) return lastOutput.also { input = text }
        } else {
            edits.clear()
            edits.follow(text)
        }
        // The edits follow the text from here on, so its answer must be the one kept, or nothing at all.
        input = null
        return compute(text).also {
            input = text
            output = it
        }
    }
}
