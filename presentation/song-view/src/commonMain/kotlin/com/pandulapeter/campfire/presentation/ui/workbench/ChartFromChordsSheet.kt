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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.grid.NewGridSection
import com.pandulapeter.campfire.chordpro.grid.SungSection
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.localization.pluralTextResource
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_section_untitled
import com.pandulapeter.campfire.presentation.resources.chart_from_chords
import com.pandulapeter.campfire.presentation.resources.backing_count_in_bars
import com.pandulapeter.campfire.presentation.resources.chart_from_chords_bars_per_chord
import com.pandulapeter.campfire.presentation.resources.chart_from_chords_hidden
import com.pandulapeter.campfire.presentation.resources.chart_from_chords_longer
import com.pandulapeter.campfire.presentation.resources.chart_from_chords_shared
import com.pandulapeter.campfire.presentation.resources.chart_from_chords_shorter
import com.pandulapeter.campfire.presentation.resources.chart_from_chords_show
import com.pandulapeter.campfire.presentation.resources.create
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.ic_subtract
import com.pandulapeter.campfire.presentation.resources.song_details_grid_beats
import com.pandulapeter.campfire.presentation.ui.chords.model.shownChordName
import com.pandulapeter.campfire.presentation.ui.components.SwitchListItem
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.controls.SelectableChip
import com.pandulapeter.campfire.presentation.ui.components.controls.Stepper
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.BottomSheetConfirmButton
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import com.pandulapeter.campfire.presentation.ui.sections.sectionKindNames
import com.pandulapeter.campfire.presentation.ui.sections.sungSectionLabelOf
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsMessage
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSectionTitle
import org.jetbrains.compose.resources.painterResource

/**
 * Chart from chords, what the editor's Visual pane offers once on a song with chords but no grid: Show the chart in the song (off by
 * default), then the song's [sections] in the order they are sung, each named as the song names it and with a switch to
 * leave it out, its lines' chords under it, each with a stepper of its length, which starts at the bars per chord picked for
 * the whole sheet (a beat, half a bar, 1, 2, or 4: [ChartFromChordsChoice.beatsPerChordChoices]), counted in the beats of
 * [timeSignature] ([ChartFromChordsChoice.beatsPerBarOf]), so that a chord may last less than a bar. Off, the sections of one chord sequence share one hidden grid, so a section repeating an
 * earlier one's chords says so instead of offering steppers of its own. Create, in the header, hands over the chart: shown,
 * its sections ([ChartFromChordsChoice.chartOf]) and no `sungBy`; hidden, a grid per sequence and the sections each is
 * sung over by ([ChartFromChordsChoice.hiddenChartOf]). Only the header is pinned, the rest scrolls.
 *
 * @param notation The reader's notation, which the chords are shown in; they are written as the song writes them.
 * @param timeSignature The song's, which a chord's beats are counted in.
 */
@Composable
fun ChartFromChordsSheet(
    sections: List<SungSection>,
    notation: ChordNotation,
    timeSignature: TimeSignature,
    onCreate: (chart: List<NewGridSection>, sungBy: List<List<Int>>?, beatsPerChord: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val beatsPerBar = ChartFromChordsChoice.beatsPerBarOf(timeSignature)
    var choice by remember(sections, beatsPerBar) { mutableStateOf(ChartFromChordsChoice(beatsPerBar)) }
    val names = sectionKindNames()
    val labels = remember(sections, names) { sections.map { sungSectionLabelOf(it, names) } }
    val titles = labels.mapIndexed { index, label -> label ?: stringResource(Res.string.backing_section_untitled, index + 1) }
    // Create is handed over once the sheet has slid away, so that it leaves as any sheet does rather than vanishing with
    // the offer it answers.
    var created by remember(sections, beatsPerBar) { mutableStateOf<ChartFromChordsChoice?>(null) }
    CampfireBottomSheet(
        title = stringResource(Res.string.chart_from_chords),
        actions = { close ->
            BottomSheetConfirmButton(
                enabled = choice.leftOut.size < sections.size,
                onClick = {
                    created = choice
                    close()
                },
            ) { Text(stringResource(Res.string.create)) }
        },
        onDismiss = {
            val answer = created
            when {
                answer == null -> onDismiss()
                answer.isShown -> onCreate(answer.chartOf(sections, labels::get), null, answer.beatsPerChord)
                else -> answer.hiddenChartOf(sections, titles::get).let { chart -> onCreate(chart.map { it.first }, chart.map { it.second }, answer.beatsPerChord) }
            }
        },
    ) { contentPadding ->
        CountAsOverlay()
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .fadingTopEdge(scrollState, sheetContainerColor())
                .bounceVerticalScroll(scrollState)
                .padding(contentPadding)
                .padding(bottom = 16.dp),
        ) {
            SwitchListItem(
                title = stringResource(Res.string.chart_from_chords_show),
                description = stringResource(Res.string.chart_from_chords_hidden).takeUnless { choice.isShown },
                isChecked = choice.isShown,
                onCheckedChange = {
                    println(if (it) "Chart from chords: chart shown" else "Chart from chords: chart hidden")
                    choice = choice.copy(isShown = it)
                },
            )
            BarsPerChordChoice(choice = choice, onPicked = { choice = choice.withBeatsPerChord(it) })
            val sharedWith = if (choice.isShown) emptyMap() else choice.sharedWithOf(sections)
            sections.forEachIndexed { index, section ->
                ChartFromChordsSection(
                    title = titles[index],
                    sharedWith = sharedWith[index]?.let(titles::get),
                    section = section,
                    index = index,
                    choice = choice,
                    notation = notation,
                    onChoiceChanged = { choice = it },
                )
            }
        }
    }
}

