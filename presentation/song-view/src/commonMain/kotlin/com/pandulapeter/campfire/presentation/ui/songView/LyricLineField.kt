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

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.chordpro.model.ChordProLine

/**
 * A lyric line whose words are typed into where it is drawn (the editor's Visual pane, [SongLineWithChords]): the field's
 * [state], which holds [wordsStart] before the words (or among them, while they are composed) and never draws it, the line those words are
 * ([line], read as state, written by [inputTransformation] so that it is current as each edit is committed, its chords
 * named as they are drawn), what takes each change typed ([inputTransformation]), and the field's own [modifier] (its
 * focus and keys).
 */
@Stable
internal class LyricLineField(
    val state: TextFieldState,
    val wordsStart: String,
    val line: () -> ChordProLine.Lyrics,
    val inputTransformation: InputTransformation,
    val modifier: Modifier,
)
