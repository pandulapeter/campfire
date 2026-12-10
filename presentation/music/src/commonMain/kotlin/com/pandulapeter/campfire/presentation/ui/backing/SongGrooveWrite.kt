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
 * saves, a built-in copy left unchanged named by its id alone again, [copies] those named apart as it opened); nothing either where the file changed meanwhile
 * (sync, another write), which the edits are not written over; else the draft as Save would write it.
 */
fun songGrooveWriteOf(
    fileText: String,
    openedText: String,
    draft: String,
    file: String,
    builtIns: List<Pair<String, BackingStyle>>,
    copies: Map<String, String> = emptyMap(),
): SongGrooveWrite {
    if (draft == openedText) return SongGrooveWrite.Unchanged
    val saved = SongBackingText.savedTextOf(draft, builtIns, copies)
    return when {
        saved == fileText -> SongGrooveWrite.Unchanged
        file != fileText -> SongGrooveWrite.FileChanged
        else -> SongGrooveWrite.Write(saved)
    }
}

/**
 * One write of song details' groove sheet into the song [fileName]: the file held [fileText] when the draft was [openedText]
 * (as the sheet opened, or as it was last written), the draft is [draft] now; what [write] makes of that against the file
 * as it is then ([songGrooveWriteOf]).
 */
data class SongGrooveEdit(
    val fileName: String,
    val fileText: String,
    val openedText: String,
    val draft: String,
    val builtIns: List<Pair<String, BackingStyle>>,
    val copies: Map<String, String>,
) {
    fun write(file: String) = songGrooveWriteOf(fileText, openedText, draft, file, builtIns, copies)
}

/** What writes song details' groove sheet into its song, [SongSectionGrooves] in the app. */
interface SongGrooveWriter {

    /** Writes [edit] where it changed anything, handing the text written to [onWritten]; says so where it could not. */
    fun writeEdited(edit: SongGrooveEdit, onWritten: (String) -> Unit)

    /** Has [flush] run whenever the app is paused or left, until the returned call takes it back. */
    fun whileOpen(flush: () -> Unit): () -> Unit
}

/** How a write of the groove sheet ended ([songGrooveOutcomeOf]), and its [breadcrumb]. */
sealed class SongGrooveOutcome(val breadcrumb: String) {

    data class Written(val text: String) : SongGrooveOutcome("Song groove sheet written")

    data object Unchanged : SongGrooveOutcome("Song groove sheet written: unchanged")

    /** Not written, which the user is told: [reason] names why in the breadcrumb. */
    data class NotWritten(val reason: String) : SongGrooveOutcome("Song groove sheet not written: $reason")
}

/**
 * How a write of the groove sheet ended, [write] being what was made of the file as it was read, or null where the edit
 * never ran: the store reads no file that is gone, which is no write either.
 */
fun songGrooveOutcomeOf(write: SongGrooveWrite?) = when (write) {
    null -> SongGrooveOutcome.NotWritten("the song's file is gone")
    SongGrooveWrite.FileChanged -> SongGrooveOutcome.NotWritten("the file changed meanwhile")
    SongGrooveWrite.Unchanged -> SongGrooveOutcome.Unchanged
    is SongGrooveWrite.Write -> SongGrooveOutcome.Written(write.text)
}
