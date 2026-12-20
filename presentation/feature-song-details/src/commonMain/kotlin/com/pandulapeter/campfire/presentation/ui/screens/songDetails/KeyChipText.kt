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

import androidx.compose.runtime.Immutable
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
 * What the app bar's key chip ([KeyChip]) says: the key the page's chords are in ([key], as the transposition stepper
 * named it, its semitones where the song names no key, null where there is neither) and the capo the song is played at
 * where it is not zero, which is always on screen. [transposition] is the semitones the song is moved by ("+2") beside a
 * named key, so that a moved song says so without the sheet; null where it is not moved, or where [key] already is the
 * semitones ([isSemitones]). They move what sounds, so they follow the key that sounds: the chip's own where it names it
 * ([transpositionOnChip]), else the subtitle's ([transpositionInSubtitle]). [opensPlaying] where the chip opens the Playing sheet, never in read only mode, whose sheet would write
 * overrides. [namesShapes] where [key] is the shapes fingered above a capo rather than the key that sounds, which the
 * title's subtitle then names beside it: the chip names it as the shapes ("Em shapes") rather than as the key, so that the bar never names
 * two keys for one song.
 */
@Immutable
internal data class KeyChipText(
    val key: String?,
    val capo: Int?,
    val opensPlaying: Boolean,
    val transposition: String? = null,
    val namesShapes: Boolean = false,
    val isSemitones: Boolean = false,
) {
    /** [transposition] beside the chip's key, which names what sounds. */
    val transpositionOnChip get() = transposition.takeUnless { namesShapes }

    /** [transposition] beside the subtitle's key, where the chip names the shapes and the subtitle what sounds. */
    val transpositionInSubtitle get() = transposition.takeIf { namesShapes }

    /**
     * What the chip's first line is: the words naming [key] (the shapes' where [namesShapes]) around it; the label alone where
     * the chip opens the sheet for a song with neither a key nor a capo, so that it still names what it opens, never the
     * label twice; else none, the capo alone (a lone "Key" over it named nothing).
     */
    val keyLine
        get() = when {
            key != null && isSemitones -> KeyChipLine.LABELLED_SEMITONES
            key != null -> KeyChipLine.LABELLED_KEY
            opensPlaying && capo == null -> KeyChipLine.LABEL_ALONE
            else -> KeyChipLine.NONE
        }
}

/** What the key chip names a key as that neither the song says nor its chords tell, in every language. */
private const val UNKNOWN_KEY = "?"

/**
 * The key chip of [song] played as [playback] says, for a reader with [preferences] spelling chords as [spelling]; none
 * with the chords off ([shouldShowChords]). Outside read only mode it names what the Playing sheet's transposition stepper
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
    isReadOnly: Boolean,
): KeyChipText? {
    if (!shouldShowChords) return null
    val capo = playback.capo.fret.takeIf { it != 0 && playback.isCapoShownFor(preferences) }
    if (isReadOnly) {
        val shapesKey = songRenderer.shapeNamesOf(song = song, playback = playback, preferences = preferences, spelling = spelling, inferredKey = inferredKey)?.shapesKey
        val key = (shapesKey ?: songRenderer.renderKey(song = song, transposition = playback.soundingTransposition, spelling = spelling, inferredKey = inferredKey))
            ?.takeIf { it.isNotBlank() }
        return if (key == null && capo == null) null else KeyChipText(key = key, capo = capo, opensPlaying = false, namesShapes = key != null && shapesKey != null)
    }
    if (!song.hasChords) return KeyChipText(key = null, capo = capo, opensPlaying = true)
    val key = songRenderer.renderKey(song = song, transposition = playback.namingTransposition(preferences), spelling = spelling, inferredKey = inferredKey)
    val transposition = playback.transposition
    val isSemitones = key.isNullOrBlank()
    return KeyChipText(
        // "Key 0" would read as a key: where nothing is transposed, a song whose key is not known says just that.
        key = if (isSemitones && transposition == 0) UNKNOWN_KEY else transpositionValue(transposition, key),
        capo = capo,
        opensPlaying = true,
        transposition = transposition.takeIf { it != 0 && !isSemitones }?.let { transpositionLabel(it, null) },
        namesShapes = capo != null && !isSemitones && playback.nameCapoFor(preferences) != 0,
        isSemitones = isSemitones,
    )
}
