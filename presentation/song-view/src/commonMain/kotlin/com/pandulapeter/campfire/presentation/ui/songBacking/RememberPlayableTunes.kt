/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songBacking

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import com.pandulapeter.campfire.abc.api.AbcPerformance
import com.pandulapeter.campfire.abc.api.AbcRenderer
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.grid.ChordProTunes
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.chordpro.grid.WrittenTune
import com.pandulapeter.campfire.presentation.ui.backing.playableTuneOf
import com.pandulapeter.campfire.presentation.ui.notation.LocalAbcRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The ABC tunes of a song as its backing plays them ([tunes], by `PlayableTune.environment`), and whether they are
 * still to be heard ([isPending]): a page then holds the place of what they bring (`LocalTunesPending`).
 */
@Immutable
data class SongTunes(val tunes: Map<Int, PlayableTune>, val isPending: Boolean)

/**
 * The ABC tunes of the song [text] as its backing plays them: each performed by the app's renderer at its key change
 * (`WrittenTune.transpose`), the backing moving it to the song's pitch. None, and pending, until they are heard, as a
 * tune's drawing arrives; none for a tune the backing cannot play (no meter, refused), which then plays nothing; the
 * page's plays and its backing are both handed this one map. A text heard before has its tunes from the first
 * composition, so a song opened again is built once, with its tunes' play buttons. None is performed where the song's
 * backing is not [isPlayed] at all (the Backing tracks switch off).
 */
@Composable
fun rememberPlayableTunes(text: String, isPlayed: Boolean = true): SongTunes {
    val renderer = LocalAbcRenderer.current
    val performer = renderer?.takeIf { isPlayed && text.contains(ABC, ignoreCase = true) }
    val initial = (if (performer != null) PlayableTunes.heardIn(text) else emptyMap())?.let { SongTunes(it, isPending = false) } ?: SongTunes(emptyMap(), isPending = true)
    val tunes by produceState(initialValue = initial, text, renderer, isPlayed) {
        // The tunes of the text before stay until these are heard, so a tune being edited keeps playing; a text with none
        // left has none at once, or its page would go on naming tunes it no longer holds.
        value = SongTunes(performer?.let { PlayableTunes.of(text, it) } ?: emptyMap(), isPending = false)
    }
    return tunes
}

/**
 * The tunes heard so far, the app's, by their text and key change, so that a song played again, or another page of the
 * same song, performs none again, and the last songs' own by their whole text ([heardIn]). In the order last used, as
 * `NotationCache` keeps its renderings; a tune the backing cannot play is kept too, as null. Read and written on the
 * main thread alone, as compositions and their effects are.
 */
private object PlayableTunes {
    private val heard = LinkedHashMap<WrittenTune, PlayableTune?>()
    private val songs = LinkedHashMap<String, Map<Int, PlayableTune>>()

    /** The tunes of the song [text] as [of] last heard them, null where it has not been heard. */
    fun heardIn(text: String): Map<Int, PlayableTune>? = songs[text]

    /** The tunes of the song [text] by their environment, each performed by [renderer] unless heard before. */
    suspend fun of(text: String, renderer: AbcRenderer): Map<Int, PlayableTune> {
        val written = withContext(Dispatchers.Default) { ChordProTunes.tunesOf(ChordProParser.parse(text)) }
        val tunes = written.withIndex().mapNotNull { (environment, tune) -> of(tune, renderer)?.copy(environment = environment) }.associateBy { it.environment }
        songs.remove(text)
        songs[text] = tunes
        while (songs.size > MAX_SONGS) songs.remove(songs.keys.first())
        return tunes
    }

    private suspend fun of(tune: WrittenTune, renderer: AbcRenderer): PlayableTune? {
        if (tune in heard) return heard.remove(tune).also { heard[tune] = it }
        val playable = when (val performance = renderer.perform(tune.text, tune.transpose)) {
            is AbcPerformance.Tunes -> playableTuneOf(environment = 0, tunes = performance.tunes).also { playable ->
                if (playable == null) {
                    println("Tune left out of the backing: no meter to play it in")
                } else {
                    println("Tune heard for the backing: ${playable.bars.size} bars, ${playable.notes.size} notes")
                }
            }
            is AbcPerformance.Failed -> null.also { println("Tune left out of the backing: ${performance.message}") }
        }
        heard[tune] = playable
        while (heard.size > MAX_TUNES) heard.remove(heard.keys.first())
        return playable
    }
}

private const val ABC = "abc"
private const val MAX_TUNES = 32

/** The songs whose tunes are kept by their text: a setlist's page and its neighbours, plus a few opened again, as the models kept. */
private const val MAX_SONGS = 8
