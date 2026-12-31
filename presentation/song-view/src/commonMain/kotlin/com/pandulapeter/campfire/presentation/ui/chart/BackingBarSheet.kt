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

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_bar
import com.pandulapeter.campfire.presentation.resources.backing_bar_halves
import com.pandulapeter.campfire.presentation.resources.backing_bar_parts
import com.pandulapeter.campfire.presentation.resources.backing_bar_hold
import com.pandulapeter.campfire.presentation.resources.backing_repeat_bar
import com.pandulapeter.campfire.presentation.ui.components.SwitchListItem
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.controls.SegmentedChoice
import com.pandulapeter.campfire.presentation.ui.components.controls.SelectableChip
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.whileSheetIsOpen
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSectionTitle

/**
 * What a bar of the chord lane opens: how many parts the bar is divided into, its parts to pick one of, whether that one
 * is split in halves, and the chord it holds ([ChordPicker], the song's likely chords there first, Previous chord where
 * one sounds before it, a held half written as `withPart` says), then Repeat bar, closing the sheet over the copy,
 * with Remove in the header while the grid keeps another bar. Nothing to save: every pick is written at once and heard
 * from the next beat, so the close button only closes it; a suggestion or a typed chord also closes it.
 *
 * @param cells The bar's cells as `editableCellsOf` gives them, never empty.
 * @param chordBefore The chord sounding before a cell, which a holding cell split in halves starts from.
 * @param suggestionsOf The chords to offer first for a part, from the chord sounding before it and the one it holds.
 */
@Composable
fun BackingBarSheet(
    number: Int,
    cells: List<List<String>>,
    chordBefore: (cell: Int) -> String?,
    suggestionsOf: (chordBefore: String?, chord: String?) -> List<String>,
    keys: List<String>,
    notation: ChordNotation,
    canRemove: Boolean,
    onCellsChanged: (List<List<String>>) -> Unit,
    onRepeat: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) = CampfireBottomSheet(
    title = stringResource(Res.string.backing_bar, number),
    actions = if (canRemove) {
        { close ->
            SheetRemoveButton(onRemove = onRemove, close = close)
        }
    } else {
        null
    },
    onDismiss = onDismiss,
) { contentPadding ->
    CountAsOverlay()
    val sheet = this
    val whileOpen = whileSheetIsOpen()
    val scrollState = rememberScrollState()
    var picked by remember { mutableStateOf(BarPart(cell = 0, part = 0)) }
    val selected = picked.within(cells)
    val parts = cells[selected.cell]
    Column(
        modifier = Modifier
            .weight(1f, fill = false)
            .fillMaxWidth()
            .fadingTopEdge(scrollState, sheetContainerColor())
            .bounceVerticalScroll(scrollState)
            .padding(contentPadding)
            .padding(bottom = 16.dp),
    ) {
        SettingsSectionTitle(text = stringResource(Res.string.backing_bar_parts))
        SegmentedChoice(
            options = partCountsOf(cells.size).map { count -> count to count.toString() },
            selected = cells.size,
            onSelected = { count ->
                whileOpen {
                    println("Backing bar divided into $count parts")
                    onCellsChanged(cells.resized(count))
                }
            },
        )
        BarParts(
            cells = cells,
            selected = selected,
            notation = notation,
            onSelected = { picked = it },
        )
        SwitchListItem(
            title = stringResource(Res.string.backing_bar_halves),
            isChecked = parts.size > 1,
            isEnabled = parts.size > 1 || parts.isNotEmpty() || chordBefore(selected.cell) != null,
            onCheckedChange = { isHalved ->
                whileOpen {
                    println(if (isHalved) "Backing bar part halved" else "Backing bar part joined")
                    onCellsChanged(if (isHalved) cells.withCellHalved(selected.cell, chordBefore(selected.cell)) else cells.withCellJoined(selected.cell))
                    picked = selected.copy(part = if (isHalved) 1 else 0)
                }
            },
        )
        val chord = parts.getOrNull(selected.part)
        val before = if (selected.part > 0) parts[selected.part - 1] else chordBefore(selected.cell)
        val pickChord = { picked: String?, how: String ->
            println(if (picked == null) "Backing bar chord picked: hold" else "Backing bar chord picked$how")
            onCellsChanged(cells.withPart(selected.cell, selected.part, picked, chordBefore(selected.cell)))
        }
        ChordPicker(
            chord = chord,
            suggestions = remember(before, chord) { suggestionsOf(before, chord) },
            keys = keys,
            notation = notation,
            canHold = parts.size <= 1 || before != null,
            isHeld = chord == null || (parts.size > 1 && chord == before),
            onPicked = { picked -> whileOpen { pickChord(picked, "") } },
            onChosen = { picked, isTyped ->
                whileOpen {
                    pickChord(picked, if (isTyped) ": typed" else ": suggested")
                    sheet.close()
                }
            },
        )
        FilledTonalButton(
            modifier = Modifier.padding(start = 16.dp, top = 16.dp),
            onClick = {
                whileOpen {
                    onRepeat()
                    sheet.close()
                }
            },
        ) { Text(stringResource(Res.string.backing_repeat_bar)) }
    }
}

/**
 * The bar's parts in the order they are played, from the left in every language as on the lane, a cell split in halves as
 * two, the one being picked for selected.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BarParts(
    cells: List<List<String>>,
    selected: BarPart,
    notation: ChordNotation,
    onSelected: (BarPart) -> Unit,
) {
    val held = stringResource(Res.string.backing_bar_hold)
    // In their own order, but at the side the rest of the sheet starts at.
    val alignment = if (LocalLayoutDirection.current == LayoutDirection.Rtl) Alignment.End else Alignment.Start
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        FlowRow(
            modifier = Modifier.fillMaxWidth().animateContentSize().padding(start = 16.dp, end = 16.dp, top = 16.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, alignment),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            cells.forEachIndexed { cell, parts ->
                parts.ifEmpty { listOf(null) }.forEachIndexed { part, chord ->
                    val name = chord?.let { chordLabelOf(it, notation) } ?: HOLD_MARK
                    SelectableChip(
                        modifier = if (chord == null) Modifier.semantics { contentDescription = held } else Modifier,
                        isSelected = selected == BarPart(cell, part),
                        role = Role.RadioButton,
                        onClick = { onSelected(BarPart(cell, part)) },
                    ) { contentColor ->
                        Text(text = name, style = MaterialTheme.typography.labelLarge, color = contentColor)
                    }
                }
            }
        }
    }
}

/** The part of a bar picked in its sheet: the cell, and the half of it (0 for a whole one). */
private data class BarPart(val cell: Int, val part: Int) {

    /** This part where [cells] still has it, else the nearest that does: an edit can take a cell or a half away. */
    fun within(cells: List<List<String>>): BarPart {
        val cell = cell.coerceIn(cells.indices)
        return BarPart(cell = cell, part = part.coerceIn(0, maxOf(0, cells[cell].size - 1)))
    }
}

/** The counts of parts offered: one to four, and the bar's own where it is written in more. */
private fun partCountsOf(count: Int) = (PART_COUNTS + count).distinct().sorted()

private val PART_COUNTS = listOf(1, 2, 3, 4)
