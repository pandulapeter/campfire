/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.scales

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.scales.Scale
import com.pandulapeter.campfire.chordpro.scales.Scales
import com.pandulapeter.campfire.presentation.localization.isolatedLeftToRight
import com.pandulapeter.campfire.presentation.localization.listSeparator
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.scales_diagram
import com.pandulapeter.campfire.presentation.resources.scales_sheet_title
import com.pandulapeter.campfire.presentation.resources.scales_steps_augmented
import com.pandulapeter.campfire.presentation.resources.scales_steps_half
import com.pandulapeter.campfire.presentation.resources.scales_steps_whole
import com.pandulapeter.campfire.presentation.ui.chords.model.shownChordName
import com.pandulapeter.campfire.presentation.ui.scales.model.shownScaleNoteNames
/** The name of [scale] as it stands alone, or its id where this version has none for it. */
@Composable
fun scaleName(scale: Scale) = standaloneScaleName(scaleTitleName(scale))

/**
 * A scale's name as it stands alone, on its own rather than after a key: the title form the strings hold ("natural
 * minor", "dúr"), its first letter a capital.
 */
internal fun standaloneScaleName(titleForm: String) = titleForm.replaceFirstChar { it.titlecase() }

/**
 * The name of [scale] as a title puts it after its key, each language's way of writing a key: "C major", "D Dorian",
 * "C-dúr". Or its id where this version has none for it.
 */
@Composable
private fun scaleTitleName(scale: Scale) = scaleNameResource(scale.id)?.let { isolateDegrees(stringResource(it)) } ?: scale.id

/**
 * The other names of [scale] in the app's language, comma-separated, or its English ones where this version has no
 * translation, or null for a scale known by one name.
 */
@Composable
fun scaleAliases(scale: Scale): String? =
    (scaleAliasesResource(scale.id)?.let { stringResource(it) } ?: scale.aliases.joinToString(listSeparator()).ifEmpty { null })?.let(::isolateDegrees)

/** [name] with each degree in it isolated, or a line read from the right would draw "♯4" as "4♯". */
internal fun isolateDegrees(name: String) = DEGREE.replace(name) { it.value.isolatedLeftToRight() }

private val DEGREE = Regex("[♯♭♮]+\\d+")

/** [scale] in the key of [rootName], a note in the standard notation, named in [notation]: "C Dorian", "C-dúr". */
@Composable
fun scaleTitle(scale: Scale, rootName: String, notation: ChordNotation) =
    textResource(Res.string.scales_sheet_title, shownChordName(rootName, notation), scaleTitleName(scale))

/** What a screen reader says of a diagram of [scale] on [rootName]: the scale, then its notes. */
@Composable
fun scaleDiagramDescription(scale: Scale, rootName: String, notation: ChordNotation) = textResource(
    Res.string.scales_diagram,
    scaleTitle(scale, rootName, notation),
    shownScaleNoteNames(scale, rootName, notation).joinToString(" "),
)

/** The steps between the notes of [scale], the last closing the octave, as a chart writes them: `W W H W W W H`, or in Hungarian `1 1 ½ 1 1 1 ½`. */
@Composable
internal fun scaleStepsText(scale: Scale): String {
    val whole = stringResource(Res.string.scales_steps_whole)
    val half = stringResource(Res.string.scales_steps_half)
    val augmented = stringResource(Res.string.scales_steps_augmented)
    return Scales.steps(scale).joinToString(" ") { step ->
        when (step) {
            1 -> half
            2 -> whole
            3 -> augmented
            else -> step.toString()
        }
    }
}
