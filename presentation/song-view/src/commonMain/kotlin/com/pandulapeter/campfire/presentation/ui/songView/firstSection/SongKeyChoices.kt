/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView.firstSection

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.scales.SongKeys
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.chart.rootIndexIn
import com.pandulapeter.campfire.presentation.ui.chords.libraryKeys
import com.pandulapeter.campfire.presentation.ui.playing.PlayingOverrides
import com.pandulapeter.campfire.presentation.ui.playing.SEMITONES_PER_OCTAVE
import com.pandulapeter.campfire.presentation.ui.playing.SongPlayback
import com.pandulapeter.campfire.presentation.ui.playing.pickKey
import com.pandulapeter.campfire.presentation.ui.playing.pitchCapo
import com.pandulapeter.campfire.presentation.ui.playing.soundingTransposition
import com.pandulapeter.campfire.presentation.ui.playing.wrapTransposition
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import kotlinx.coroutines.flow.StateFlow

/** A [key] a song can be heard in, in the reader's notation, and the [transposition] that takes it there. */
@Immutable
data class SongKeyChoice(val key: String, val transposition: Int)

/**
 * The twelve keys [song] can be heard in, from C, so that a key stands in the same place for every song. They are the
 * keys that sound, the [pitchCapo] counted in, whichever way the reader has the chords named: a singer asks for a key by
 * its pitch, and picking a capoed song's shapes instead would have the band play it that many semitones too high. Each
 * transposition is the nearest way there, as the stepper's own range is. Empty where the song is in no key anybody knows, or
 * where what its file writes for one is not moved as a key is (`G/Em`, `F#/Gb`, `Drop D`, `Capo 2`), so that the names would lie.
 *
 * @param inferredKey The key the song's chords were found in, for a file that names none.
 */
internal fun songKeyChoicesOf(
    songRenderer: SongRenderer,
    song: Song,
    pitchCapo: Int,
    spelling: UserPreferences.ChordSpelling,
    inferredKey: String?,
): List<SongKeyChoice> {
    // As renderKey names it: an inferred key was found after the file's own {transpose}, a written one stands before it.
    val writtenKey = song.chordsKey
    val key = writtenKey ?: inferredKey?.takeIf { song.key.isNullOrBlank() } ?: return emptyList()
    val keyName = SongKeys.nameOf(key)
    // Two names of a key are moved as a chord over a bass note is, both to one name (`C/C`).
    if ('/' in keyName || !ChordProTransposer.isMovableKey(keyName)) return emptyList()
    val name = SongKeys.standardNameOf(key).replace('♯', '#').replace('♭', 'b')
    val root = rootIndexIn(libraryKeys(UserPreferences.Accidentals.ORIGINAL), name) ?: return emptyList()
    val soundingRoot = root + (if (writtenKey == null) 0 else song.transpose) + pitchCapo
    return (0 until SEMITONES_PER_OCTAVE).mapNotNull { target ->
        val transposition = wrapTransposition(target - soundingRoot)
        songRenderer.renderKey(
            song = song,
            transposition = soundingTransposition(transposition, pitchCapo),
            spelling = spelling,
            inferredKey = inferredKey,
        )?.let { SongKeyChoice(key = it, transposition = transposition) }
    }.takeIf { choices -> choices.distinctBy { it.key }.size == SEMITONES_PER_OCTAVE }.orEmpty()
}

/**
 * Plays [song] in the key at [index] of the choices, its transposition counted from the file as it is when the write runs
 * ([PlayingOverrides.pickKey]).
 *
 * @param inferredKeys The keys the songs' chords were found in, by file name, read then too.
 */
fun PlayingOverrides.pickKeyChoice(
    songRenderer: SongRenderer,
    song: Song,
    setlistFileName: String?,
    index: Int,
    spelling: UserPreferences.ChordSpelling,
    inferredKeys: StateFlow<Map<String, String>>,
) = pickKey(songFileName = song.fileName, setlistFileName = setlistFileName) { read, playback ->
    songKeyChoicesOf(
        songRenderer = songRenderer,
        song = read,
        pitchCapo = playback.pitchCapo,
        spelling = spelling,
        inferredKey = inferredKeys.value.let { it[read.fileName] ?: it[song.fileName] },
    ).getOrNull(index)?.transposition
}

/** [songKeyChoicesOf] as [song] is played by [playback], kept while nothing they are worked out from changes. */
@Composable
fun rememberSongKeyChoices(
    songRenderer: SongRenderer,
    song: Song,
    playback: SongPlayback,
    spelling: UserPreferences.ChordSpelling,
    inferredKey: String?,
): List<SongKeyChoice> {
    val pitchCapo = playback.pitchCapo
    return remember(songRenderer, song, pitchCapo, spelling, inferredKey) {
        songKeyChoicesOf(songRenderer = songRenderer, song = song, pitchCapo = pitchCapo, spelling = spelling, inferredKey = inferredKey)
    }
}
