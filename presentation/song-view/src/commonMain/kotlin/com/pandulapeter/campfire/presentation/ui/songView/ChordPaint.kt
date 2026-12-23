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

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.theme.LocalSecondAccentColor

/**
 * What the chords of a lyric line are drawn with: the theme's [chordColor] or the colours the song writes ([written]), the
 * colour of the annotations in their row, the light behind the chord a backing plays ([litColor]), and whether each stands
 * on a background of its colour ([LocalChordBackgrounds]).
 */
internal class ChordPaint(
    val chordColor: Color,
    private val annotationColor: Color,
    val litColor: Color,
    private val written: Map<Int, Color>,
    val hasBackgrounds: Boolean,
) {
    /** The colour of [chord]'s name, or of the background it stands on. */
    fun colorOf(chord: ChordProLine.Lyrics.Chord) = if (chord.isAnnotation) annotationColor else chord.color?.let(written::get) ?: chordColor
}

/** The [ChordPaint] of [line] under the theme. */
@Composable
internal fun rememberChordPaint(line: ChordProLine.Lyrics): ChordPaint {
    val chordColor = LocalSecondAccentColor.current
    val annotationColor = MaterialTheme.colorScheme.onSurfaceVariant
    val litColor = MaterialTheme.colorScheme.secondaryContainer
    val background = MaterialTheme.colorScheme.surface
    val hasBackgrounds = LocalChordBackgrounds.current
    // A song's own `{chordcolour}` stands in for the accent, as far from the theme's background as it takes to read on it.
    val written = remember(line.chords, background) {
        line.chords.mapNotNull { it.color }.distinct().associateWith { writtenColorOn(background, it) }
    }
    return remember(chordColor, annotationColor, litColor, written, hasBackgrounds) {
        ChordPaint(chordColor = chordColor, annotationColor = annotationColor, litColor = litColor, written = written, hasBackgrounds = hasBackgrounds)
    }
}
