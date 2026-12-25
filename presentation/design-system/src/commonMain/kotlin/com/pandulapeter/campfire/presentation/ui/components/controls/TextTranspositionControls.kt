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

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.ic_subtract
import com.pandulapeter.campfire.presentation.resources.song_details_playing_edit
import com.pandulapeter.campfire.presentation.resources.song_editor_transpose_text_down
import com.pandulapeter.campfire.presentation.resources.song_editor_transpose_text_up
import com.pandulapeter.campfire.presentation.ui.components.controls.key.KeyChipContent
import com.pandulapeter.campfire.presentation.ui.components.controls.key.KeyChipText
import com.pandulapeter.campfire.presentation.ui.components.controls.key.UNKNOWN_KEY
import com.pandulapeter.campfire.presentation.ui.components.controls.key.appBarKeyDensity
import com.pandulapeter.campfire.presentation.ui.components.controls.key.keyChipDescription
import com.pandulapeter.campfire.presentation.ui.components.controls.key.keyChipWidth
import com.pandulapeter.campfire.presentation.ui.components.drawnLineHeight
import org.jetbrains.compose.resources.painterResource

/**
 * The transposition stepper for a text that is rewritten rather than read differently (the editor's field, the Backing
 * screen's draft). There is no amount to show and nothing to reset to, so the value is the key the text is in, as song
 * details' key chip draws it ([KeyChipContent]), its capo over it.
 *
 * @param text What the key and the capo are said as, see [keyOfTextChip].
 * @param isEnabled False for a text with neither chords nor a key the transposition moves, where both buttons would
 *   rewrite nothing.
 * @param areWordsShown Whether the key keeps the words naming it, see [areKeyWordsShownIn].
 * @param widestKeys The keys a step can reach, as the text writes them: the pill is kept as wide as the widest of them
 *   draws ([widestKeyOf]), so that it keeps its width while its key moves, rather than its buttons sliding on every step
 *   and the row of controls beside it with them.
 * @param onKeyClicked Opens where the key is set, which a text naming none asks for; null where the key is set beside it.
 */
@Composable
fun TextTranspositionControls(
    modifier: Modifier = Modifier,
    text: KeyChipText,
    isEnabled: Boolean,
    areWordsShown: Boolean = true,
    widestKeys: List<String> = emptyList(),
    onKeyClicked: (() -> Unit)? = null,
    onTransposed: (semitones: Int) -> Unit,
) {
    val height by animateDpAsState(keyStepperHeight(hasCapo = text.capo != null), MaterialTheme.motionScheme.defaultSpatialSpec())
    Stepper(
        modifier = modifier,
        value = keyChipDescription(text),
        height = height,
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
        valueContent = {
            Box(contentAlignment = Alignment.Center) {
                widestKeyOf(widestKeys)?.takeIf { text.namesKey }?.let { widest ->
                    KeyChipContent(
                        modifier = Modifier.clearAndSetSemantics {}.drawWithContent {},
                        text = text.copy(key = widest),
                        areWordsShown = areWordsShown,
                    )
                }
                KeyChipContent(text = text, areWordsShown = areWordsShown)
            }
        },
    )
}

/**
 * What the stepper of a text says: its [key], in the text's notation, as the shapes' wherever the text has a [capo], since
 * its chords are the ones fingered above it; a question mark for a text whose chords tell no key; and where nothing can be
 * moved either ([canTranspose]), the capo alone or the bare label, which still names what a press sets.
 */
fun keyOfTextChip(key: String?, capo: Int?, canTranspose: Boolean): KeyChipText {
    val name = key?.takeIf { it.isNotBlank() }?.let(ChordProNotation::keyWithAccidentalSigns)
    val shownCapo = capo?.takeIf { it > 0 }
    return KeyChipText(
        key = name ?: UNKNOWN_KEY.takeIf { canTranspose },
        capo = shownCapo,
        opensSheet = true,
        namesShapes = name != null && shownCapo != null,
        isSemitones = name == null && canTranspose,
    )
}

/**
 * Whether a [TextTranspositionControls] saying [text] fits [availableWidth] with the words naming its key. Judged by the
 * widest of the [widestKeys] it is kept as wide as, as well as by its own, so that the words do not come and go, and the
 * buttons with them, as the key is stepped.
 */
@Composable
fun areKeyWordsShownIn(availableWidth: Dp, text: KeyChipText, widestKeys: List<String>): Boolean {
    val widestKey = widestKeyOf(widestKeys)
    val widest = maxOf(keyChipWidth(text), if (widestKey == null || !text.namesKey) 0.dp else keyChipWidth(text.copy(key = widestKey)))
    return STEPPER_BUTTON_LENGTH * 2 + widest <= availableWidth
}

/**
 * Whether the chip names a key, which a step moves to another: one naming none (the question mark of a text whose chords
 * tell none) is never stepped into one, so it keeps its own width rather than one it will not need.
 */
private val KeyChipText.namesKey get() = key != null && !isSemitones

/**
 * The widest of [keys] as a key chip draws its key (with its accidental signs, in the key's own style), measured once
 * for a list: only the key's own width changes between two keys of one chip, the words around it and the capo's line
 * staying as they are.
 */
@Composable
private fun widestKeyOf(keys: List<String>): String? {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    val density = appBarKeyDensity()
    return remember(keys, style, density) {
        keys.map(ChordProNotation::keyWithAccidentalSigns).maxByOrNull { measurer.measure(text = it, style = style, softWrap = false, density = density).size.width }
    }
}

/** The height of the pill: [STEPPER_HEIGHT], more where a large text size makes the key's line, or it and the capo's, taller. */
@Composable
private fun keyStepperHeight(hasCapo: Boolean): Dp {
    val typography = MaterialTheme.typography
    val lines = with(appBarKeyDensity()) { drawnLineHeight(typography.labelLarge) + if (hasCapo) drawnLineHeight(typography.labelSmall) else 0.dp }
    return maxOf(STEPPER_HEIGHT, lines)
}
