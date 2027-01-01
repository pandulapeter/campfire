/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.ic_chords
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_chord
import com.pandulapeter.campfire.presentation.resources.visual_add
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenuState
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/**
 * The actions of the line typed into or selected on the Visual pane, drawn right under it, where the eyes and the thumb
 * already are, on one line in every window, never wrapping (a wrapped row would take the height a phone's keyboard
 * leaves): Chord, the chord at the caret or a new one there ([onChord]); Add ([AddMenu], [onAdded], the song's [metadata] heading a tune, a
 * picture written after [pictureAfter] from its [pictures] menu);
 * Move up and Move down, the line past the one beside it, into the next part at its part's edge ([onMoved], each enabled
 * where it can go); and More ([LineMoreMenu]: Bold, Italic, and Underline where the words are typed into, [isStyled], Text
 * color and Chord color, [onFormatted], New section from here, [onSectionSplit], Duplicate line, [onDuplicated], and Delete line, [onDeleted]).
 * Chord and Add are named in words where the row has room for both names, else by their icons and tooltips, the names
 * sliding in and out as the window's width changes. Each names its keys where there is a keyboard ([KeyShortcut]).
 */
@Composable
internal fun TypedLineActions(
    modifier: Modifier = Modifier,
    metadata: ChordProMetadata,
    onChord: () -> Unit,
    onAdded: (PartAddition) -> Unit,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoved: (isUp: Boolean) -> Unit,
    onSectionSplit: ((environment: String, label: String?) -> Unit)?,
    onFormatted: (LineFormat) -> Unit,
    isStyled: Boolean,
    onDuplicated: () -> Unit,
    onDeleted: () -> Unit,
    pictureAfter: () -> Int,
    pictures: OverflowMenuState,
) = BoxWithConstraints(modifier = modifier.fillMaxWidth().padding(vertical = 4.dp)) {
    // No action takes the focus, as the Text toolbar's buttons take none: the line's field keeps it, and with it the caret
    // the action works at and the touch keyboard, which would otherwise close under the row on every press.
    val unfocused = Modifier.focusProperties { canFocus = false }
    val chordLabel = stringResource(Res.string.song_editor_insert_chord)
    val addLabel = stringResource(Res.string.visual_add)
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelLarge
    val labelsWidth = remember(chordLabel, addLabel, labelStyle) {
        measurer.measure(chordLabel, labelStyle).size.width + measurer.measure(addLabel, labelStyle).size.width
    }
    val density = LocalDensity.current
    val isLabelled = areLineActionLabelsShown(maxWidth, with(density) { labelsWidth.toDp() })
    Row(horizontalArrangement = Arrangement.spacedBy(ACTION_GAP), verticalAlignment = Alignment.CenterVertically) {
        CampfireTooltip(label = chordLabel.takeUnless { isLabelled }, shortcut = KeyShortcut.ADD_CHORD) {
            LineActionPill(modifier = unfocused, icon = Res.drawable.ic_chords, label = chordLabel, isLabelled = isLabelled, onClick = onChord)
        }
        AddMenu(metadata = metadata, pictureAfter = pictureAfter, onAdded = onAdded, isFocusable = false, isChangeOffered = true, pictures = pictures) { open ->
            CampfireTooltip(label = addLabel.takeUnless { isLabelled }) {
                LineActionPill(modifier = unfocused, icon = Res.drawable.ic_add, label = addLabel, isLabelled = isLabelled, onClick = open)
            }
        }
        LineMoveButton(modifier = unfocused, isUp = true, isEnabled = canMoveUp, shortcut = KeyShortcut.MOVE_LINE_UP, onClick = { onMoved(true) })
        LineMoveButton(modifier = unfocused, isUp = false, isEnabled = canMoveDown, shortcut = KeyShortcut.MOVE_LINE_DOWN, onClick = { onMoved(false) })
        LineMoreMenu(modifier = unfocused, onFormatted = onFormatted, isStyled = isStyled, onSectionSplit = onSectionSplit, onDuplicated = onDuplicated, onDeleted = onDeleted)
    }
}

/**
 * The one action of a line not yet written, Chord ([onChord]), as tall as [TypedLineActions], which take its place once the
 * line is written: everything else they do is done to a written line.
 */
@Composable
internal fun PendingLineActions(modifier: Modifier = Modifier, onChord: () -> Unit) = Row(
    modifier = modifier.padding(vertical = 4.dp).heightIn(min = ICON_BUTTON_ROOM),
    verticalAlignment = Alignment.CenterVertically,
) {
    CampfireTooltip(label = null, shortcut = KeyShortcut.ADD_CHORD) {
        LineActionPill(
            modifier = Modifier.focusProperties { canFocus = false },
            icon = Res.drawable.ic_chords,
            label = stringResource(Res.string.song_editor_insert_chord),
            isLabelled = true,
            onClick = onChord,
        )
    }
}

/**
 * Whether the row of a line's actions, [available] wide, has room for Chord's and Add's names ([labelsWidth] together)
 * beside their icons, with the three icon buttons after them.
 */
internal fun areLineActionLabelsShown(available: Dp, labelsWidth: Dp): Boolean =
    available >= labelsWidth + LABELLED_PILL_ROOM * 2 + ICON_BUTTON_ROOM * 3 + ACTION_GAP * 4

/** A pill of the row, its [label] beside its [icon] while [isLabelled], else the icon alone in a pill as small as an icon button. */
@Composable
private fun LineActionPill(
    modifier: Modifier,
    icon: DrawableResource,
    label: String,
    isLabelled: Boolean,
    onClick: () -> Unit,
) {
    val start by animateDpAsState(if (isLabelled) 16.dp else 11.dp)
    val end by animateDpAsState(if (isLabelled) 24.dp else 11.dp)
    FilledTonalButton(
        modifier = modifier.sizeIn(minWidth = 40.dp),
        onClick = onClick,
        contentPadding = PaddingValues(start = start, end = end),
    ) {
        Icon(modifier = Modifier.size(18.dp), painter = painterResource(icon), contentDescription = label.takeUnless { isLabelled })
        AnimatedVisibility(visible = isLabelled, enter = fadeIn() + expandHorizontally(), exit = fadeOut() + shrinkHorizontally()) {
            Row {
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = label, maxLines = 1)
            }
        }
    }
}

private val ACTION_GAP = 8.dp

/** What a labelled pill takes beside its name: its padding, its icon, and the gap between them. */
private val LABELLED_PILL_ROOM = 66.dp

/** What an icon button of the row takes, its touch target included. */
private val ICON_BUTTON_ROOM = 48.dp
