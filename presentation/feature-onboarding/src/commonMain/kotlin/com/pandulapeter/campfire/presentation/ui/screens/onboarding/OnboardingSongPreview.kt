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

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.mapper.toChordNotation
import com.pandulapeter.campfire.presentation.ui.songView.SongLinesPreview

/** How [OnboardingSongPreview] shows its chords: as the settings the onboarding asks about, and the accidentals it does not, say. */
internal data class OnboardingChordLook(
    val notation: UserPreferences.Notation = UserPreferences.Notation.STANDARD,
    val accidentals: UserPreferences.Accidentals = UserPreferences.Accidentals.ORIGINAL,
    val areChordsInline: Boolean = false,
    val areChordBackgroundsShown: Boolean = false,
)

/** The [OnboardingChordLook] of these preferences, the defaults' until they are read. */
internal fun UserPreferences?.onboardingChordLook() = if (this == null) {
    OnboardingChordLook()
} else {
    OnboardingChordLook(
        notation = chordSpelling.notation,
        accidentals = chordSpelling.accidentals,
        areChordsInline = areChordsShownInline,
        areChordBackgroundsShown = areChordBackgroundsShown,
    )
}

/**
 * The first [lineCount] lines of a song with its chords, drawn as a song page draws them, which is what the notation and
 * the chords' [look], and the accent color they are drawn in, are shown on as they are picked. A picture rather than
 * content, so it is left out of the semantics tree; the choices beside it say what it shows.
 */
@Composable
internal fun OnboardingSongPreview(
    modifier: Modifier = Modifier,
    look: OnboardingChordLook,
    lineCount: Int = PREVIEW_LINE_COUNT,
) {
    val lines = remember(look.notation, look.accidentals, lineCount) {
        onboardingPreviewLines(look.notation.toChordNotation(), look.accidentals).take(lineCount)
    }
    // As wide as the lines rather than the page, and centered under the question, its size animated as the chords of
    // another look make the lines longer or shorter. Its margin is half the answers' own, without which the first line
    // wraps on the smallest phone.
    Box(
        modifier = modifier.fillMaxWidth().padding(horizontal = 8.dp).clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.animateContentSize(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Box(
                modifier = Modifier.padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                // Never drawn: chords among the words take no line of their own, and the switch under the preview would
                // move away from under the finger as it is flipped if the preview were as short as its lines then.
                SongLinesPreview(
                    modifier = Modifier.alpha(0f),
                    lines = lines,
                    areChordsInline = false,
                    hasChordBackgrounds = look.areChordBackgroundsShown,
                )
                SongLinesPreview(
                    lines = lines,
                    areChordsInline = look.areChordsInline,
                    hasChordBackgrounds = look.areChordBackgroundsShown,
                )
            }
        }
    }
}

/** The lines of the preview with its chords spelled with [accidentals] first, as the song page does, then written in [notation]. */
internal fun onboardingPreviewLines(notation: ChordNotation, accidentals: UserPreferences.Accidentals): List<ChordProLine.Lyrics> {
    val preferFlats = when (accidentals) {
        UserPreferences.Accidentals.ORIGINAL -> null
        UserPreferences.Accidentals.FLATS -> true
        UserPreferences.Accidentals.SHARPS -> false
    }
    val song = ChordProParser.parse(ChordProTransposer.transposeText(PREVIEW_SONG, 0, preferFlats))
    return ChordProNotation.withAccidentalSigns(ChordProNotation.toNotation(song, notation)).blocks
        .filterIsInstance<ChordProBlock.Section>()
        .flatMap { it.lines }
        .filterIsInstance<ChordProLine.Lyrics>()
}

/**
 * The opening of Amazing Grace, which is in the public domain and known in most of the world. Sample content rather than
 * interface text, so it is not translated, as the demo songs are not. It is in E, whose chords read differently in every
 * notation the app has, its fifth being the B the German notation calls H, and its sixth the C# that the accidentals spell
 * as Db where flats are asked for; the key is never shown, only counted from by a numbering.
 */
private const val PREVIEW_SONG = """{key: E}
[E]Amazing [E7]grace, how [A]sweet the [E]sound
That [E]saved a [C#m]wretch like [B]me"""

private const val PREVIEW_LINE_COUNT = 2
