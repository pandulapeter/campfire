/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.rendering

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.scales.ScaleGroup
import com.pandulapeter.campfire.chordpro.scales.SongScaleSuggestions
import com.pandulapeter.campfire.data.model.preferences.UserPreferences

/**
 * The key of the home [SongScaleSuggestions] finds among [groups] (`ScaleGroup.isHome`), in the standard notation and in
 * the frame of the chords it was found in: its root, minor (`Am`) where the home scale has a minor third and no major
 * one (natural minor, Dorian, Phrygian, a riff's minor pentatonic), major otherwise (major, Lydian, Mixolydian, Phrygian
 * dominant, and a dominant blues, whose minor pentatonic is played over major chords: it is told from a riff by the major
 * pentatonic suggested beside it, and a blues over A7 is in A). Null for a song with no home, in several keys or in none the engine could tell.
 *
 * It is the engine's rather than the file's `{key}` because the engine has already read the key in force against the
 * chords, a capo chart's included (`{key: G}{capo: 5}` over D shapes is D, sounding G), so it is the key of the chords
 * on the page, and the one the Scales section names.
 */
fun homeKeyOf(groups: List<ScaleGroup>): String? {
    val home = groups.firstOrNull { it.isHome } ?: return null
    val first = home.scales.firstOrNull() ?: return home.rootName
    val isBlues = first.id == MINOR_PENTATONIC_ID && home.scales.any { it.id == MAJOR_PENTATONIC_ID }
    val isMinor = MINOR_THIRD in first.intervals && MAJOR_THIRD !in first.intervals && !isBlues
    return if (isMinor) home.rootName + "m" else home.rootName
}

/** The key [song]'s file names, null where it names none. */
fun writtenKeyOf(song: ChordProSong) = song.metadata.key?.takeIf { it.isNotBlank() }

/**
 * The key [song], in the standard notation with its own `{transpose}` applied, is played in where its file names none:
 * its home ([homeKeyOf]), worked out off the main thread as its text is read (see `InferredSongKeys`), for the app bar to
 * name. Null for a song whose file names a key, which is named by that, and for a songbook (over
 * [MAX_CUT_SECTION_COUNT] sections), which is no song in one key.
 */
fun inferredKeyOf(song: ChordProSong): String? {
    if (writtenKeyOf(song) != null) return null
    if (song.blocks.count { it is ChordProBlock.Section } > MAX_CUT_SECTION_COUNT) return null
    return homeKeyOf(SongScaleSuggestions.of(song))
}

/** [inferredKeyOf] the song file [text], read as the screen and the PDF both read it, so that they infer one way. */
fun SongRenderer.inferredKeyOfText(text: String) = inferredKeyOf(transposedSong(text = text, transposition = 0, spelling = UserPreferences.ChordSpelling.Default))

/**
 * The key the song file [text], naming none, would name in its `{key}`: [inferredKeyOfText] moved back by the file's own
 * opening `{transpose}`, which that key was found after. A `{key}` names the key of the chords as written, and so does
 * this: the capo moves nothing here, so over a `{capo}` it is the shapes' key, as a typed one is, and song details moves
 * either by the capo to name what sounds.
 */
fun SongRenderer.writtenKeyOfText(text: String) = inferredKeyOfText(text)?.let { key ->
    movedKey(inferredKey = key, transposition = -ChordProParser.parseMetadata(text).transpose, spelling = UserPreferences.ChordSpelling.Default)
}

private const val MINOR_PENTATONIC_ID = "minor_pentatonic"
private const val MAJOR_PENTATONIC_ID = "major_pentatonic"
private const val MINOR_THIRD = 3
private const val MAJOR_THIRD = 4
