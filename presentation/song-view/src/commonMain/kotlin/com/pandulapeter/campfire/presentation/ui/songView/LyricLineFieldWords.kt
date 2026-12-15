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

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import com.pandulapeter.campfire.chordpro.model.ChordProLine

/**
 * The words of a lyric line typed into ([field]), laid out as [SongLineWithChords] lays out its words: the field holds
 * the written words, and draws them padded under the chords as the line is, by [padOf] ([PaddedWords]). So its layout is
 * the line's, and the chords are drawn over it from that layout as over the line's own.
 *
 * The padding is one transformation for the field's lifetime: `BasicTextField` restarts its text input session whenever
 * it is handed another, which would make a touch keyboard drop its composition at every letter (a Korean syllable
 * falling apart into its letters, a word's suggestions starting over). It pads the line the field's own edit wrote
 * ([LyricLineField.line]), never one handed over by a recomposition.
 */
@Composable
internal fun LyricLineFieldWords(
    modifier: Modifier,
    field: LyricLineField,
    padOf: (ChordProLine.Lyrics) -> ChordProLine.Lyrics,
    background: Color,
    style: TextStyle,
    cursorColor: Color,
    onTextLayout: (TextLayoutResult) -> Unit,
) {
    val currentPadOf by rememberUpdatedState(padOf)
    val currentBackground by rememberUpdatedState(background)
    val outputTransformation = remember(field) {
        PaddedWords(line = field.line, padOf = { currentPadOf }, background = { currentBackground }, wordsStart = field.wordsStart)
    }
    BasicTextField(
        modifier = modifier.then(field.modifier),
        state = field.state,
        inputTransformation = field.inputTransformation,
        outputTransformation = outputTransformation,
        textStyle = style,
        cursorBrush = SolidColor(cursorColor),
        onTextLayout = { getResult -> getResult()?.let(onTextLayout) },
    )
}
