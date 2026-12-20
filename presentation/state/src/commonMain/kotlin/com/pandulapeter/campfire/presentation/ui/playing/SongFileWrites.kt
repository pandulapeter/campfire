/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.playing

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.ChordProTempo
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.state.songText.SongTextStore

/**
 * Writes [edit] into the song file [fileName] ([SongTextStore.editSongText]) and answers whether the text on the screens
 * now holds it, which is what [PlayingOverrides.saveIntoSong] needs before it takes an override back: false where the
 * write failed (said already), the file is gone, or the edit changed nothing, which has nothing to take back for.
 */
suspend fun SongTextStore.writesInto(fileName: String, edit: (String) -> String): Boolean {
    var edited: String? = null
    editSongText(fileName) { text -> edit(text).also { edited = it.takeIf { result -> result != text } } }
    return edited != null && songTexts.value[fileName] == edited
}

/**
 * [text], the file of [song], with [this] written into it for the player of the instrument named by [selectors], or null
 * where that would not be true. Read back as that player and as nobody in particular, the written text has to say the
 * capo and the tempo the screen played, the other readers' values left alone unless they read the same line: a file
 * this writer cannot say them in (`ChordProMetadataFields.set`) is never half written. Null too where nothing changes,
 * and where [text] does not say what [song], which the screen played from, says: the file changed underneath it.
 */
fun SongAsPlayed.writtenInto(text: String, song: Song, selectors: List<String>): String? {
    val before = PlayedValues.of(text, selectors)
    if (before != PlayedValues(capo = song.capo ?: 0, tempo = song.tempo)) return null
    val written = applyTo(text, selectors).takeIf { it != text } ?: return null
    val target = PlayedValues(capo = capo ?: before.capo, tempo = tempo ?: before.tempo)
    val everyone = PlayedValues.of(text, null)
    val everyoneAfter = PlayedValues.of(written, null)
    val isOthersKept = (everyoneAfter.capo == everyone.capo || everyoneAfter.capo == target.capo) &&
        (everyoneAfter.tempo == everyone.tempo || everyoneAfter.tempo == target.tempo)
    return written.takeIf { PlayedValues.of(it, selectors) == target && isOthersKept }
}

/** The capo (0 for none) and the tempo a reader takes from a song's text, as the library reads them into `Song`. */
private data class PlayedValues(
    val capo: Int,
    val tempo: Int?,
) {
    companion object {
        fun of(text: String, selectors: List<String>?) = ChordProParser.parseMetadata(text.readBy(selectors)).let { metadata ->
            PlayedValues(capo = metadata.capo ?: 0, tempo = ChordProTempo.parse(metadata.tempo))
        }
    }
}
