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
import androidx.compose.foundation.text.input.insert
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.songLayout.PADDING

/**
 * The words of a lyric line typed into ([field]), laid out as [SongLineWithChords] lays out its words: the field holds
 * the written words, and draws them as [paddedText], padded under the chords as the line is ([PaddedWords]). So its
 * layout is the line's, and the chords are drawn over it from that layout as over the line's own.
 *
 * The padding is one transformation for the field's lifetime, reading the line as state: `BasicTextField` restarts its
 * text input session whenever it is handed another, which would make a touch keyboard drop its composition at every
 * letter (a Korean syllable falling apart into its letters, a word's suggestions starting over).
 */
@Composable
internal fun LyricLineFieldWords(
    modifier: Modifier,
    field: LyricLineField,
    line: ChordProLine.Lyrics,
    paddedText: AnnotatedString,
    style: TextStyle,
    cursorColor: Color,
    onTextLayout: (TextLayoutResult) -> Unit,
) {
    val words by rememberUpdatedState(line.text)
    val padded by rememberUpdatedState(paddedText)
    val outputTransformation = remember(field.wordsStart) { PaddedWords(words = { words }, padded = { padded }, wordsStart = field.wordsStart) }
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

/**
 * The field's [words] drawn as [padded]: the characters before [wordsStart] left out, then each character the padding
 * adds put in where it stands, and each space it makes non-breaking replaced, one at a time, so that the field maps a
 * place in the words to its place in the drawing (a place at a piece's end before the padding closing it) and back. The
 * formatting is the padded line's own. Both are read as state, so the field draws again as they change.
 */
private class PaddedWords(
    private val words: () -> String,
    private val padded: () -> AnnotatedString,
    private val wordsStart: Int,
) : OutputTransformation {

    override fun TextFieldBuffer.transformOutput() {
        val words = words()
        val padded = padded()
        delete(0, wordsStart.coerceAtMost(length))
        // A field one change ahead of the line it was handed draws its words unpadded until the line follows.
        if (asCharSequence().toString() != words) return
        var at = 0
        var written = 0
        padded.text.forEach { character ->
            val original = words.getOrNull(written)
            if (original != null && (character == original || character == PADDING && original.isWhitespace())) {
                if (character != original) replace(at, at + 1, character.toString())
                written++
            } else {
                insert(at, character.toString())
            }
            at++
        }
        padded.spanStyles.forEach { addStyle(it.item, it.start, it.end) }
    }
}
