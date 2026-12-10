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
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.state.songText.SongTextStore

/**
 * The grooves of a song's sections picked on song details, each written into the song's file at once
 * ([SongBackingText.withSectionGroove]), and those edited in its groove sheet, written as it closes ([writeEdited]):
 * over the text the file holds, under the song write lock, as every song write is (`SongTextStore.editSongText`). The
 * song's screen then draws the new text, and a backing playing it hears it from the next beat.
 */
class SongSectionGrooves(
    private val messageSink: MessageSink,
    private val songTextStore: SongTextStore,
) {

    /**
     * Gives the grids [environments] of the song [fileName] (a section's grid, or every lone row of a section) [choice]'s
     * groove, or the song's where that is null, in one write.
     */
    fun pick(fileName: String, environments: List<Int>, choice: GrooveChoice?, tab: GroovePickerTab?) {
        val grids = "${environments.size} grid${if (environments.size == 1) "" else "s"}"
        println(if (choice == null) "Song section's groove cleared: $grids" else "Song section's groove picked: ${tab?.name?.lowercase()}, $grids")
        messageSink.launchLibraryChange("pick a song section's groove") {
            songTextStore.editSongText(fileName) { text ->
                environments.fold(text) { written, environment -> SongBackingText.withSectionGroove(written, environment, choice) }
            }
        }
    }

    /**
     * Gives the lyric section of the song [fileName] sung over a grid by its directive [sung] (its ordinal) [choice]'s
     * groove, or its grid's where that is null, written into the directive.
     */
    fun pickSung(fileName: String, sung: Int, choice: GrooveChoice?, tab: GroovePickerTab?) {
        println(if (choice == null) "Sung section's groove cleared" else "Sung section's groove picked: ${tab?.name?.lowercase()}")
        messageSink.launchLibraryChange("pick a sung section's groove") {
            songTextStore.editSongText(fileName) { text -> SongBackingText.withSungGroove(text, sung, choice) }
        }
    }

    /**
     * Writes the grooves the groove sheet edited into the song [fileName] as it closes ([songGrooveWriteOf]): nothing
     * where they did not change, and nothing, said in a message, where the file no longer holds [fileText], the text the
     * sheet opened on, so that a change sync or another write made meanwhile is never written over.
     */
    fun writeEdited(fileName: String, fileText: String, openedText: String, draft: String, builtIns: List<Pair<String, BackingStyle>>) {
        if (songGrooveWriteOf(fileText, openedText, draft, file = fileText, builtIns) == SongGrooveWrite.Unchanged) {
            println("Song groove sheet closed: unchanged")
            return
        }
        messageSink.launchLibraryChange("write a song's edited grooves") {
            var isFileChanged = false
            songTextStore.editSongText(fileName) { file ->
                val write = songGrooveWriteOf(fileText, openedText, draft, file, builtIns)
                isFileChanged = write == SongGrooveWrite.FileChanged
                (write as? SongGrooveWrite.Write)?.text ?: file
            }
            if (isFileChanged) {
                println("Song groove sheet closed: not written, the file changed meanwhile")
                messageSink.sendMessage(Message.SongGrooveNotWritten)
            } else {
                println("Song groove sheet closed: written")
            }
        }
    }
}
