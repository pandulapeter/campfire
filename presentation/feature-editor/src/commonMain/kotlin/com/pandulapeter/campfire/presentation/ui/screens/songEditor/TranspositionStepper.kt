/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import com.pandulapeter.campfire.presentation.ui.chordProField.replaceWithTransposition
import com.pandulapeter.campfire.presentation.ui.chordProField.LONG_DOCUMENT_LENGTH
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer

/**
 * The text the presses of the editor's stepper lead to, each moved from the text the stepping began from by everything
 * pressed since. Moving the text of the last press instead would not lead back: a tab whose frets do not fit the
 * fingerboard one way is left alone or moved by an octave, and its way back would then move what its way out did not.
 *
 * The stepping goes on while the text is one of its own, undone and redone ones included, and starts over from any
 * other, so an edit, a revert, or a file followed in between is moved as it stands.
 */
internal class TranspositionStepper {
    private val texts = mutableMapOf<Int, String>()
    private var total = 0

    /** [text] moved by [semitones] more, [transpose] moving a text by a number of semitones. */
    fun step(text: String, semitones: Int, transpose: (text: String, semitones: Int) -> String): String {
        if (texts[total] != text) {
            val known = texts.entries.firstOrNull { it.value == text }?.key
            if (known == null) {
                texts.clear()
                texts[0] = text
            }
            total = known ?: 0
        }
        val origin = texts.getValue(0)
        total += semitones
        // Only one undo leads back in a long document, see replaceWithTransposition, whose many copies are not kept either.
        if (text.length > LONG_DOCUMENT_LENGTH) texts.keys.retainAll(setOf(0, total - semitones))
        return texts.getOrPut(total) { transpose(origin, total) }
    }
}

/** What a press of the stepper does to the field's text, which is written in [notation], see [TranspositionStepper]. */
@Composable
internal fun rememberTextTransposition(
    textFieldState: TextFieldState,
    songRenderer: SongRenderer,
    accidentals: UserPreferences.Accidentals,
    notation: UserPreferences.Notation,
): (semitones: Int) -> Unit {
    val stepper = remember(textFieldState, accidentals, notation) { TranspositionStepper() }
    return { semitones ->
        textFieldState.replaceWithTransposition(
            stepper.step(textFieldState.text.toString(), semitones) { text, total -> songRenderer.transposeText(text, total, accidentals, notation) }
        )
    }
}
