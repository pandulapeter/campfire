/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.controls.key

import androidx.compose.runtime.Immutable

/**
 * What a key chip ([KeyChipContent]) says, song details' in the app bar or the value of the editor's stepper: the key the
 * chords are in ([key], a song's semitones where it names no key, null where there is neither) and the capo where it is
 * not zero, which is always on screen. [transposition] is the semitones the song is moved by ("+2") beside a named key, so
 * that a moved song says so without the sheet; null where it is not moved, or where [key] already is the semitones
 * ([isSemitones], an [UNKNOWN_KEY] too). They move what sounds, so they follow the key that sounds: the chip's own where
 * it names it ([transpositionOnChip]), else the subtitle's ([transpositionInSubtitle]). [opensSheet] where the chip opens
 * one: song details' Playing sheet, never in read only mode, whose sheet would write overrides, and the editor's Song
 * defaults. [namesShapes] where [key] is the shapes fingered above a capo rather than the key that sounds, which song
 * details' subtitle then names beside it: the chip names it as the shapes ("Em shapes") rather than as the key, so that
 * the bar never names two keys for one song.
 */
@Immutable
data class KeyChipText(
    val key: String?,
    val capo: Int?,
    val opensSheet: Boolean,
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
            opensSheet && capo == null -> KeyChipLine.LABEL_ALONE
            else -> KeyChipLine.NONE
        }
}

/** What a key chip names a key as that neither the song says nor its chords tell, in every language. */
const val UNKNOWN_KEY = "?"
