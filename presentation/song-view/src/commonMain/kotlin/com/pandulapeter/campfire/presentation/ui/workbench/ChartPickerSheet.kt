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

import com.pandulapeter.campfire.presentation.ui.components.SearchHighlightScope
import com.pandulapeter.campfire.presentation.ui.components.SearchableText
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ListItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.localization.isolatedLeftToRight
import com.pandulapeter.campfire.presentation.localization.joinIsolated
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_chart_no_search_results
import com.pandulapeter.campfire.presentation.resources.backing_chart_progressions
import com.pandulapeter.campfire.presentation.resources.backing_chart_progressions_none_for_meter
import com.pandulapeter.campfire.presentation.resources.backing_chart_replace_title
import com.pandulapeter.campfire.presentation.resources.backing_chart_search
import com.pandulapeter.campfire.presentation.resources.backing_chart_song_other_meter
import com.pandulapeter.campfire.presentation.resources.backing_chart_songs_empty
import com.pandulapeter.campfire.presentation.resources.backing_chart_songs_none_for_meter
import com.pandulapeter.campfire.presentation.resources.backing_chart_songs_none_for_meter_only
import com.pandulapeter.campfire.presentation.resources.backing_style_from_songs
import com.pandulapeter.campfire.presentation.resources.song_details_tempo
import com.pandulapeter.campfire.presentation.ui.backing.ChartSong
import com.pandulapeter.campfire.presentation.ui.backing.ChartSongRows
import com.pandulapeter.campfire.presentation.ui.backing.chartSongRowsOf
import com.pandulapeter.campfire.presentation.ui.chart.laneChordNameOf
import com.pandulapeter.campfire.presentation.ui.components.CampfireListItem
import com.pandulapeter.campfire.presentation.ui.components.HideKeyboardWhenScrolledDown
import com.pandulapeter.campfire.presentation.ui.components.ScrollToStartWhenChanged
import com.pandulapeter.campfire.presentation.ui.components.bounceScrollableContent
import com.pandulapeter.campfire.presentation.ui.components.controls.SegmentedChoice
import com.pandulapeter.campfire.presentation.ui.components.fadingVerticalEdges
import com.pandulapeter.campfire.presentation.ui.components.list.listItemAnimation
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import com.pandulapeter.campfire.presentation.ui.components.only
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.DIALOG_CHECKLIST_ROW_INSET
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.SheetFooterFrame
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.retainSheetContentHeight
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import com.pandulapeter.campfire.presentation.ui.stylePicker.StylePickerLine
import com.pandulapeter.campfire.presentation.ui.stylePicker.StyleSearchField

/**
 * Replace…'s sheet, in two tabs pinned at its bottom as the style picker's are ([SheetFooterFrame]): Progressions, the
 * ones Campfire ships ([presets], already in the draft's key), and From songs, the library's songs holding a chord grid
 * ([ChartSong], read by the scan). Each lists first the charts whose every grid is in the meter of the style edited
 * ([timeSignature]), by title, then the others disabled, each naming its meter (a song mixing meters never), under the
 * style picker's search field and in its list's look ([StyleSearchField], [StylePickerLine]): one search kept across
 * the tabs, finding a title or an artist, the caret left out of it, since the sheet is browsed. Each row names the tempo
 * taking it sets. It opens on Progressions, which always has something to take. A chart of one section picked closes the
 * sheet and is taken ([onPicked]); one of several opens [ChartSectionPickerSheet] over the list first, as its local state
 * (the chart held as picked, so a sync changing it meanwhile changes nothing taken), whose back returns here with the
 * search kept and whose Take closes both. A list with none says why in a line. Breadcrumbs: the tab picked from (with
 * the pick), and a sheet closed without a pick.
 *
 * @param presets Null until they are read, and [songs] until they are worked out, so that a line saying none fits never
 *   flashes.
 * @param notation The reader's notation, which the rows' and the checklist's chords are shown in.
 */
