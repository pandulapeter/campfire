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

import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.state.PendingWrites
import com.pandulapeter.campfire.presentation.ui.state.songText.SongTextStore
import kotlinx.coroutines.CancellationException

/**
 * The grooves of a song's sections picked on song details among those its file holds, each written into the song's file
 * at once ([SongBackingText.withSectionGroove]), and those edited in its groove sheet, written as it closes ([writeEdited]):
 * over the text the file holds, under the song write lock, as every song write is (`SongTextStore.editSongText`). The
 * song's screen then draws the new text, and a backing playing it hears it from the next beat.
 */
class SongSectionGrooves(
    private val messageSink: MessageSink,
    private val songTextStore: SongTextStore,
    private val pendingWrites: PendingWrites,
) : SongGrooveWriter {

    /**
     * Gives the grids [environments] of the song [fileName] (a section's grid, or every lone row of a section) the groove
     * its file names [groove] (one it holds, [songGroovesOf]), or the song's where that is null, in one write.
     */
    fun pick(fileName: String, environments: List<Int>, groove: String?) {
        val grids = "${environments.size} grid${if (environments.size == 1) "" else "s"}"
        println(if (groove == null) "Song section's groove cleared: $grids" else "Song section's groove picked: $grids")
        messageSink.launchLibraryChange("pick a song section's groove") {
            songTextStore.editSongText(fileName) { text ->
                environments.fold(text) { written, environment -> SongBackingText.withSectionGroove(written, environment, groove) }
            }
        }
    }

    /**
     * Gives the lyric section of the song [fileName] sung over a grid by its directive [sung] (its ordinal) the groove
     * [groove], or its grid's where that is null, written into the directive.
     */
    fun pickSung(fileName: String, sung: Int, groove: String?) {
        println(if (groove == null) "Sung section's groove cleared" else "Sung section's groove picked")
        messageSink.launchLibraryChange("pick a sung section's groove") {
            songTextStore.editSongText(fileName) { text -> SongBackingText.withSungGroove(text, sung, groove) }
        }
    }

    /**
     * Makes the groove its file names [groove] (one it holds, [songGroovesOf]) the song [fileName]'s own, written into its
     * header's groove line: a song on the automatic style given one of its sections' grooves.
     */
    fun pickSongs(fileName: String, groove: String) {
        println("Song's groove picked")
        messageSink.launchLibraryChange("pick a song's groove") {
            songTextStore.editSongText(fileName) { text -> ChordProBacking.withStyleName(text, groove) }
        }
    }

    /**
     * Writes the grooves the groove sheet edited into the song [fileName] ([songGrooveWriteOf]), returning the text written:
     * nothing where they did not change; merged with a change sync or another write made meanwhile where the two touched
     * different lines; and nothing, said in a message, where they did not, so that such a change is never written over. A failure is
     * said as [MessageSink.launchLibraryChange] says it, since the app's pause and exit run this outside it.
     */
    override suspend fun writeEdited(edit: SongGrooveEdit): String? {
        if (edit.write(file = edit.fileText) == SongGrooveWrite.Unchanged) {
            println("Song groove sheet written: unchanged")
            return null
        }
        return try {
            var write: SongGrooveWrite? = null
            songTextStore.editSongText(edit.fileName) { file ->
                edit.write(file).also { write = it }.let { (it as? SongGrooveWrite.Write)?.text ?: file }
            }
            val outcome = songGrooveOutcomeOf(write)
            println(outcome.breadcrumb)
            when (outcome) {
                is SongGrooveOutcome.Written -> outcome.text
                SongGrooveOutcome.Unchanged -> null
                is SongGrooveOutcome.NotWritten -> null.also { messageSink.sendMessage(Message.SongGrooveNotWritten) }
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            println("The change could not be written (write a song's edited grooves): ${exception.message}")
            messageSink.sendFailure(exception, Message.OperationFailed)
            null
        }
    }

    override fun launch(write: suspend () -> Unit) {
        messageSink.launchLibraryChange("write a song's edited grooves") { write() }
    }

    /**
     * Has [flush] (an open groove sheet's write) written, and awaited, whenever the app is paused or left, until the
     * returned call takes it back.
     */
    override fun whileOpen(flush: suspend () -> Unit): () -> Unit = pendingWrites.whileOpen(flush)
}
