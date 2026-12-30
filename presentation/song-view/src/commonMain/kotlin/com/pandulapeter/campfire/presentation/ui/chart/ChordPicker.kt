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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_bar_bass
import com.pandulapeter.campfire.presentation.resources.backing_bar_build
import com.pandulapeter.campfire.presentation.resources.backing_bar_hold
import com.pandulapeter.campfire.presentation.resources.backing_bar_more
import com.pandulapeter.campfire.presentation.resources.backing_bar_no_bass
import com.pandulapeter.campfire.presentation.resources.backing_bar_suggestions
import com.pandulapeter.campfire.presentation.ui.chords.CHORD_LIBRARY_QUALITIES
import com.pandulapeter.campfire.presentation.ui.components.controls.SelectableChip
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.keptWhileClosing
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSectionTitle

/**
 * A chord picked for a place of a lyric line or a part of a bar, top to bottom: the chords the song most likely wants
 * there ([suggestions], `ChordSuggestions`), each written at once and done with ([onChosen]); then, under one title, a
 * chord built: the twelve roots spelled as the reader asked (`libraryKeys`), after Previous chord where the place can
 * hold ([canHold]), and once there is a chord, its quality, the common ones first, then More unfolding the rest the
 * Chords tab lists and Bass unfolding the roots for a slash chord (a grid's cell holds one as a lyric line does), both at
 * the row's end rather than on rows of their own; last a chord typed by name ([TypedChordField]). A root,
 * a quality, a bass, or Previous chord is written at once too ([onPicked]) and the picker stays, picking for the chord
 * written. Names are drawn in the reader's notation, left to right whatever the interface's direction, and written in
 * the standard one.
 *
 * @param chord The place's chord in the standard notation, or null for none (a chord to add, a cell holding the one
 *   before it).
 * @param isHeld Whether the place holds the chord before it, Previous chord marked.
 * @param onPicked The chord picked, or null for Previous chord.
 * @param words An annotation's words, the typed field opening on them; null for a chord or none.
 * @param onChosen A suggestion or a typed chord, after which the caller closes the picker.
 * @param onWords Words typed in a chord's place ([TypedChordField]), after which the caller closes the picker; null
 *   where the place takes no words.
 */
@Composable
internal fun ChordPicker(
    chord: String?,
    suggestions: List<String>,
    keys: List<String>,
    notation: ChordNotation,
    canHold: Boolean,
    isHeld: Boolean,
    onPicked: (String?) -> Unit,
    onChosen: (name: String, isTyped: Boolean) -> Unit,
    words: String? = null,
    onWords: ((String) -> Unit)? = null,
) = Column(modifier = Modifier.fillMaxWidth()) {
    val chord = keptWhileClosing(chord)
    val suggestions = keptWhileClosing(suggestions)
    var picks by remember { mutableIntStateOf(0) }
    val onPicked = { picked: String? ->
        picks++
        onPicked(picked)
    }
    AnimatedVisibility(visible = suggestions.isNotEmpty()) {
        Column {
            GroupTitle(text = stringResource(Res.string.backing_bar_suggestions))
            ChipRow(isGroup = false, top = 8.dp) {
                suggestions.forEach { suggestion ->
                    PickerChip(text = chordLabelOf(suggestion, notation), isSelected = false, role = Role.Button) { onChosen(suggestion, false) }
                }
            }
        }
    }
    GroupTitle(text = stringResource(Res.string.backing_bar_build))
    RootChips(chord = chord, keys = keys, notation = notation, canHold = canHold, isHeld = isHeld, onPicked = onPicked)
    AnimatedVisibility(visible = chord != null) {
        // The last chord stays drawn while the rows leave, rather than the rows emptying first.
        val shown = chord ?: return@AnimatedVisibility
        var isBassUnfolded by rememberSaveable { mutableStateOf(bassOf(shown) != null) }
        Column {
            QualityChips(
                chord = shown,
                notation = notation,
                isBassUnfolded = isBassUnfolded,
                onBassUnfolded = { isBassUnfolded = true },
                onPicked = onPicked,
            )
            AnimatedVisibility(visible = isBassUnfolded) {
                BassChips(chord = shown, keys = keys, notation = notation, onPicked = onPicked)
            }
        }
    }
    TypedChordField(notation = notation, picks = picks, words = words, onTyped = { onChosen(it, true) }, onWords = onWords)
}