@Composable
internal fun ChartPickerSheet(
    presets: List<ChartSong>?,
    songs: List<ChartSong>?,
    timeSignature: TimeSignature,
    notation: ChordNotation,
    normalizeForSearch: (String) -> String,
    onPicked: (song: ChartSong, sections: Set<Int>, isProgression: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    // A plain holder: nothing is drawn of it, the dismissal only reads it.
    val isPicked = remember { booleanArrayOf(false) }
    CampfireBottomSheet(
        title = stringResource(Res.string.backing_chart_replace_title),
        onDismiss = {
            if (!isPicked[0]) println("Backing chart picker closed without a pick")
            onDismiss()
        },
    ) { contentPadding ->
        CountAsOverlay()
        var tab by rememberSaveable { mutableStateOf(ChartPickerTab.PROGRESSIONS) }
        // Kept across the tabs, so that a chart not found in one is looked for in the next by a tap on it.
        var query by rememberSaveable { mutableStateOf("") }
        val sheet = this
        var checking by remember { mutableStateOf<ChartSong?>(null) }
        val keyboard = LocalSoftwareKeyboardController.current
        val focusManager = LocalFocusManager.current
        val take = { song: ChartSong, sections: Set<Int> ->
            isPicked[0] = true
            onPicked(song, sections, tab == ChartPickerTab.PROGRESSIONS)
            sheet.close()
        }
        StyleSearchField(query = query, label = stringResource(Res.string.backing_chart_search), isFocused = false, onQueryChange = { query = it })
        ChartPickerTabs(
            modifier = Modifier.weight(1f, fill = false).retainSheetContentHeight(contentPadding),
            tab = tab,
            contentPadding = contentPadding,
            onTabSelected = { tab = it },
        ) {
            SearchHighlightScope(query = query, normalizeForSearch = normalizeForSearch) {
                ChartList(
                    charts = if (tab == ChartPickerTab.PROGRESSIONS) presets else songs,
                    tab = tab,
                    timeSignature = timeSignature,
                    query = query,
                    notation = notation,
                    normalizeForSearch = normalizeForSearch,
                    contentPadding = contentPadding,
                    onPicked = { song ->
                        if (song.sectionCount < 2) {
                            take(song, setOf(0))
                        } else {
                            // The checklist is a window of its own on Android, so focus moving into it would leave the
                            // search's keyboard up and the checklist padded above it.
                            keyboard?.hide()
                            focusManager.clearFocus()
                            checking = song
                        }
                    },
                )
            }
        }
        checking?.let { song ->
            ChartSectionPickerSheet(
                song = song,
                notation = notation,
                onTaken = { sections -> take(song, sections) },
                onDismiss = { checking = null },
            )
        }
    }
}

private enum class ChartPickerTab {
    PROGRESSIONS,
    FROM_SONGS,
}

/** The open tab's list over the tabs, pinned at the sheet's bottom. */
@Composable
private fun ChartPickerTabs(
    modifier: Modifier,
    tab: ChartPickerTab,
    contentPadding: PaddingValues,
    onTabSelected: (ChartPickerTab) -> Unit,
    content: @Composable () -> Unit,
) = SheetFooterFrame(
    modifier = modifier,
    isFooterShown = true,
    footer = {
        SegmentedChoice(
            modifier = Modifier.padding(contentPadding.only(bottom = true)).padding(top = 8.dp),
            options = listOf(
                ChartPickerTab.PROGRESSIONS to stringResource(Res.string.backing_chart_progressions),
                ChartPickerTab.FROM_SONGS to stringResource(Res.string.backing_style_from_songs),
            ),
            selected = tab,
            onSelected = onTabSelected,
        )
    },
    content = content,
)

@Composable
private fun ChartList(
    charts: List<ChartSong>?,
    tab: ChartPickerTab,
    timeSignature: TimeSignature,
    query: String,
    notation: ChordNotation,
    normalizeForSearch: (String) -> String,
    contentPadding: PaddingValues,
    onPicked: (ChartSong) -> Unit,
) {
    val rows = remember(charts, timeSignature, query, normalizeForSearch) {
        charts?.let { chartSongRowsOf(it, timeSignature, query, normalizeForSearch) }
    }
    val line = rows?.let { chartLineOf(charts, it, tab, query, timeSignature) }
    val listState = rememberLazyListState()
    HideKeyboardWhenScrolledDown(listState)
    ScrollToStartWhenChanged(listState = listState, key = query to tab, contents = rows?.fitting.orEmpty() + rows?.others.orEmpty())
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .bounceScrollableContent(listState)
            .padding(top = 8.dp)
            .fadingVerticalEdges(listState, sheetContainerColor()),
        contentPadding = PaddingValues(bottom = 8.dp),
        state = listState,
    ) {
        if (line != null) {
            item(key = LINE_KEY) { StylePickerLine(modifier = listItemAnimation(listState), text = line) }
        }
        items(items = rows?.fitting.orEmpty(), key = { it.fileName }) { song ->
            ChartRow(modifier = listItemAnimation(listState), song = song, tab = tab, otherMeter = null, notation = notation, onPicked = onPicked)
        }
        items(items = rows?.others.orEmpty(), key = { it.fileName }) { song ->
            ChartRow(modifier = listItemAnimation(listState), song = song, tab = tab, otherMeter = song.meters.single(), notation = notation, onPicked = onPicked)
        }
    }
}

