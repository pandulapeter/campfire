/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.onboarding

import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.mapper.toChordNotation
import com.pandulapeter.campfire.presentation.ui.theme.LocalSecondAccentColor

/**
 * The first [lineCount] lines of a song with its chords over the words, the way a song page sets them, which is what the
 * notation, and the accent color the chords are drawn in, are shown on as they are picked. A picture rather than content,
 * so it is left out of the semantics tree; the choices beside it say what it shows.
 */
@Composable
internal fun OnboardingSongPreview(
    modifier: Modifier = Modifier,
    notation: UserPreferences.Notation?,
    accidentals: UserPreferences.Accidentals?,
    lineCount: Int = PREVIEW_LINES.size,
) {
    val chordNotation = (notation ?: UserPreferences.Notation.STANDARD).toChordNotation()
    val chordAccidentals = accidentals ?: UserPreferences.Accidentals.ORIGINAL
    val shownNames = remember(chordNotation, chordAccidentals) { onboardingPreviewChordNames(chordNotation, chordAccidentals) }
    val chordColor = LocalSecondAccentColor.current
    // As wide as the lines rather than the page, and centered under the question, its width animated as the chord
    // names of another notation make the lines longer or shorter. Its margin is half the answers' own, without which the
    // first line wraps on the smallest phone.
    Box(
        modifier = modifier.fillMaxWidth().padding(horizontal = 8.dp).clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.animateContentSize(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PREVIEW_LINES.take(lineCount).forEach { line ->
                    FlowRow {
                        line.forEach { (chord, words) ->
                            Column {
                                Text(
                                    text = chord?.let { shownNames[it] ?: it } ?: "",
                                    style = nameStyle(chord.orEmpty(), MaterialTheme.typography.bodyMedium),
                                    fontWeight = FontWeight.Bold,
                                    color = chordColor,
                                )
                                Text(
                                    text = words,
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * What each chord of the preview is shown as, by the name [PREVIEW_LINES] write it under: spelled with [accidentals]
 * first, as the song page does, then written in [notation].
 */
internal fun onboardingPreviewChordNames(notation: ChordNotation, accidentals: UserPreferences.Accidentals): Map<String, String> {
    val preferFlats = when (accidentals) {
        UserPreferences.Accidentals.ORIGINAL -> null
        UserPreferences.Accidentals.FLATS -> true
        UserPreferences.Accidentals.SHARPS -> false
    }
    val shown = ChordProNotation.shownNames(ChordProParser.parse(ChordProTransposer.transposeText(PREVIEW_SONG, 0, preferFlats)), notation)
    return PREVIEW_LINES.flatten().mapNotNull { it.first }.distinct().associateWith { chord ->
        val spelled = ChordProTransposer.transposeText("[$chord]", 0, preferFlats).removeSurrounding("[", "]")
        ChordProNotation.withAccidentalSigns(shown[spelled] ?: spelled)
    }
}

/**
 * The key [PREVIEW_LINES] are in, in the standard notation: E, whose chords read differently in every notation the app
 * has, its fifth being the B the German notation calls H, and its sixth the C# that the accidentals spell as Db where
 * flats are asked for. Never shown, only counted from by a numbering.
 */
private const val PREVIEW_KEY = "E"

/**
 * The opening of Amazing Grace, which is in the public domain and known in most of the world, each line as the chord
 * played on a stretch of it, if any, and the words of that stretch. Sample content rather than interface text, so it is
 * not translated, as the demo songs are not.
 */
private val PREVIEW_LINES = listOf(
    listOf("E" to "Amazing ", "E7" to "grace, how ", "A" to "sweet the ", "E" to "sound"),
    listOf(null to "That ", "E" to "saved a ", "C#m" to "wretch like ", "B" to "me"),
)

/** The same lines as a song, which is what the notations are worked out from: a numbering counts from its key. */
private val PREVIEW_SONG = "{key: $PREVIEW_KEY}\n" + PREVIEW_LINES.joinToString("\n") { line ->
    line.joinToString("") { (chord, words) -> chord?.let { "[$it]" }.orEmpty() + words }
}
