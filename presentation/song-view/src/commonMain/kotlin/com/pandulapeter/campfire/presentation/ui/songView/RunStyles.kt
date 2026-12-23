/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection
import com.pandulapeter.campfire.presentation.ui.theme.LocalMonospaceFontFamily

/**
 * The styles a run of tablature or a grid is drawn in: the lyrics' and the chords' own, which engraved tablature is set
 * in, and the same in the monospaced face, for what only lines up character by character (preformatted text, grids), and
 * whether its chords stand on backgrounds ([LocalChordBackgrounds]).
 */
internal data class RunStyles(
    val text: TextStyle,
    val chord: TextStyle,
    val monospaceText: TextStyle,
    val monospaceChord: TextStyle,
    val hasChordBackgrounds: Boolean = false,
)

/** The [RunStyles] of a section whose lyrics are set in [lyricsStyle] and its chords in [chordStyle]. */
@Composable
internal fun rememberRunStyles(lyricsStyle: TextStyle, chordStyle: TextStyle): RunStyles {
    val monospaceFontFamily = LocalMonospaceFontFamily.current
    val hasChordBackgrounds = LocalChordBackgrounds.current
    return remember(lyricsStyle, chordStyle, monospaceFontFamily, hasChordBackgrounds) {
        RunStyles(
            text = lyricsStyle.copy(textDirection = TextDirection.Ltr),
            chord = chordStyle,
            monospaceText = lyricsStyle.copy(fontFamily = monospaceFontFamily, textDirection = TextDirection.Ltr),
            monospaceChord = chordStyle.copy(fontFamily = monospaceFontFamily),
            hasChordBackgrounds = hasChordBackgrounds,
        )
    }
}