@Composable
private fun chartLineOf(charts: List<ChartSong>?, rows: ChartSongRows, tab: ChartPickerTab, query: String, timeSignature: TimeSignature) = when {
    charts.isNullOrEmpty() -> if (tab == ChartPickerTab.FROM_SONGS) stringResource(Res.string.backing_chart_songs_empty) else null
    rows.fitting.isNotEmpty() -> null
    !rows.hasFitting && rows.others.isNotEmpty() -> stringResource(
        if (tab == ChartPickerTab.PROGRESSIONS) Res.string.backing_chart_progressions_none_for_meter else Res.string.backing_chart_songs_none_for_meter,
        timeSignature.toString(),
    )
    rows.others.isNotEmpty() -> null
    !rows.hasFitting && query.isBlank() -> stringResource(Res.string.backing_chart_songs_none_for_meter_only, timeSignature.toString())
    else -> stringResource(Res.string.backing_chart_no_search_results)
}

/**
 * A chart's row: its title, then what tells it apart (a song's artist, a progression's first chords in the draft's key),
 * the tempo taking it sets, and the meter where it is not the style's.
 */
@Composable
private fun ChartRow(
    modifier: Modifier,
    song: ChartSong,
    tab: ChartPickerTab,
    otherMeter: TimeSignature?,
    notation: ChordNotation,
    onPicked: (ChartSong) -> Unit,
) {
    val chords = if (tab == ChartPickerTab.PROGRESSIONS) {
        remember(song, notation) {
            ChordProGridSections.sectionsOf(song.chart).firstOrNull()?.let(::leadingChordsOf)?.takeIf { it.names.isNotEmpty() }?.let { leading ->
                (leading.names.joinToString(" ") { laneChordNameOf(it, notation) } + if (leading.isCut) " …" else "").isolatedLeftToRight()
            }
        }
    } else {
        song.artist.takeIf { it.isNotBlank() }
    }
    val tempo = stringResource(Res.string.song_details_tempo, song.tempo.toString())
    val meter = otherMeter?.let { stringResource(Res.string.backing_chart_song_other_meter, it.toString()) }
    val supporting = listOfNotNull(chords, tempo, meter).joinIsolated(" · ")
    CampfireListItem(
        modifier = modifier.padding(horizontal = DIALOG_CHECKLIST_ROW_INSET),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { SearchableText(text = song.title, style = nameStyle(song.title)) },
        supportingContent = { SearchableText(text = supporting, searched = if (tab == ChartPickerTab.FROM_SONGS) song.artist else "", style = nameStyle(song.artist)) },
        isEnabled = otherMeter == null,
        onClick = { onPicked(song) },
    )
}

private const val LINE_KEY = "line"
