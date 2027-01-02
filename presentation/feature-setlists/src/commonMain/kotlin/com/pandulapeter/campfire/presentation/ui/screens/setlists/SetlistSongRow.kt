/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.setlists

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.Dp
import com.pandulapeter.campfire.presentation.ui.components.actions.SongActionHandler
import com.pandulapeter.campfire.presentation.ui.components.labels.LabelsOnEverySong
import com.pandulapeter.campfire.presentation.ui.components.list.ListTopFade
import com.pandulapeter.campfire.presentation.ui.components.menu.rememberOverflowMenuState
import com.pandulapeter.campfire.presentation.ui.components.songCard.SongCardOptions
import com.pandulapeter.campfire.presentation.ui.components.songCard.SongListItem
import com.pandulapeter.campfire.presentation.ui.components.songCard.draggedListItemContainerColor
import com.pandulapeter.campfire.presentation.ui.components.songCard.songCardNumberDigits
import com.pandulapeter.campfire.presentation.ui.components.songCard.songCardPadding
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.navigation.Navigator
import com.pandulapeter.campfire.presentation.ui.playing.PlayingOverridesSnapshot
import com.pandulapeter.campfire.presentation.ui.playing.songPlaybackOf
import com.pandulapeter.campfire.presentation.ui.playing.soundingTransposition
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.rendering.rememberSongCardKey
import com.pandulapeter.campfire.presentation.ui.state.setlists.SetlistWithSongs
import com.pandulapeter.campfire.presentation.ui.state.setlists.SetlistsController

/**
 * One song of a setlist on the setlists screen, its card numbered by the place the row sits in, lifted and moved by
 * [reorder] while the setlist is in its reorder mode.
 *
 * @param contentAlpha The fade of the setlist's songs as it folds away or opens ([SetlistFolding]), read while drawn.
 * @param isLastRow Whether the row is the last of its setlist, which leaves it no step down.
 * @param itemIds The setlist's rows in the order the rows are drawn in, which a step up or down moves this one in;
 * read only when a step is taken, so that a move of another row, which changes the order, is not a new parameter here.
 */
@Composable
internal fun LazyGridItemScope.SetlistSongRow(
    setlistsController: SetlistsController,
    songRenderer: SongRenderer,
    dialogHost: DialogHost,
    navigator: Navigator,
    songActions: SongActionHandler,
    setlistWithSongs: SetlistWithSongs,
    row: SetlistRow.Song,
    rowIndex: Int,
    isLastRow: Boolean,
    itemIds: () -> List<String>,
    columnCount: Int,
    listState: LazyGridState,
    hasLoadedLibrary: Boolean,
    topFade: ListTopFade,
    isReordering: Boolean,
    reorderingSetlistFileName: String?,
    isPerformanceModeEnabled: Boolean,
    playingOverrides: PlayingOverridesSnapshot,
    cardOptions: SongCardOptions,
    labelsOnEverySong: LabelsOnEverySong,
    reorder: SetlistReorder,
    contentAlpha: () -> Float,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val entry = row.entry
    val key = SetlistItemKey(setlistFileName = setlistWithSongs.setlist.fileName, itemId = row.id)
    val canMove = !isPerformanceModeEnabled && setlistWithSongs.canReorder
    val isReorderable = canMove && isReordering && reorderingSetlistFileName == setlistWithSongs.setlist.fileName
    // Above the branch below, which composes the row anew whenever reorder mode starts or ends: a
    // visibility composed anew starts where its target is, so the grip would appear and vanish in one
    // frame. A row that scrolls in while the mode is on starts with its grip already there, which is
    // the list being shown rather than changed.
    val handleVisibility = remember { MutableTransitionState(isReorderable) }.apply { targetState = isReorderable }
    // Above the branch too, so that a menu opened by a long press or a right click is the one the
    // row's button still holds after the row is composed anew.
    val actionsMenuState = rememberOverflowMenuState()
    val hasActions = !isPerformanceModeEnabled && (!setlistWithSongs.isContentLocked || entry is SetlistWithSongs.Entry.Present)
    // The songs screen's shortcut to the row's own overflow menu. In reorder mode a long press lifts
    // the row instead, which is what a long press on a row of the setlist being reordered has to do.
    val onContextClick: (() -> Unit)? = if (!hasActions || isReorderable) {
        null
    } else {
        {
            keyboardController?.hide()
            actionsMenuState.open()
        }
    }
    val moves = rememberSetlistRowMoves(
        setlistsController = setlistsController,
        reorder = reorder,
        setlistFileName = setlistWithSongs.setlist.fileName,
        rowIndex = rowIndex,
        isLastRow = isLastRow,
        itemIds = itemIds,
        canMove = canMove,
        isReorderable = isReorderable,
    )
    // The setlist's own transposition and capo for this song, which is why the same song can be
    // listed in one key here and in another one two setlists down. Remembered as on the songs
    // screen, and above the branch below so that reorder mode starting or ending does not work it
    // out again: the row is composed again as every scroll starts and ends, and it is a whole
    // transposition to work out.
    val renderedKey = (entry as? SetlistWithSongs.Entry.Present)?.let { present ->
        val playback = songPlaybackOf(song = present.song, setlistFileName = setlistWithSongs.setlist.fileName, overrides = playingOverrides)
        rememberSongCardKey(songRenderer, present.song, playback.soundingTransposition, cardOptions.chordSpelling)
    }
    val cardPadding = songCardPadding(row.gridIndex, columnCount)
    SetlistRowFrame(
        key = key,
        setlistFileName = setlistWithSongs.setlist.fileName,
        isReordering = isReordering,
        isReorderable = isReorderable,
        listState = listState,
        hasLoadedLibrary = hasLoadedLibrary,
        topFade = topFade,
        cardPadding = cardPadding,
        reorder = reorder,
        moves = moves,
        contentAlpha = contentAlpha,
    ) { card ->
        SetlistEntryCard(
            modifier = card.modifier,
            navigator = navigator,
            setlistWithSongs = setlistWithSongs,
            row = row,
            cardPadding = cardPadding,
            renderedKey = renderedKey,
            playingOverrides = playingOverrides,
            cardOptions = cardOptions,
            labelsOnEverySong = labelsOnEverySong,
            containerColor = if (isReordering) draggedListItemContainerColor(card.isLifted) else MaterialTheme.colorScheme.surfaceContainerLow,
            elevation = card.elevation,
            onContextClick = onContextClick,
            // Keep the overflow button available on touch platforms too, including while a
            // long press belongs to reordering rather than the song's actions.
            actions = if (isPerformanceModeEnabled) null else {
                {
                    SetlistRowActions(hasActions = hasActions, handleVisibility = handleVisibility, handleModifier = card.handleModifier) {
                        SetlistEntryActions(
                            state = actionsMenuState,
                            dialogHost = dialogHost,
                            songActions = songActions,
                            entry = entry,
                            note = row.note,
                            setlistFileName = setlistWithSongs.setlist.fileName,
                            isContentLocked = setlistWithSongs.isContentLocked,
                            moves = moves,
                        )
                    }
                }
            },
        )
    }
}

