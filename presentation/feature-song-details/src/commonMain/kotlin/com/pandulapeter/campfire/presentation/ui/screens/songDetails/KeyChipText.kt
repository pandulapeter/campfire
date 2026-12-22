/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import com.pandulapeter.campfire.presentation.ui.components.controls.key.KeyChipText
import com.pandulapeter.campfire.presentation.ui.components.controls.key.UNKNOWN_KEY
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.playing.SongPlayback
import com.pandulapeter.campfire.presentation.ui.playing.isCapoShownFor
import com.pandulapeter.campfire.presentation.ui.playing.nameCapoFor
import com.pandulapeter.campfire.presentation.ui.playing.namingTransposition
import com.pandulapeter.campfire.presentation.ui.playing.shapeNamesOf
import com.pandulapeter.campfire.presentation.ui.playing.soundingTransposition
import com.pandulapeter.campfire.presentation.ui.playing.transpositionLabel
import com.pandulapeter.campfire.presentation.ui.playing.transpositionValue
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer

/**
 * The key chip of [song] played as [playback] says, for a reader with [preferences] spelling chords as [spelling]; none
 * with the chords off ([shouldShowChords]) but in a setlist ([isKeyShown]), where it is the key that sounds alone, with no
 * capo, which a singer has no use for. Outside read only mode it names what the Playing sheet's transposition stepper
 * does (`rememberSongPlayingControls`): the key the page's chords are named in, its semitones where the song names no
 * key, and a song with nothing to transpose only its capo. In read only mode ([isReadOnly]), whose chip opens nothing, it
 * reads the song as the page shows it: the shapes' key where the chords are named by them, else the key that sounds, and
 * none where there is no key and no capo to say.
 *
 * Worked out from the song, its playback, and the reader's preferences, all known before anything is laid out, never
 * from the song's page: the page hands up what it has only once it is composed, after the bar's first frame (and for a
 * song not read before, only once its text is), and a chip waiting for it would come in after the screen. The subtitle
 * reads the same value ([subtitleKeyOf]), so the two never disagree on which key the chip names.
 *
 * @param inferredKey The key the song's chords were found in (`InferredSongKeys`), for a file that names none.
 */
internal fun keyChipTextOf(
    song: Song,
    playback: SongPlayback,
    preferences: UserPreferences?,
    songRenderer: SongRenderer,
    spelling: UserPreferences.ChordSpelling,
    inferredKey: String?,
    shouldShowChords: Boolean,
    isKeyShown: Boolean,
    isReadOnly: Boolean,
): KeyChipText? {
    if (!isKeyShown || !shouldShowChords && !song.isTransposable) return null
    val capo = playback.capo.fret.takeIf { shouldShowChords && it != 0 && playback.isCapoShownFor(preferences) }
    if (isReadOnly) {
        val shapesKey = if (shouldShowChords) songRenderer.shapeNamesOf(song = song, playback = playback, preferences = preferences, spelling = spelling, inferredKey = inferredKey)?.shapesKey else null
        val key = (shapesKey ?: songRenderer.renderKey(song = song, transposition = playback.soundingTransposition, spelling = spelling, inferredKey = inferredKey))
            ?.takeIf { it.isNotBlank() }
        return if (key == null && capo == null) null else KeyChipText(key = key, capo = capo, opensSheet = false, namesShapes = key != null && shapesKey != null)
    }
    if (!song.isTransposable) return KeyChipText(key = null, capo = capo, opensSheet = true)
    val key = songRenderer.renderKey(song = song, transposition = if (shouldShowChords) playback.namingTransposition(preferences) else playback.soundingTransposition, spelling = spelling, inferredKey = inferredKey)
    val transposition = playback.transposition
    val isSemitones = key.isNullOrBlank()
    return KeyChipText(
        // "Key 0" would read as a key: where nothing is transposed, a song whose key is not known says just that.
        key = if (isSemitones && transposition == 0) UNKNOWN_KEY else transpositionValue(transposition, key),
        capo = capo,
        opensSheet = true,
        transposition = transposition.takeIf { it != 0 && !isSemitones }?.let { transpositionLabel(it, null) },
        namesShapes = capo != null && !isSemitones && playback.nameCapoFor(preferences) != 0,
        isSemitones = isSemitones,
    )
}

/**
 * Whether a song's key is shown and can be set: with the chords on, and without them in a setlist too, whose songs a
 * singer reading the lyrics alone still agrees a key for.
 */
internal fun isKeyShown(shouldShowChords: Boolean, setlistFileName: String?) = shouldShowChords || setlistFileName != null
