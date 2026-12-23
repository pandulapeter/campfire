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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.songView.model.SectionItem

/**
 * A few [lines] of a song that reads from the left, set exactly as a song's page sets them, for a question asked about how
 * its chords look: no wider than the longest of them, and wrapped as the page wraps where there is less room than that.
 */
@Composable
fun SongLinesPreview(
    modifier: Modifier = Modifier,
    lines: List<ChordProLine>,
    areChordsInline: Boolean,
    hasChordBackgrounds: Boolean,
) = CompositionLocalProvider(
    LocalLayoutDirection provides LayoutDirection.Ltr,
    LocalChordsInline provides areChordsInline,
    LocalChordBackgrounds provides hasChordBackgrounds,
) {
    val styles = rememberSongStyles(fontScale = 1f, lineSpacing = 1f, songLayoutDirection = LayoutDirection.Ltr)
    val textMeasurements = rememberSongTextMeasurements(lyricsStyle = styles.lyrics, chordStyle = styles.chord, annotationStyle = styles.annotation)
    Column(
        modifier = modifier.width(IntrinsicSize.Max),
    ) {
        lines.forEach { line -> SectionLine(item = SectionItem.Line(line), lyricsStyle = styles.lyrics, textMeasurements = textMeasurements) }
    }
}
