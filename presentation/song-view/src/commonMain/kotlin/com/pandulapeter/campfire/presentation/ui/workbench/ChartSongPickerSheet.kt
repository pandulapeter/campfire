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

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Text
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
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.localization.joinIsolated
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_chart_from_song_title
import com.pandulapeter.campfire.presentation.resources.backing_chart_song_other_meter
import com.pandulapeter.campfire.presentation.resources.backing_chart_songs_empty
import com.pandulapeter.campfire.presentation.resources.backing_chart_songs_none_for_meter
import com.pandulapeter.campfire.presentation.resources.backing_chart_songs_none_for_meter_only
import com.pandulapeter.campfire.presentation.resources.songs_no_search_results_hint
import com.pandulapeter.campfire.presentation.resources.songs_search
import com.pandulapeter.campfire.presentation.ui.backing.ChartSong
import com.pandulapeter.campfire.presentation.ui.backing.ChartSongRows
import com.pandulapeter.campfire.presentation.ui.backing.chartSongRowsOf
import com.pandulapeter.campfire.presentation.ui.components.CampfireListItem
import com.pandulapeter.campfire.presentation.ui.components.HideKeyboardWhenScrolledDown
import com.pandulapeter.campfire.presentation.ui.components.ScrollToStartWhenChanged
import com.pandulapeter.campfire.presentation.ui.components.bounceScrollableContent
import com.pandulapeter.campfire.presentation.ui.components.fadingVerticalEdges
import com.pandulapeter.campfire.presentation.ui.components.list.listItemAnimation
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.DIALOG_CHECKLIST_ROW_INSET
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.retainSheetContentHeight
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import com.pandulapeter.campfire.presentation.ui.groovePicker.GroovePickerLine
import com.pandulapeter.campfire.presentation.ui.groovePicker.GrooveSearchField

/**
 * From a song…'s sheet: the library's songs holding a chord grid ([ChartSong], read by the scan) whose every grid is in
 * the meter of the groove edited ([timeSignature]), by title, under the groove picker's search field and in its list's
 * look ([GrooveSearchField], [GroovePickerLine]), the search finding a title or an artist. A song of one section picked
 * closes the sheet and is taken ([onPicked]); one of several opens [ChartSectionPickerSheet] over the list first, as its
 * local state (the song held as picked, so a sync changing it meanwhile changes nothing taken), whose back returns here
 * with the search kept and whose Take closes both. A list with none says why in a line. Breadcrumb: a sheet closed
 * without a pick.
 *
 * @param songs Null until they are worked out, so that a line saying none fits never flashes.
 * @param notation The reader's notation, which the checklist's chords are shown in.
 */
