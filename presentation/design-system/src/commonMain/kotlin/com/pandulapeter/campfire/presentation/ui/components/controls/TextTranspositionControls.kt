/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.controls

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.ic_subtract
import com.pandulapeter.campfire.presentation.resources.song_editor_transpose_text_down
import com.pandulapeter.campfire.presentation.resources.song_editor_transpose_text_up
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import org.jetbrains.compose.resources.painterResource
import com.pandulapeter.campfire.presentation.resources.song_details_playing_edit

/**
 * The transposition stepper for a text that is rewritten rather than read differently (the editor's field, the Backing
 * screen's draft). There is no amount to show and nothing to reset to, so the value is the key the text is in - or a
 * question mark, since a text that declares no `{key}`, or one that names no key, still has chords that move.
 *
 * @param isEnabled False for a text with neither chords nor a key the transposition moves, where both buttons would
 *   rewrite nothing.
 * @param widestValues The keys the pill is kept wide enough for, so that it keeps its width while its key moves: what a
 *   row of controls beside it would otherwise be pushed around by on every step.
 * @param onKeyClicked Opens where the key is set, which a text naming none asks for; null where the key is set beside it.
 */
@Composable
fun TextTranspositionControls(
    modifier: Modifier = Modifier,
    key: String?,
    isEnabled: Boolean,
    widestValues: List<String> = emptyList(),
    onKeyClicked: (() -> Unit)? = null,
    onTransposed: (semitones: Int) -> Unit,
) = Stepper(
    modifier = modifier,
    value = key?.takeIf { it.isNotBlank() }?.let(ChordProNotation::keyWithAccidentalSigns) ?: UNKNOWN_KEY,
    widestValues = widestValues.map(ChordProNotation::keyWithAccidentalSigns),
    isDefault = true,
    decreaseIcon = painterResource(Res.drawable.ic_subtract),
    decreaseLabel = stringResource(Res.string.song_editor_transpose_text_down),
    canDecrease = isEnabled,
    onDecrease = { onTransposed(-1) },
    increaseIcon = painterResource(Res.drawable.ic_add),
    increaseLabel = stringResource(Res.string.song_editor_transpose_text_up),
    canIncrease = isEnabled,
    onIncrease = { onTransposed(1) },
    resetLabel = null,
    onReset = null,
    valueAction = onKeyClicked?.let { StepperValueAction(label = stringResource(Res.string.song_details_playing_edit), onClick = it) },
)

/** What the stepper shows for a text that names no key. */
private const val UNKNOWN_KEY = "?"
