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

/** What closing a song's style sheet writes into the song ([songStyleWriteOf]). */
sealed interface SongStyleWrite {

    /** Nothing: the styles were left as the file holds them. */
    data object Unchanged : SongStyleWrite

    /**
     * Nothing, though the styles were edited: the file changed meanwhile in a line the sheet changed, or next to one, or so
     * that the two together would name a style neither holds, or hold one twice.
     */
    data object FileChanged : SongStyleWrite

    /** [text], over the text the sheet opened on, or merged with a change made meanwhile elsewhere in the file where [isMerged]. */
    data class Write(val text: String, val isMerged: Boolean) : SongStyleWrite
}

/**
 * What closing the style sheet writes into a song's file, which held [fileText] as it opened, the sheet's draft having
 * opened as [openedText] ([SongBackingText.openedTextOf]) and closing as [draft], the file holding [file] now. Nothing
 * where the draft is as it opened, or is written back as the file was ([SongBackingText.savedTextOf], as the editor
 * saves: every style in full, but a built-in the file named by its id, [copies], left unchanged and named so again). Where
 * the file changed meanwhile (sync, another write), the draft's changes are merged into it line by line ([linesMerged]) where
 * they touch other lines than that change did and the styles still add up ([isMergeSound]), else nothing is written, so a
 * change made meanwhile is never written over; else the draft as Save would write it. A file already
 * holding that text (a write that ran but whose answer was lost, or the same edit synced from another device) is a write of
 * it, written by nothing, so that the next write of the same sheet compares with it rather than taking it for a change.
 */
fun songStyleWriteOf(
    fileText: String,
    openedText: String,
    draft: String,
    file: String,
    builtIns: List<Pair<String, BackingStyle>>,
    copies: Map<String, String>,
): SongStyleWrite {
    if (draft == openedText) return SongStyleWrite.Unchanged
    val saved = SongBackingText.savedTextOf(draft, builtIns, copies)
    return when {
        saved == fileText -> SongStyleWrite.Unchanged
        saved == file -> SongStyleWrite.Write(saved, isMerged = false)
        file != fileText -> linesMerged(base = fileText, ours = saved, theirs = file)
            ?.takeIf { isMergeSound(it, ours = saved, theirs = file) }
            ?.let { SongStyleWrite.Write(it, isMerged = true) }
            ?: SongStyleWrite.FileChanged

        else -> SongStyleWrite.Write(saved, isMerged = false)
    }
}

/**
 * One write of a song's style sheet into the song [fileName]: the file held [fileText] when the draft was [openedText]
 * (as the sheet opened, or as it was last written), the draft is [draft] now; what [write] makes of that against the file
 * as it is then ([songStyleWriteOf]).
 */
data class SongStyleEdit(
    val fileName: String,
    val fileText: String,
    val openedText: String,
    val draft: String,
    val builtIns: List<Pair<String, BackingStyle>>,
    val copies: Map<String, String>,
) {
    fun write(file: String) = songStyleWriteOf(fileText, openedText, draft, file, builtIns, copies)
}

/** What writes a song's style sheet into its song: the song editor's field (`EditorStyleWrites`). */
interface SongStyleWriter {

    /**
     * Writes [edit] where it changed anything: the text written, or null where nothing was (said in a message where it
     * could not be). Throws nothing but a cancellation.
     */
    suspend fun writeEdited(edit: SongStyleEdit): String?

    /** Runs [write] where it outlives the sheet. */
    fun launch(write: suspend () -> Unit)
}

/** How a write of the style sheet ended ([songStyleOutcomeOf]), and its [breadcrumb]. */
sealed class SongStyleOutcome(val breadcrumb: String) {

    /** [text] written, merged with a change made meanwhile where [isMerged]. */
    data class Written(val text: String, val isMerged: Boolean) : SongStyleOutcome(
        if (isMerged) "Song style sheet written over a change made meanwhile" else "Song style sheet written",
    )

    data object Unchanged : SongStyleOutcome("Song style sheet written: unchanged")

    /** Not written, which the user is told: [reason] names why in the breadcrumb. */
    data class NotWritten(val reason: String) : SongStyleOutcome("Song style sheet not written: $reason")
}

/**
 * How a write of the style sheet ended, [write] being what was made of the file as it was read, or null where the edit
 * never ran: the store reads no file that is gone, which is no write either.
 */
fun songStyleOutcomeOf(write: SongStyleWrite?) = when (write) {
    null -> SongStyleOutcome.NotWritten("the song's file is gone")
    SongStyleWrite.FileChanged -> SongStyleOutcome.NotWritten("the file changed meanwhile")
    SongStyleWrite.Unchanged -> SongStyleOutcome.Unchanged
    is SongStyleWrite.Write -> SongStyleOutcome.Written(write.text, write.isMerged)
}