@Composable
internal fun ChartSongPickerSheet(
    songs: List<ChartSong>?,
    timeSignature: TimeSignature,
    notation: ChordNotation,
    normalizeForSearch: (String) -> String,
    onPicked: (song: ChartSong, sections: Set<Int>) -> Unit,
    onDismiss: () -> Unit,
) {
    // A plain holder: nothing is drawn of it, the dismissal only reads it.
    val isPicked = remember { booleanArrayOf(false) }
    CampfireBottomSheet(
        title = stringResource(Res.string.backing_chart_from_song_title),
        onDismiss = {
            if (!isPicked[0]) println("Backing chart song picker closed without a pick")
            onDismiss()
        },
    ) { contentPadding ->
        CountAsOverlay()
        var query by rememberSaveable { mutableStateOf("") }
        val sheet = this
        var checking by remember { mutableStateOf<ChartSong?>(null) }
        val keyboard = LocalSoftwareKeyboardController.current
        val focusManager = LocalFocusManager.current
        val take = { song: ChartSong, sections: Set<Int> ->
            isPicked[0] = true
            onPicked(song, sections)
            sheet.close()
        }
        GrooveSearchField(query = query, label = stringResource(Res.string.songs_search), isFocused = true, onQueryChange = { query = it })
        ChartSongList(
            modifier = Modifier.weight(1f, fill = false).retainSheetContentHeight(contentPadding),
            songs = songs,
            timeSignature = timeSignature,
            query = query,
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

/**
 * The songs of the meter the search finds, then those of another meter, disabled and naming it, and the line saying why
 * none can be taken where none the search finds fits ([chartSongLineOf]).
 */
@Composable
private fun ChartSongList(
    modifier: Modifier,
    songs: List<ChartSong>?,
    timeSignature: TimeSignature,
    query: String,
    normalizeForSearch: (String) -> String,
    contentPadding: PaddingValues,
    onPicked: (ChartSong) -> Unit,
) {
    val rows = remember(songs, timeSignature, query, normalizeForSearch) {
        songs?.let { chartSongRowsOf(it, timeSignature, query, normalizeForSearch) }
    }
    val line = rows?.let { chartSongLineOf(songs, it, query, timeSignature) }
    val listState = rememberLazyListState()
    HideKeyboardWhenScrolledDown(listState)
    ScrollToStartWhenChanged(listState = listState, key = query, contents = rows?.fitting.orEmpty() + rows?.others.orEmpty())
    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .bounceScrollableContent(listState)
            .padding(top = 8.dp)
            .fadingVerticalEdges(listState, sheetContainerColor()),
        contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 8.dp),
        state = listState,
    ) {
        if (line != null) {
            item(key = LINE_KEY) { GroovePickerLine(modifier = listItemAnimation(listState), text = line) }
        }
        items(items = rows?.fitting.orEmpty(), key = { it.fileName }) { song ->
            ChartSongRow(modifier = listItemAnimation(listState), song = song, otherMeter = null, onPicked = onPicked)
        }
        items(items = rows?.others.orEmpty(), key = { it.fileName }) { song ->
            ChartSongRow(modifier = listItemAnimation(listState), song = song, otherMeter = song.meters.single(), onPicked = onPicked)
        }
    }
}

/**
 * The line over From a song…'s rows: none in the library, none of the meter (with a word on the time signature where
 * other meters' rows stand under it), none the search finds, or nothing where rows say it all.
 */
@Composable
private fun chartSongLineOf(songs: List<ChartSong>?, rows: ChartSongRows, query: String, timeSignature: TimeSignature) = when {
    songs.isNullOrEmpty() -> stringResource(Res.string.backing_chart_songs_empty)
    rows.fitting.isNotEmpty() -> null
    !rows.hasFitting && rows.others.isNotEmpty() -> stringResource(Res.string.backing_chart_songs_none_for_meter, timeSignature.toString())
    rows.others.isNotEmpty() -> null
    !rows.hasFitting && query.isBlank() -> stringResource(Res.string.backing_chart_songs_none_for_meter_only, timeSignature.toString())
    else -> stringResource(Res.string.songs_no_search_results_hint)
}

/** A song of From a song…: taken by a press, or, in [otherMeter], disabled and naming that meter after its artist. */
@Composable
private fun ChartSongRow(
    modifier: Modifier,
    song: ChartSong,
    otherMeter: TimeSignature?,
    onPicked: (ChartSong) -> Unit,
) {
    val meter = otherMeter?.let { stringResource(Res.string.backing_chart_song_other_meter, it.toString()) }
    val supporting = listOfNotNull(song.artist.takeIf { it.isNotBlank() }, meter).joinIsolated(" · ").takeIf { it.isNotEmpty() }
    CampfireListItem(
        modifier = modifier.padding(horizontal = DIALOG_CHECKLIST_ROW_INSET),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text(text = song.title, style = nameStyle(song.title)) },
        supportingContent = supporting?.let { text -> { Text(text = text, style = nameStyle(song.artist)) } },
        isEnabled = otherMeter == null,
        onClick = { onPicked(song) },
    )
}

private const val LINE_KEY = "line"