/** The length every chord starts at, as chips: a beat, half a bar, 1, 2, or 4 bars, as the bar allows. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BarsPerChordChoice(
    choice: ChartFromChordsChoice,
    onPicked: (beats: Int) -> Unit,
) = Column {
    SettingsSectionTitle(text = stringResource(Res.string.chart_from_chords_bars_per_chord))
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        choice.beatsPerChordChoices.forEach { beats ->
            SelectableChip(
                isSelected = beats == choice.beatsPerChord,
                role = Role.RadioButton,
                onClick = {
                    if (beats != choice.beatsPerChord) {
                        println("Chart from chords: $beats beats per chord picked, ${choice.beatsPerBar} to the bar")
                        onPicked(beats)
                    }
                },
            ) { contentColor ->
                Text(text = chordLengthTextOf(beats, choice.beatsPerBar), style = MaterialTheme.typography.labelLarge, color = contentColor)
            }
        }
    }
}

/**
 * A sung section: its switch, then, while it is kept, a row of its chords for each of its lines, or, where it is sung over
 * the bars of an earlier section of the same chords ([sharedWith], that one's title), a line saying so.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChartFromChordsSection(
    title: String,
    sharedWith: String?,
    section: SungSection,
    index: Int,
    choice: ChartFromChordsChoice,
    notation: ChordNotation,
    onChoiceChanged: (ChartFromChordsChoice) -> Unit,
) = Column(modifier = Modifier.padding(top = 8.dp)) {
    val isIncluded = index !in choice.leftOut
    SwitchListItem(
        title = title,
        isChecked = isIncluded,
        onCheckedChange = {
            println(if (it) "Chart from chords: section kept" else "Chart from chords: section left out")
            onChoiceChanged(choice.withSection(index, it))
        },
    )
    AnimatedVisibility(visible = isIncluded && sharedWith != null) {
        SettingsMessage(text = sharedWith?.let { textResource(Res.string.chart_from_chords_shared, it) }.orEmpty())
    }
    AnimatedVisibility(visible = isIncluded && sharedWith == null) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            section.lines.forEachIndexed { line, chords ->
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    chords.forEachIndexed { chord, name ->
                        val place = ChartFromChordsChoice.ChordPlace(section = index, line = line, chord = chord)
                        ChordLength(
                            name = shownChordName(name, notation),
                            beats = choice.beatsOf(place),
                            beatsPerBar = choice.beatsPerBar,
                            isDefault = choice.beatsOf(place) == choice.beatsPerChord,
                            canShorten = choice.canShorten(place),
                            canLengthen = choice.canLengthen(place),
                            onStepped = { steps ->
                                println("Chart from chords: a chord's length stepped")
                                onChoiceChanged(choice.withStepped(place, steps))
                            },
                        )
                    }
                }
            }
        }
    }
}

/**
 * A chord of a line, named, and the stepper of the length it lasts, shown as bars or a share of one
 * ([chordLengthTextOf]) and read out as bars or beats.
 */
@Composable
private fun ChordLength(
    name: String,
    beats: Int,
    beatsPerBar: Int,
    isDefault: Boolean,
    canShorten: Boolean,
    canLengthen: Boolean,
    onStepped: (steps: Int) -> Unit,
) = Row(verticalAlignment = Alignment.CenterVertically) {
    Text(
        modifier = Modifier.widthIn(min = 40.dp).padding(end = 8.dp),
        text = name,
        style = nameStyle(name, MaterialTheme.typography.titleMedium),
    )
    val bars = beats / beatsPerBar
    Stepper(
        value = chordLengthTextOf(beats, beatsPerBar),
        valueDescription = if (beats % beatsPerBar == 0) {
            pluralTextResource(Res.plurals.backing_count_in_bars, bars, bars.toString())
        } else {
            pluralTextResource(Res.plurals.song_details_grid_beats, beats, beats.toString())
        },
        height = 40.dp,
        isDefault = isDefault,
        decreaseIcon = painterResource(Res.drawable.ic_subtract),
        decreaseLabel = textResource(Res.string.chart_from_chords_shorter, name),
        canDecrease = canShorten,
        onDecrease = { onStepped(-1) },
        increaseIcon = painterResource(Res.drawable.ic_add),
        increaseLabel = textResource(Res.string.chart_from_chords_longer, name),
        canIncrease = canLengthen,
        onIncrease = { onStepped(1) },
        resetLabel = null,
        onReset = null,
    )
}