/** A setlist row's card: the song, or the place of one the library no longer has. */
@Composable
private fun SetlistEntryCard(
    modifier: Modifier,
    navigator: Navigator,
    setlistWithSongs: SetlistWithSongs,
    row: SetlistRow.Song,
    cardPadding: PaddingValues,
    renderedKey: String?,
    playingOverrides: PlayingOverridesSnapshot,
    cardOptions: SongCardOptions,
    labelsOnEverySong: LabelsOnEverySong,
    containerColor: Color,
    elevation: Dp,
    onContextClick: (() -> Unit)?,
    actions: (@Composable () -> Unit)?,
) = when (val entry = row.entry) {
    is SetlistWithSongs.Entry.Present -> {
        val setlistFileName = setlistWithSongs.setlist.fileName
        SongListItem(
            modifier = modifier,
            song = entry.song,
            index = row.index,
            indexDigits = songCardNumberDigits(setlistWithSongs.entries.size),
            cardPadding = cardPadding,
            key = renderedKey,
            // And the setlist's own tempo, for the same reason.
            tempo = songPlaybackOf(
                song = entry.song,
                setlistFileName = setlistFileName,
                overrides = playingOverrides,
            ).tempo.bpm.takeIf { cardOptions.isTempoShown },
            shouldShowChords = cardOptions.shouldShowChords,
            duration = entry.song.shownDuration?.takeIf { cardOptions.isDurationShown },
            coverArtUrl = entry.song.coverArtUrl?.takeIf { cardOptions.isCoverArtEnabled },
            labelsOnEverySong = labelsOnEverySong,
            shouldShowLabels = false,
            placeNote = row.note,
            containerColor = containerColor,
            shadowElevation = elevation,
            onClick = { navigator.openSongInSetlist(setlistWithSongs, entry.song) },
            onContextClick = onContextClick,
            actions = actions,
        )
    }

    // Nothing to open, but it still takes its place in the order and can be removed.
    is SetlistWithSongs.Entry.Missing -> MissingSongListItem(
        modifier = modifier,
        index = row.index,
        indexDigits = songCardNumberDigits(setlistWithSongs.entries.size),
        songFileName = entry.songFileName,
        note = row.note,
        cardPadding = cardPadding,
        containerColor = containerColor,
        shadowElevation = elevation,
        onContextClick = onContextClick,
        actions = actions,
    )
}
