/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.setlistSongs

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.localization.grouped
import com.pandulapeter.campfire.presentation.ui.components.CampfireListItem
import com.pandulapeter.campfire.presentation.ui.components.bounceScrollableContent
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import com.pandulapeter.campfire.presentation.ui.components.only
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.navigation.Navigator
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.SetlistSlots
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.buildSetlistSlots
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.rememberLibrarySongs
import com.pandulapeter.campfire.presentation.ui.state.LibraryState
import com.pandulapeter.campfire.presentation.ui.state.setlists.setlistBreakText
import com.pandulapeter.campfire.presentation.ui.state.songText.SongTextStore

/**
 * The songs of the setlist being played, opened from its place in the pager bar: the pages of the song details screen
 * under it, numbered as that bar numbers them, with the setlist's breaks and notes, the one on screen marked and in sight. A pick turns to its song
 * (`SetlistJump`) and closes the sheet. It changes nothing of the setlist, so it is the same in read only mode, for an
 * archived setlist, and for a followed one.
 */
@Composable
fun SetlistSongsSheet(
    navigator: Navigator,
    libraryState: LibraryState,
    songTextStore: SongTextStore,
    dialogHost: DialogHost,
    dialog: DialogType.SetlistSongs,
) {
    val onDismiss = { dialogHost.dismissSheet(dialog) }
    val destination = navigator.backStack.lastOrNull { it is CampfireDestination.SongDetails && it.setlistFileName == dialog.setlistFileName } as? CampfireDestination.SongDetails
    if (destination == null) {
        // Its screen closed itself, every song of the setlist gone from the library.
        LaunchedEffect(Unit) { onDismiss() }
        return
    }
    val setlists by libraryState.knownSetlists.collectAsStateWithLifecycle()
    val songLookup by libraryState.songLookup.collectAsStateWithLifecycle()
    val songsBeingRenamed by songTextStore.songsBeingRenamed.collectAsStateWithLifecycle()
    val setlist = setlists.firstOrNull { it.fileName == dialog.setlistFileName }
    val songs = rememberLibrarySongs(destination, songLookup, songsBeingRenamed).orEmpty()
    val slots = remember(setlist, songs) { setlist?.let { buildSetlistSlots(it.entries, it.closingBreaks, songs.map { song -> song.fileName }) } }
    // The one a turn still under way goes to, else the one on screen.
    val currentSongFileName = navigator.setlistJump.request?.takeIf { it.songDetailsId == destination.id }?.songFileName ?: navigator.currentSongFileName(destination)
    CampfireBottomSheet(
        title = setlist?.title.orEmpty(),
        onDismiss = onDismiss,
    ) { contentPadding ->
        val closeSheet = { close() }
        val listState = rememberLazyListState(initialFirstVisibleItemIndex = firstShownRow(slots.rowOf(songs.indexOfFirst { it.fileName == currentSongFileName })))
        LazyColumn(
            modifier = Modifier
                .bounceScrollableContent(listState)
                .weight(1f, fill = false)
                .fadingTopEdge(listState, sheetContainerColor())
                .selectableGroup(),
            state = listState,
            contentPadding = contentPadding.only(bottom = true, extraTop = 8.dp),
        ) {
            songs.forEachIndexed { page, song ->
                items(items = slots?.breaksByPage?.get(page).orEmpty()) { SetlistBreakItem(it) }
                item(key = song.fileName) {
                    SetlistSongItem(
                        song = song,
                        number = (slots?.slotByPage?.get(page) ?: page) + 1,
                        lastNumber = slots?.entryCount ?: songs.size,
                        note = slots?.noteByPage?.get(page).orEmpty(),
                        isCurrent = song.fileName == currentSongFileName,
                        onPicked = {
                            if (song.fileName != currentSongFileName) navigator.setlistJump.turnTo(destination, song.fileName)
                            closeSheet()
                        },
                    )
                }
            }
            items(items = slots?.closingBreaks.orEmpty()) { SetlistBreakItem(it) }
        }
    }
}

/** A song of the setlist after its [number], which takes the room of the setlist's [lastNumber], so that the titles stand in one line. */
@Composable
private fun SetlistSongItem(
    song: Song,
    number: Int,
    lastNumber: Int,
    note: String,
    isCurrent: Boolean,
    onPicked: () -> Unit,
) = CampfireListItem(
    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    leadingContent = {
        Box(contentAlignment = Alignment.CenterEnd) {
            Text(modifier = Modifier.alpha(0f).clearAndSetSemantics {}, text = lastNumber.grouped(), style = MaterialTheme.typography.bodyMedium)
            Text(text = number.grouped(), style = MaterialTheme.typography.bodyMedium)
        }
    },
    headlineContent = { Text(text = song.title, style = nameStyle(song.title, MaterialTheme.typography.bodyLarge)) },
    supportingContent = listOf(song.artist, note).filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }?.let { lines ->
        { Column { lines.forEach { Text(text = it, style = nameStyle(it, MaterialTheme.typography.bodyMedium)) } } }
    },
    isSelected = isCurrent,
    onClick = onPicked,
)

/** A break of the setlist between the songs around it, which there is no going to. */
@Composable
private fun SetlistBreakItem(setlistBreak: Setlist.Break) = Text(
    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
    text = setlistBreakText(setlistBreak),
    style = nameStyle(setlistBreak.title, MaterialTheme.typography.titleSmall),
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

/** The row of the list [page] stands in, after the breaks before it. */
internal fun SetlistSlots?.rowOf(page: Int) = page + this?.breaksByPage?.take(page + 1)?.sumOf { it.size }.let { it ?: 0 }

/** The row the list opens on for the song at [current] (-1 for none): a few before it, so that where the set comes from is seen too. */
internal fun firstShownRow(current: Int) = (current - ROWS_BEFORE_CURRENT).coerceAtLeast(0)

private const val ROWS_BEFORE_CURRENT = 2
