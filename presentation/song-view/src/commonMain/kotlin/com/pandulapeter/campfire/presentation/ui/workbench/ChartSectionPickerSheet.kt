/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.GridSection
import com.pandulapeter.campfire.presentation.localization.isolatedLeftToRight
import com.pandulapeter.campfire.presentation.localization.joinIsolated
import com.pandulapeter.campfire.presentation.localization.pluralTextResource
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_chart_replace_title
import com.pandulapeter.campfire.presentation.resources.backing_chart_take
import com.pandulapeter.campfire.presentation.resources.backing_pattern_bars
import com.pandulapeter.campfire.presentation.resources.backing_section_passes
import com.pandulapeter.campfire.presentation.resources.songs_artist_and_title
import com.pandulapeter.campfire.presentation.ui.backing.ChartSong
import com.pandulapeter.campfire.presentation.ui.chart.laneChordNameOf
import com.pandulapeter.campfire.presentation.ui.chart.sectionTitleOf
import com.pandulapeter.campfire.presentation.ui.components.bounceScrollableContent
import com.pandulapeter.campfire.presentation.ui.components.checklist.CheckboxListItem
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.BottomSheetConfirmButton
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.DIALOG_CHECKLIST_ROW_INSET
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor

/**
 * Replace…'s second step for a chart of several sections: a checklist of [song]'s sections in the chart's order, all
 * checked, each named as the Backing screen's chord lane names it with its bars, its passes, and its first chords (in
 * [notation]); Take, in the header, hands over the sections checked ([onTaken]), disabled while none is. Stacked over
 * the song list as its local state, so its back, its close, and a press beside it return to the list ([onDismiss]).
 * Breadcrumb: the checklist closed without taking.
 */
@Composable
internal fun ChartSectionPickerSheet(
    song: ChartSong,
    notation: ChordNotation,
    onTaken: (sections: Set<Int>) -> Unit,
    onDismiss: () -> Unit,
) {
    val sections = remember(song.chart) { ChordProGridSections.sectionsOf(song.chart) }
    var leftOut by remember { mutableStateOf(emptySet<Int>()) }
    // A plain holder: nothing is drawn of it, the dismissal only reads it.
    val isTaken = remember { booleanArrayOf(false) }
    CampfireBottomSheet(
        title = stringResource(Res.string.backing_chart_replace_title),
        subtitle = if (song.artist.isBlank()) song.title else textResource(Res.string.songs_artist_and_title, song.artist, song.title),
        actions = { close ->
            BottomSheetConfirmButton(
                enabled = leftOut.size < sections.size,
                onClick = {
                    isTaken[0] = true
                    onTaken(sections.map { it.environment }.filterNot { it in leftOut }.toSet())
                    close()
                },
            ) { Text(stringResource(Res.string.backing_chart_take)) }
        },
        onDismiss = {
            if (!isTaken[0]) println("Backing chart sections closed without taking")
            onDismiss()
        },
    ) { contentPadding ->
        CountAsOverlay()
        val listState = rememberLazyListState()
        LazyColumn(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .bounceScrollableContent(listState)
                .padding(top = 8.dp)
                .fadingTopEdge(listState, sheetContainerColor()),
            contentPadding = contentPadding,
            state = listState,
        ) {
            itemsIndexed(items = sections, key = { _, section -> section.environment }) { index, section ->
                ChartSectionRow(
                    section = section,
                    index = index,
                    notation = notation,
                    isChecked = section.environment !in leftOut,
                    onCheckedChange = { isChecked -> leftOut = if (isChecked) leftOut - section.environment else leftOut + section.environment },
                )
            }
        }
    }
}

/** A section of the checklist: its title as the lane gives it, then its bars, its passes above one, and its first chords. */
@Composable
private fun ChartSectionRow(
    section: GridSection,
    index: Int,
    notation: ChordNotation,
    isChecked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val bars = pluralTextResource(Res.plurals.backing_pattern_bars, section.bars.size, section.bars.size.toString())
    val passes = section.passes?.takeIf { it > 1 }?.let { stringResource(Res.string.backing_section_passes, it).isolatedLeftToRight() }
    val leading = remember(section) { leadingChordsOf(section) }
    val chords = leading.names.takeIf { it.isNotEmpty() }?.let { names ->
        (names.joinToString(" ") { laneChordNameOf(it, notation) } + if (leading.isCut) " …" else "").isolatedLeftToRight()
    }
    CheckboxListItem(
        title = sectionTitleOf(section, index, gridTitle = null),
        description = listOfNotNull(bars, passes, chords).joinIsolated(" · "),
        isChecked = isChecked,
        horizontalInset = DIALOG_CHECKLIST_ROW_INSET,
        onCheckedChange = onCheckedChange,
    )
}

/** The first chords of a section, [isCut] where more follow. */
internal class LeadingChords(val names: List<String>, val isCut: Boolean)

/**
 * The first [LEADING_CHORDS] chord names [section]'s bars play, in order, a name equal to the one before it once: an
 * empty bar, a `%`, and a `.` add none.
 */
internal fun leadingChordsOf(section: GridSection): LeadingChords {
    val names = section.bars.flatMap { it.cells }.flatten().fold(mutableListOf<String>()) { names, name ->
        names.apply { if (lastOrNull() != name) add(name) }
    }
    return LeadingChords(names = names.take(LEADING_CHORDS), isCut = names.size > LEADING_CHORDS)
}

private const val LEADING_CHORDS = 4
