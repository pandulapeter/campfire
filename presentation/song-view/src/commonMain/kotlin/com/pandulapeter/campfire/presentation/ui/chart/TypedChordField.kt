/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProChords
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_bar_typed
import com.pandulapeter.campfire.presentation.resources.backing_bar_typed_error
import com.pandulapeter.campfire.presentation.resources.confirm
import com.pandulapeter.campfire.presentation.resources.ic_check
import com.pandulapeter.campfire.presentation.resources.visual_words
import com.pandulapeter.campfire.presentation.resources.visual_words_typed
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import com.pandulapeter.campfire.presentation.ui.components.controls.SelectableChip
import com.pandulapeter.campfire.presentation.ui.components.forSingleLineField
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.LocalShowsShortcutHints
import com.pandulapeter.campfire.presentation.ui.components.FieldLabel
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.rememberFirstFieldFocusRequester
import org.jetbrains.compose.resources.painterResource

/**
 * A chord typed by its name (`F#m7/C#`), in the reader's notation as the Chords tab's search reads one ([typedChordOf]),
 * handed over in the standard one by the check at its end, Done, or Enter ([onTyped]); a name that reads as no chord marks the field and hands
 * over nothing. The caret is put in it as the sheet opens only where a hardware keyboard is there to type on, so that a
 * player at a desktop selects a place and types `Am7` and Enter, while a phone's sheet never opens behind its keyboard.
 * There it comes back after each chip picked above it ([picks], their count), so typing goes on in it.
 *
 * Where words can stand in a chord's place ([onWords], a lyric line's annotation), a Words chip over the field makes
 * what is typed words, handed over as typed whatever they read as, the field opening so on an annotation's [words].
 */
@Composable
internal fun TypedChordField(
    notation: ChordNotation,
    picks: Int,
    words: String?,
    onTyped: (String) -> Unit,
    onWords: ((String) -> Unit)?,
) = Column {
    var typed by remember { mutableStateOf(words.orEmpty()) }
    var isWords by remember { mutableStateOf(words != null) }
    var isWrong by remember { mutableStateOf(false) }
    val showsShortcutHints = LocalShowsShortcutHints.current
    val focusRequester = rememberFirstFieldFocusRequester(isFocused = showsShortcutHints)
    // A chip pressed with a mouse takes the focus, which a keyboard at a desktop then types nowhere with.
    LaunchedEffect(picks) {
        if (picks > 0 && showsShortcutHints) focusRequester.requestFocus()
    }
    val submit = {
        val name = typedChordOf(typed, notation)
        when {
            isWords && onWords != null -> onWords(typed.trim())
            name != null -> onTyped(name)
            else -> println("Chord picker typed name refused: no chord")
        }
        isWrong = !isWords && name == null
    }
    if (onWords != null) {
        SelectableChip(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
            isSelected = isWords,
            role = Role.Checkbox,
            onClick = {
                isWords = !isWords
                isWrong = false
            },
        ) { contentColor ->
            Text(text = stringResource(Res.string.visual_words), style = MaterialTheme.typography.labelLarge, color = contentColor)
        }
    }
    OutlinedTextField(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp).focusRequester(focusRequester),
        value = typed,
        onValueChange = { changed ->
            typed = changed.filterNot { it == '\n' || it == '\r' }
            isWrong = false
        },
        label = { FieldLabel(stringResource(if (isWords) Res.string.visual_words_typed else Res.string.backing_bar_typed)) },
        supportingText = if (isWrong) {
            { Text(stringResource(Res.string.backing_bar_typed_error)) }
        } else {
            null
        },
        trailingIcon = {
            CampfireIconButton(
                icon = painterResource(Res.drawable.ic_check),
                label = stringResource(Res.string.confirm),
                onClick = submit,
                enabled = typed.isNotBlank(),
            )
        },
        isError = isWrong,
        singleLine = true,
        textStyle = LocalTextStyle.current.copy(textDirection = if (isWords) TextDirection.Content else TextDirection.Ltr).forSingleLineField(),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = isWords,
            keyboardType = if (isWords) KeyboardType.Text else KeyboardType.Ascii,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { if (typed.isNotBlank()) submit() }),
    )
}

/**
 * The chord [typed] names in [notation], in the standard notation a file is written in, as the Chords tab's search reads
 * a typed name (its first letter in capitals, so `am7` is `Am7`), or null where it reads as no chord.
 */
internal fun typedChordOf(typed: String, notation: ChordNotation): String? = typed.trim().takeIf { it.isNotEmpty() }
    ?.let { ChordProNotation.standardName(it.replaceFirstChar(Char::uppercaseChar), notation) }
    ?.takeIf { ChordProChords.parse(it) != null }
