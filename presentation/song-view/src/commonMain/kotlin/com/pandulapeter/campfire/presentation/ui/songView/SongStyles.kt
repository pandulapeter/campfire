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

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import com.pandulapeter.campfire.presentation.ui.components.scaled

/**
 * The styles [SongLyrics] draws a song's text in: the interface's own sentences in the song ([sentence], a change of
 * tempo, taking their direction from their text), its lyrics, its headers, its chords, and the annotations in their row.
 */
internal data class SongStyles(
    val sentence: TextStyle,
    val lyrics: TextStyle,
    val header: TextStyle,
    val chord: TextStyle,
    val annotation: TextStyle,
)

/** The [SongStyles] of a song laid out in [songLayoutDirection], at [fontScale] and [lineSpacing], its lyrics bold as [LocalBoldLyrics] says. */
@Composable
internal fun rememberSongStyles(fontScale: Float, lineSpacing: Float, songLayoutDirection: LayoutDirection): SongStyles {
    // The styles the lines are measured with carry no color, which is given where the text is drawn instead: every
    // line of the song is measured again whenever a key of its measurement changes, and the color scheme changes on
    // every frame of a theme cross-fade while the size of the text does not.
    // Every lyric line is a paragraph in the song's one direction rather than its own content's or the app's, so that in
    // a Hebrew or Arabic song a line opening with a Latin word, or holding only chords, still starts at the right edge
    // with the chords above it hanging leftwards, as the lines around it do. The interface's own sentences in the song
    // (a change of tempo) take their direction from their text instead. Chord
    // names, and the annotations in their row, are music, read from the left whatever the song or the app.
    // Remembered, so that every comparison of them below and in the sections is one of identity (TextStyle.equals checks
    // that first) rather than a deep one on every composition.
    val localTextStyle = LocalTextStyle.current
    val typography = MaterialTheme.typography
    val sentenceStyle = remember(localTextStyle, typography, fontScale, lineSpacing) { sentenceStyleOf(localTextStyle.merge(typography.bodyLarge), fontScale, lineSpacing) }
    val isBold = LocalBoldLyrics.current
    val lyricsStyle = remember(sentenceStyle, songLayoutDirection, isBold) {
        sentenceStyle.copy(
            fontWeight = if (isBold) FontWeight.Bold else sentenceStyle.fontWeight,
            textDirection = if (songLayoutDirection == LayoutDirection.Rtl) TextDirection.Rtl else TextDirection.Ltr,
        )
    }
    val headerStyle = remember(typography, fontScale) { typography.titleSmall.scaled(fontScale) }
    val chordStyle = remember(lyricsStyle) { lyricsStyle.copy(fontWeight = FontWeight.Bold, textDirection = TextDirection.Ltr) }
    // Annotations ([*text]) sit in the chord row but are not chords, so they are drawn in the lyrics' colour.
    val annotationStyle = remember(lyricsStyle) { lyricsStyle.copy(fontStyle = FontStyle.Italic, textDirection = TextDirection.Ltr) }
    return SongStyles(sentence = sentenceStyle, lyrics = lyricsStyle, header = headerStyle, chord = chordStyle, annotation = annotationStyle)
}

/**
 * The style of the song's lines of text, from [base], at [fontScale] and [lineSpacing]. The line spacing reaches the
 * chords' row through the lyrics' style, so a chorded line's chords and words move apart or together with its lines; the
 * headers, the cards, and the gaps between sections keep their room.
 */
private fun sentenceStyleOf(base: TextStyle, fontScale: Float, lineSpacing: Float) = base.scaled(fontScale).let { scaled ->
    scaled.copy(
        lineHeight = scaled.lineHeight * lineSpacing,
        color = Color.Unspecified,
        textDirection = TextDirection.Content,
    )
}
