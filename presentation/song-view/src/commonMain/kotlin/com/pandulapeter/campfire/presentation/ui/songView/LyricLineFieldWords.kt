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
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.delete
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
import com.pandulapeter.campfire.presentation.ui.platform.CopyingWords

/**
 * The words of a lyric line typed into ([field]), laid out as the line is: the field holds the written words, and draws
 * them as [drawing] makes them of the line, padded under the chords ([rememberPaddedWords]) or with the chords among them
 * ([rememberInlineWords]). So its layout is the line's, and the chords are drawn over it as over the line's own.
 *
 * The [drawing] is one transformation for the field's lifetime: `BasicTextField` restarts its text input session whenever
 * it is handed another, which would make a touch keyboard drop its composition at every letter (a Korean syllable
 * falling apart into its letters, a word's suggestions starting over). It draws the line the field's own edit wrote
 * ([LyricLineField.line]), never one handed over by a recomposition. What is copied is the words alone ([CopyingWords]).
 */
@Composable
internal fun LyricLineFieldWords(
    modifier: Modifier,
    field: LyricLineField,
    drawing: OutputTransformation,
    style: TextStyle,
    cursorColor: Color,
    onTextLayout: (TextLayoutResult) -> Unit,
) = CopyingWords(modifier = modifier, drawing = drawing, selectedWords = { selectedWords(field.wordsStart) }) { fieldModifier, transformation ->
    BasicTextField(
        modifier = fieldModifier.then(field.modifier),
        state = field.state,
        inputTransformation = field.inputTransformation,
        outputTransformation = transformation,
        textStyle = style,
        cursorBrush = SolidColor(cursorColor),
        onTextLayout = { getResult -> getResult()?.let(onTextLayout) },
    )
}

/** Takes [wordsStart] out of what is drawn, wherever it stands: before the words, or after those being composed there. */
internal fun TextFieldBuffer.leaveOut(wordsStart: String) {
    val start = asCharSequence().indexOf(wordsStart)
    if (start >= 0) delete(start, start + wordsStart.length)
}

/** What is selected of the words, without [wordsStart] and the chords among them. */
internal fun TextFieldBuffer.selectedWords(wordsStart: String): String {
    val words = asCharSequence().substring(selection.min, selection.max)
    // The first alone, since one of the words' own is copied.
    val isStartSelected = asCharSequence().indexOf(wordsStart) in selection.min until selection.max
    return (if (isStartSelected) words.replaceFirst(wordsStart, "") else words).replace(CHORD_STAND_IN.toString(), "")
}

/** The words of [field] padded by [padOf] under the chords drawn over them, and formatted to read on [background]. */
@Composable
internal fun rememberPaddedWords(field: LyricLineField, padOf: (ChordProLine.Lyrics) -> PaddedLine, background: Color): OutputTransformation {
    val currentPadOf by rememberUpdatedState(padOf)
    val currentBackground by rememberUpdatedState(background)
    return remember(field) { PaddedWords(line = field.line, padOf = { currentPadOf }, background = { currentBackground }, wordsStart = field.wordsStart) }
}

/** The words of [field] with the chords among them, as [drawnOf] writes the line. */
@Composable
internal fun rememberInlineWords(field: LyricLineField, drawnOf: (ChordProLine.Lyrics) -> InlineChordText): OutputTransformation {
    val currentDrawnOf by rememberUpdatedState(drawnOf)
    return remember(field) { InlineWords(line = field.line, drawnOf = { currentDrawnOf }, wordsStart = field.wordsStart) }
}
