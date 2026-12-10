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
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_chart_from_song_title
import com.pandulapeter.campfire.presentation.resources.backing_chart_songs_empty
import com.pandulapeter.campfire.presentation.resources.backing_chart_songs_none_for_meter
import com.pandulapeter.campfire.presentation.resources.songs_no_search_results_hint
import com.pandulapeter.campfire.presentation.resources.songs_search
import com.pandulapeter.campfire.presentation.ui.backing.ChartSong
import com.pandulapeter.campfire.presentation.ui.backing.chartSongsMatching
import com.pandulapeter.campfire.presentation.ui.components.CampfireListItem
import com.pandulapeter.campfire.presentation.ui.components.HideKeyboardWhenScrolledDown
import com.pandulapeter.campfire.presentation.ui.components.ScrollToStartWhenChanged
import com.pandulapeter.campfire.presentation.ui.components.bounceScrollableContent
import com.pandulapeter.campfire.presentation.ui.components.fadingVerticalEdges
import com.pandulapeter.campfire.presentation.ui.components.list.listItemAnimation
import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.DIALOG_CHECKLIST_ROW_INSET
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.retainSheetContentHeight
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import com.pandulapeter.campfire.presentation.ui.groovePicker.GroovePickerLine
import com.pandulapeter.campfire.presentation.ui.groovePicker.GrooveSearchField

/**
 * From a song…'s sheet: the library's songs holding a chord grid ([ChartSong], read by the scan) whose every grid is in
 * the meter of the groove edited ([timeSignature]), by title, under the groove picker's search field and in its list's
 * look ([GrooveSearchField], [GroovePickerLine]), the search finding a title or an artist. A song picked closes the sheet
 * and is taken ([onPicked]); a list with none says why in a line. Breadcrumb: a sheet closed without a pick.
 *
 * @param songs Null until they are worked out, so that a line saying none fits never flashes.
 */
@Composable
internal fun ChartSongPickerSheet(
    songs: List<ChartSong>?,
    timeSignature: TimeSignature,
    normalizeForSearch: (String) -> String,
    onPicked: (ChartSong) -> Unit,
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
        GrooveSearchField(query = query, label = stringResource(Res.string.songs_search), isFocused = true, onQueryChange = { query = it })
        ChartSongList(
            modifier = Modifier.weight(1f, fill = false).retainSheetContentHeight(contentPadding),
            songs = songs,
            timeSignature = timeSignature,
            query = query,
            normalizeForSearch = normalizeForSearch,
            contentPadding = contentPadding,
            onPicked = { song ->
                isPicked[0] = true
                onPicked(song)
                sheet.close()
            },
        )
    }
}

/** The songs of the meter the search finds, or the line saying why there are none. */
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
    val fitting = remember(songs, timeSignature) { songs?.filter { it.fits(timeSignature) } }
    val found = remember(fitting, query, normalizeForSearch) { chartSongsMatching(fitting.orEmpty(), query, normalizeForSearch) }
    val listState = rememberLazyListState()
    HideKeyboardWhenScrolledDown(listState)
    ScrollToStartWhenChanged(listState = listState, key = query, contents = found)
    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .bounceScrollableContent(listState)
            .padding(top = 8.dp)
            .fadingVerticalEdges(listState, sheetContainerColor()),
        contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 8.dp),
        state = listState,
    ) {
        if (fitting != null && found.isEmpty()) {
            item(key = LINE_KEY) {
                GroovePickerLine(
                    modifier = listItemAnimation(listState),
                    text = when {
                        songs.isNullOrEmpty() -> stringResource(Res.string.backing_chart_songs_empty)
                        fitting.isEmpty() -> stringResource(Res.string.backing_chart_songs_none_for_meter, timeSignature.toString())
                        else -> stringResource(Res.string.songs_no_search_results_hint)
                    },
                )
            }
        }
        items(items = found, key = { it.fileName }) { song ->
            CampfireListItem(
                modifier = listItemAnimation(listState).padding(horizontal = DIALOG_CHECKLIST_ROW_INSET),
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                headlineContent = { Text(text = song.title, style = nameStyle(song.title)) },
                supportingContent = song.artist.takeIf { it.isNotBlank() }?.let { artist -> { Text(text = artist, style = nameStyle(artist)) } },
                onClick = { onPicked(song) },
            )
        }
    }
}

private const val LINE_KEY = "line"
