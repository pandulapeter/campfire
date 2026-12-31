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

import com.pandulapeter.campfire.data.model.song.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * What the screens read over the stores and the library while Save to song moves a song's file and its overrides
 * ([PlayingOverrides.saveIntoSong]), so that no frame plays the song moved twice or not at all. The file's text reaches
 * the screens on the frame it is written; the stores and the library's listing follow on their own time, and until each
 * does, this says what it is about to.
 */
internal class SaveHolds {

    /** The transpositions held on screen, by place, while a save changes them in the stores. */
    private val _pins = MutableStateFlow<Map<SongPlace, Pin>>(emptyMap())
    val pins: StateFlow<Map<SongPlace, Pin>> = _pins

    /** The songs as their files were just written to say, by file name, until the library lists them so. */
    private val _writtenSongs = MutableStateFlow<Map<String, WrittenSong>>(emptyMap())
    val writtenSongs: StateFlow<Map<String, WrittenSong>> = _writtenSongs

    /**
     * Holds the transposition of every one of [places] at what the stores hold, [stored], until [settle] says what they
     * will hold: one already held stays where it is, its store being moved back after a file that was not written. The
     * screens may still have an older one, [listed], which is no change to follow.
     */
    fun pin(places: Set<SongPlace>, stored: SongOverrides<Int>, listed: SongOverrides<Int>) = _pins.update { pins ->
        pins + places.associateWith { place ->
            val now = wrapTransposition(stored[place] ?: 0)
            Pin(pins[place]?.takeUnless { it.isSettling }?.value ?: now, isSettling = false, expected = setOf(now, wrapTransposition(listed[place] ?: 0)))
        }
    }

    /** [change] applied to the transposition held at [place], where one is; a step taken while a save holds it. */
    fun change(place: SongPlace, change: (Int) -> Int) = _pins.update { pins ->
        pins[place]?.let { pin -> pins + (place to pin.copy(value = wrapTransposition(change(pin.value)))) } ?: pins
    }

    /**
     * Moves the transposition held at each of [places] by [semitones] and lets it go once the store holds the same, or
     * anything but what it held when pinned and what the save wrote there: a sync run's change landing meanwhile is
     * followed rather than held over for the session.
     */
    fun settle(places: Set<SongPlace>, semitones: Int) = _pins.update { pins ->
        pins + places.mapNotNull { place ->
            pins[place]?.let { pin ->
                place to Pin(wrapTransposition(pin.value + semitones), isSettling = true, expected = pin.expected + pin.expected.map { wrapTransposition(it + semitones) })
            }
        }
    }

    /** Lets go of the transpositions held at [places] at once, for a store that will never hold them. */
    fun drop(places: Set<SongPlace>) = _pins.update { it - places }

    /** Reads [song] as its file was just written to say, until the library lists it so. */
    fun hold(song: WrittenSong) = _writtenSongs.update { it + (song.fileName to song) }

    /**
     * Lets go of what the stores and the library have caught up with: a transposition once its store holds it, a written
     * song once the library lists its values or its file has changed again, after which the library is the one to follow.
     */
    fun start(scope: CoroutineScope, stored: StateFlow<SongOverrides<Int>>, songTexts: StateFlow<Map<String, String>>, songsByFileName: StateFlow<Map<String, Song>>) {
        scope.launch {
            combine(stored, _pins) { stored, pins ->
                pins.filter { (place, pin) -> pin.isSettling && wrapTransposition(stored[place] ?: 0).let { it == pin.value || it !in pin.expected } }.keys
            }.collect { settled -> if (settled.isNotEmpty()) _pins.update { pins -> pins - settled.filter { pins[it]?.isSettling == true }.toSet() } }
        }
        scope.launch {
            combine(_writtenSongs, songTexts, songsByFileName) { written, texts, songs ->
                written.values.filter { songs[it.fileName]?.let(it::isListedIn) == true || texts[it.fileName] != it.text }.map { it.fileName }
            }.collect { settled -> if (settled.isNotEmpty()) _writtenSongs.update { it - settled.toSet() } }
        }
    }

    /** [transpositions] with [pins], the ones held here, over them. */
    fun over(transpositions: SongOverrides<Int>, pins: Map<SongPlace, Pin>) = pins.entries.fold(transpositions) { overrides, (place, pin) ->
        overrides.with(place, pin.value.takeIf { it != 0 })
    }

    /**
     * A transposition held on screen.
     *
     * @param isSettling Whether the save has said what the store is going to hold, after which it is let go of once it does.
     * @param expected What the store may hold while the save is under way: what it held, as the screens had it too, and what the save writes.
     */
    data class Pin(
        val value: Int,
        val isSettling: Boolean,
        val expected: Set<Int>,
    )
}

/**
 * What a song's file says it is played with, as one reader reads it, right after Save to song wrote [text] into it: what
 * the library will list once it reads the file again (`Song.playedAs`), which the screens read in the meantime; and a song
 * read for a player of another instrument than the reader's, whom the PDF is for.
 */
data class WrittenSong(
    val fileName: String,
    val text: String,
    val key: String?,
    val transpose: Int,
    val tempo: Int?,
    val capo: Int?,
    val capoChartKey: String?,
) {

    /** [song] as this says it is played. */
    fun applyTo(song: Song) = song.copy(key = key, transpose = transpose, tempo = tempo, capo = capo, capoChartKey = capoChartKey)

    /** Whether [song], as the library lists it, already says what this does. */
    fun isListedIn(song: Song) = song.key == key && song.transpose == transpose && song.tempo == tempo && song.capo == capo && song.capoChartKey == capoChartKey
}
