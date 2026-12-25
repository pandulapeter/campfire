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
import com.pandulapeter.campfire.chordpro.model.GridStroke
import com.pandulapeter.campfire.presentation.localization.currentLanguage
import com.pandulapeter.campfire.presentation.localization.listSeparator
import com.pandulapeter.campfire.presentation.localization.pluralTemplate
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.withTexts
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_grid_beats
import com.pandulapeter.campfire.presentation.resources.song_details_grid_held
import com.pandulapeter.campfire.presentation.resources.song_details_grid_repeat_bar
import com.pandulapeter.campfire.presentation.resources.song_details_grid_repeat_two_bars
import com.pandulapeter.campfire.presentation.resources.song_details_grid_stroke_accented
import com.pandulapeter.campfire.presentation.resources.song_details_grid_stroke_arpeggio
import com.pandulapeter.campfire.presentation.resources.song_details_grid_stroke_down
import com.pandulapeter.campfire.presentation.resources.song_details_grid_stroke_muted
import com.pandulapeter.campfire.presentation.resources.song_details_grid_stroke_staccato
import com.pandulapeter.campfire.presentation.resources.song_details_grid_stroke_up
import com.pandulapeter.campfire.presentation.ui.songLayout.GridBarLine
import com.pandulapeter.campfire.presentation.ui.songLayout.GridSegment

/** The words a drawn grid line is read aloud in, the counted beats by [beats]. */
internal class GridLineWords(
    val held: String,
    val repeatBar: String,
    val repeatTwoBars: String,
    val down: String,
    val up: String,
    val muted: String,
    val arpeggio: String,
    val staccato: String,
    val accented: String,
    val beats: (Int) -> String,
)

@Composable
internal fun rememberGridLineWords(): GridLineWords {
    val language = currentLanguage.value
    val held = stringResource(Res.string.song_details_grid_held)
    val repeatBar = stringResource(Res.string.song_details_grid_repeat_bar)
    val repeatTwoBars = stringResource(Res.string.song_details_grid_repeat_two_bars)
    val down = stringResource(Res.string.song_details_grid_stroke_down)
    val up = stringResource(Res.string.song_details_grid_stroke_up)
    val muted = stringResource(Res.string.song_details_grid_stroke_muted)
    val arpeggio = stringResource(Res.string.song_details_grid_stroke_arpeggio)
    val staccato = stringResource(Res.string.song_details_grid_stroke_staccato)
    val accented = stringResource(Res.string.song_details_grid_stroke_accented)
    return remember(language, held, repeatBar, repeatTwoBars, down, up, muted, arpeggio, staccato, accented) {
        GridLineWords(
            held = held,
            repeatBar = repeatBar,
            repeatTwoBars = repeatTwoBars,
            down = down,
            up = up,
            muted = muted,
            arpeggio = arpeggio,
            staccato = staccato,
            accented = accented,
        ) { count ->
            pluralTemplate(Res.plurals.song_details_grid_beats, count, language).withTexts(count.toString())
        }
    }
}

/**
 * A grid line as a screen reader reads it: chords and beats rather than bar characters, a bar being "C, 4 beats" or
 * "Dm, 2 beats, Am, 2 beats", a held stretch "held", a repeat sign "repeat bar", and a strum row's strokes "down up, 1 beat" (each
 * stroke its direction, then how it is struck and whether it is accented: "down arpeggio accented"),
 * with the margin label first and the trailing text last.
 */
internal fun gridLineDescription(line: GridBarLine, words: GridLineWords) = buildList {
    val separator = listSeparator()
    line.margin?.let(::add)
    line.bars.forEach { bar ->
        val segments = bar.segments.joinToString(separator) { segment ->
            when (segment) {
                is GridSegment.Chord -> "${segment.strokes?.let { strokesDescription(it, words) } ?: segment.names.joinToString(" ")}$separator${words.beats(segment.beats)}"
                is GridSegment.Hold -> "${words.held}$separator${words.beats(segment.beats)}"
                is GridSegment.Repeat -> if (segment.bars > 1) words.repeatTwoBars else words.repeatBar
            }
        }
        if (segments.isNotEmpty()) add(segments)
    }
    line.trailing?.let(::add)
}.joinToString("; ")

private fun strokesDescription(strokes: List<GridStroke?>, words: GridLineWords) = strokes.filterNotNull().joinToString(" ") { stroke ->
    listOfNotNull(
        when (stroke.direction) {
            GridStroke.Direction.DOWN -> words.down
            GridStroke.Direction.UP -> words.up
            null -> null
        },
        when (stroke.kind) {
            GridStroke.Kind.PLAIN -> null
            GridStroke.Kind.ARPEGGIO -> words.arpeggio
            GridStroke.Kind.MUTED -> words.muted
            GridStroke.Kind.STACCATO -> words.staccato
        },
        words.accented.takeIf { stroke.isAccent },
    ).joinToString(" ")
}.ifEmpty { words.held }
