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

import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.state.songText.SongTextStore

/**
 * The grooves of a song's sections picked on song details, each written into the song's file at once
 * ([SongBackingText.withSectionGroove]): over the text the file holds, under the song write lock, as every song write is
 * (`SongTextStore.editSongText`). The song's screen then draws the new text, and a backing playing it hears it from the
 * next beat.
 */
class SongSectionGrooves(
    private val messageSink: MessageSink,
    private val songTextStore: SongTextStore,
) {

    /** Gives the section of the grid [environment] of the song [fileName] [choice]'s groove, or the song's where that is null. */
    fun pick(fileName: String, environment: Int, choice: GrooveChoice?, tab: GroovePickerTab?) {
        println(if (choice == null) "Song section's groove cleared" else "Song section's groove picked: ${tab?.name?.lowercase()}")
        messageSink.launchLibraryChange("pick a song section's groove") {
            songTextStore.editSongText(fileName) { text -> SongBackingText.withSectionGroove(text, environment, choice) }
        }
    }
}
