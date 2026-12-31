/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.pandulapeter.campfire.chordpro.text.Graphemes

/**
 * What a field of this value holds once the user made it [changed]: [clean]ed of what the field does not take, and kept to
 * [maxLength] by leaving out the end of what was just typed or pasted, by whole letters ([Graphemes]) and never one that
 * stood there, wherever the caret is. A text longer than the limit is kept, and only does not grow. A field opened on such
 * a text gives its length for the limit, so that a sentence cut out of it can be put back.
 *
 * A year ([keepsLonger] false) is the exception: a longer text, a whole date of the file's, comes down to [maxLength] once it is
 * typed into. Whatever a field does to its text belongs in here, never after it, where it would reach a text nobody changed.
 *
 * Where nothing had to be taken out, or only the caret moved, it is [changed] itself, with the selection and the word a phone's keyboard still composes.
 * A text that was cut composes nothing: Compose ends the composition of a field given another text than it reported.
 */
fun TextFieldValue.changedTo(changed: TextFieldValue, maxLength: Int = Int.MAX_VALUE, keepsLonger: Boolean = true, clean: (String) -> String = { it }): TextFieldValue {
    if (changed.text == this.text) return changed
    val kept = keptTo(changed, maxLength, clean)
    return if (keepsLonger || kept.text.length <= maxLength) kept else kept.copy(text = Graphemes.take(kept.text, maxLength))
}

private fun TextFieldValue.keptTo(changed: TextFieldValue, maxLength: Int, clean: (String) -> String): TextFieldValue {
    val before = clean(this.text)
    val text = clean(changed.text)
    // What follows the caret stood there already, so the cleaning took out nothing of it.
    val caret = (text.length - (changed.text.length - changed.selection.max)).coerceIn(0, text.length)
    val surplus = text.length - maxOf(maxLength, before.length)
    if (surplus <= 0) return if (text == changed.text) changed else TextFieldValue(text, TextRange(caret))
    val typed = typedRange(before = before, text = text, caret = caret)
    val cut = maxOf(typed.min, Graphemes.clusterStart(text, typed.max - surplus))
    return TextFieldValue(text.removeRange(cut, typed.max), TextRange(if (caret > cut) maxOf(cut, caret - (typed.max - cut)) else caret))
}

/** What [text] has in place of something of [before]: of several stretches that could be it (a letter typed beside its like), the one ending at the [caret]. */
private fun typedRange(before: String, text: String, caret: Int): TextRange {
    val prefix = before.commonPrefixWith(text).length
    val suffix = before.commonSuffixWith(text).length
    val kept = (text.length - caret).coerceIn(minOf(suffix, before.length - prefix), suffix)
    return TextRange(minOf(prefix, before.length - kept), text.length - kept)
}

/**
 * Saves a field's text alone, as a plain String: that is what the fields that were given one saved, in a version whose saved
 * state an updated app may be opened with. The caret comes back at the start, where a long text is shown from its first line.
 */
val FieldTextSaver = Saver<TextFieldValue, String>(save = { it.text }, restore = { TextFieldValue(it) })

/**
 * What a field shows whose text its caller holds as [value]: the selection is the field's own, [selection] as it opens. It
 * holds what was typed since the last frame too, which [value] does not yet. A text changed elsewhere, cleared or looked
 * up, has the caret at its end.
 */
@Composable
fun rememberFieldValue(value: String, selection: TextRange = TextRange(value.length)): MutableState<TextFieldValue> {
    val fieldValue = remember { mutableStateOf(TextFieldValue(value, selection)) }
    if (fieldValue.value.text != value) fieldValue.value = TextFieldValue(value, TextRange(value.length))
    return fieldValue
}
