/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.chordpro.backing.BackingStyle

/** What closing song details' groove sheet writes into the song's file ([songGrooveWriteOf]). */
sealed interface SongGrooveWrite {

    /** Nothing: the grooves were left as the file holds them. */
    data object Unchanged : SongGrooveWrite

    /** Nothing, though the grooves were edited: the file no longer holds the text the sheet opened on. */
    data object FileChanged : SongGrooveWrite

    /** [text], over the text the sheet opened on. */
    data class Write(val text: String) : SongGrooveWrite
}

/**
 * What closing the groove sheet writes into a song's file, which held [fileText] as it opened, the sheet's draft having
 * opened as [openedText] ([SongBackingText.openedTextOf]) and closing as [draft], the file holding [file] now. Nothing
 * where the draft is as it opened, or is written back as the file was ([SongBackingText.savedTextOf], as the editor
 * saves, a built-in copy left unchanged named by its id alone again); nothing either where the file changed meanwhile
 * (sync, another write), which the edits are not written over; else the draft as Save would write it.
 */
fun songGrooveWriteOf(
    fileText: String,
    openedText: String,
    draft: String,
    file: String,
    builtIns: List<Pair<String, BackingStyle>>,
): SongGrooveWrite {
    if (draft == openedText) return SongGrooveWrite.Unchanged
    val saved = SongBackingText.savedTextOf(draft, builtIns)
    return when {
        saved == fileText -> SongGrooveWrite.Unchanged
        file != fileText -> SongGrooveWrite.FileChanged
        else -> SongGrooveWrite.Write(saved)
    }
}