/** Previous chord where the place can hold, then the twelve roots: a new chord is a major on the root picked. */
@Composable
private fun RootChips(
    chord: String?,
    keys: List<String>,
    notation: ChordNotation,
    canHold: Boolean,
    isHeld: Boolean,
    onPicked: (String?) -> Unit,
) {
    val rootIndex = rootIndexIn(keys, chord).takeUnless { isHeld }
    ChipRow(isGroup = true, top = 8.dp) {
        if (canHold) {
            PickerChip(text = stringResource(Res.string.backing_bar_hold), isSelected = isHeld) { if (!isHeld) onPicked(null) }
        }
        keys.forEachIndexed { index, key ->
            PickerChip(text = chordLabelOf(key, notation), isSelected = index == rootIndex) {
                if (index != rootIndex) onPicked(withRoot(chord, key))
            }
        }
    }
}

/**
 * The qualities of [chord]'s root, the [COMMON_QUALITY_COUNT] most played first and More unfolding the rest, unfolded
 * from the start where the chord's own is among those; Bass, unfolding [BassChips], ends the row while folded.
 */
@Composable
private fun QualityChips(
    chord: String,
    notation: ChordNotation,
    isBassUnfolded: Boolean,
    onBassUnfolded: () -> Unit,
    onPicked: (String?) -> Unit,
) {
    val quality = qualityOf(chord)
    var isUnfolded by rememberSaveable { mutableStateOf(quality in CHORD_PICKER_QUALITIES.drop(COMMON_QUALITY_COUNT)) }
    ChipRow(isGroup = true, top = 8.dp) {
        CHORD_PICKER_QUALITIES.take(if (isUnfolded) CHORD_PICKER_QUALITIES.size else COMMON_QUALITY_COUNT).forEach { choice ->
            PickerChip(text = chordLabelOf(withQuality(chord, choice), notation), isSelected = choice == quality) {
                if (choice != quality) onPicked(withQuality(chord, choice))
            }
        }
        if (!isUnfolded) {
            PickerChip(text = stringResource(Res.string.backing_bar_more), isSelected = false, role = Role.Button) { isUnfolded = true }
        }
        if (!isBassUnfolded) {
            PickerChip(text = stringResource(Res.string.backing_bar_bass), isSelected = false, role = Role.Button, onClick = onBassUnfolded)
        }
    }
}

/** Bass's title over No bass and the twelve roots, for a slash chord. */
@Composable
private fun BassChips(chord: String, keys: List<String>, notation: ChordNotation, onPicked: (String?) -> Unit) = Column {
    val bassIndex = bassIndexIn(keys, chord)
    GroupTitle(text = stringResource(Res.string.backing_bar_bass))
    ChipRow(isGroup = true, top = 8.dp) {
        PickerChip(text = stringResource(Res.string.backing_bar_no_bass), isSelected = bassOf(chord) == null) {
            if (bassOf(chord) != null) onPicked(withBass(chord, null))
        }
        keys.forEachIndexed { index, key ->
            PickerChip(text = chordLabelOf(key, notation), isSelected = index == bassIndex) {
                if (index != bassIndex) onPicked(withBass(chord, key))
            }
        }
    }
}

/** A group's name over its chips, as the bar sheet names its parts. */
@Composable
private fun GroupTitle(text: String) = SettingsSectionTitle(
    text = text,
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipRow(isGroup: Boolean, top: Dp, content: @Composable () -> Unit) = FlowRow(
    modifier = Modifier
        .fillMaxWidth()
        .padding(start = 16.dp, end = 16.dp, top = top)
        .then(if (isGroup) Modifier.selectableGroup() else Modifier),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
) { content() }

@Composable
private fun PickerChip(text: String, isSelected: Boolean, role: Role = Role.RadioButton, onClick: () -> Unit) = SelectableChip(
    isSelected = isSelected,
    role = role,
    onClick = onClick,
) { contentColor ->
    Text(text = text, style = MaterialTheme.typography.labelLarge, color = contentColor)
}

/** The qualities a chart plays most, in the Chords tab's naming: the ones the picker shows before More. */
private val COMMON_QUALITIES = listOf("", "m", "7", "maj7", "m7", "sus2", "sus4", "add9")

private val COMMON_QUALITY_COUNT = COMMON_QUALITIES.size

/** The Chords tab's qualities, the common ones first. */
private val CHORD_PICKER_QUALITIES = COMMON_QUALITIES + (CHORD_LIBRARY_QUALITIES - COMMON_QUALITIES.toSet())
