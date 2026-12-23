/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.rendering

import com.pandulapeter.campfire.chordpro.edit.ChordProLyricMarks
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineBreaks
import kotlin.concurrent.Volatile

/**
 * Keeps what is drawn on a song's tabs, grids, and notation on its notes as the editor writes it. A save counts the notes
 * again in the file, which an undo in the editor takes back, or one that was being typed in meanwhile never has: the strokes
 * are then numbered as in a text written before, so the last few of them are kept.
 */
internal class WrittenDrawings {

    /** The last one first. */
    @Volatile
    private var texts = emptyList<String>()

    /** [text] as it is to be written over [replaced], with the line breaks of that. */
    fun write(replaced: String, text: String): String {
        // A file this did not write is another song's, or was changed elsewhere.
        val known = if (replaced in texts) listOf(replaced) + (texts - replaced) else listOf(replaced)
        val written = ChordProLineBreaks.asWrittenIn(fileText = replaced, text = ChordProLyricMarks.withRunMarksKept(known, text))
        texts = (listOf(written) + known).distinct().take(MAX_TEXTS)
        return written
    }

    private companion object {
        const val MAX_TEXTS = 8
    }
}
