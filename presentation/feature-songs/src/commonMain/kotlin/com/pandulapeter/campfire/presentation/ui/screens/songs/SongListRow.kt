/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songs

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.follow.FollowedMark
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.domain.api.library.SongFilter
import com.pandulapeter.campfire.presentation.ui.components.menu.ACTION_BUTTON_OVERLAP
import com.pandulapeter.campfire.presentation.ui.components.menu.ActionsMenuItem
import com.pandulapeter.campfire.presentation.ui.components.labels.LabelsOnEverySong
import com.pandulapeter.campfire.presentation.ui.components.list.ListTopFade
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenuState
import com.pandulapeter.campfire.presentation.ui.components.actions.SetlistAssignmentsButton
import com.pandulapeter.campfire.presentation.ui.components.actions.SongActionHandler
import com.pandulapeter.campfire.presentation.ui.components.actions.SongActions
import com.pandulapeter.campfire.presentation.ui.components.AnimatedContentOnChange
import com.pandulapeter.campfire.presentation.ui.components.songCard.SongCardOptions
import com.pandulapeter.campfire.presentation.ui.components.songCard.SongCardPainters
import com.pandulapeter.campfire.presentation.ui.components.songCard.SongListItem
import com.pandulapeter.campfire.presentation.ui.components.list.fadingUnderListTop
import com.pandulapeter.campfire.presentation.ui.components.menu.rememberOverflowMenuState
import com.pandulapeter.campfire.presentation.ui.rendering.rememberSongCardKey
import com.pandulapeter.campfire.presentation.ui.dialogs.SongEditTarget
import com.pandulapeter.campfire.presentation.ui.playing.PlayingOverridesSnapshot
import com.pandulapeter.campfire.presentation.ui.playing.songPlaybackOf
import com.pandulapeter.campfire.presentation.ui.playing.soundingTransposition
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.navigation.Navigator
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.state.songs.SongSelection
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.presentation.ui.search.LyricsMatch

/**
 * One song of the song list: its card, which opens it, or ticks it in the selection mode, and the menu hanging from it.
 *
 * @param itemKey The row's key in the grid, which a tag or a language tapped on it keeps in place by.
 * A followed song is not part of a selection, whose every action writes to the library: its card is faded and does nothing there.
 *
 * @param isArtistShown False under a header that names the song's artist already ([SongListItem]).
 */
@Composable
internal fun SongListRow(
    songRenderer: SongRenderer,
    songSelection: SongSelection,
    navigator: Navigator,
    dialogHost: DialogHost,
    songActions: SongActionHandler,
    song: Song,
    itemKey: String,
    cardPadding: PaddingValues,
    topFade: ListTopFade,
    playingOverrides: PlayingOverridesSnapshot,
    lyricsMatch: LyricsMatch?,
    cardOptions: SongCardOptions,
    labelsOnEverySong: LabelsOnEverySong,
    isArtistShown: Boolean,
    songFilter: SongFilter,
    isInSetlist: Boolean,
    isShared: Boolean,
    followedMark: FollowedMark?,
    isTicked: Boolean,
    isSelecting: Boolean,
    isPerformanceModeEnabled: Boolean,
    areSetlistsEnabled: Boolean,
    selectMultipleTitle: String,
    painters: SongCardPainters,
    onTagClicked: (itemKey: String, String) -> Unit,
    onLanguageClicked: (itemKey: String, String) -> Unit,
) {
    val isSelectable = !FollowedName.isFollowed(song.fileName)
    val keyboardController = LocalSoftwareKeyboardController.current
    val actionsMenuState = rememberOverflowMenuState()
    // A song opened from the library is transposed, capoed and timed in the preferences, so those are
    // the only values this list knows about: the setlists each hold their own. The key is remembered,
    // since the row is composed again as every scroll starts and ends and it is a whole transposition
    // to work out again.
    val playback = songPlaybackOf(song = song, setlistFileName = null, overrides = playingOverrides)
    val tempo = playback.tempo
    val key = rememberSongCardKey(
        songRenderer = songRenderer,
        song = song,
        transposition = playback.soundingTransposition,
        chordSpelling = cardOptions.chordSpelling,
    )
    SongListItem(
        modifier = Modifier.alpha(if (isSelecting && !isSelectable) UNSELECTABLE_ALPHA else 1f).fadingUnderListTop(fade = topFade, cardShape = MaterialTheme.shapes.medium, cardPadding = cardPadding),
        song = song,
        cardPadding = cardPadding,
        key = key,
        tempo = tempo.bpm.takeIf { cardOptions.isTempoShown },
        lyricsExcerpt = remember(lyricsMatch) { lyricsMatch?.excerpt },
        shouldShowChords = cardOptions.shouldShowChords,
        duration = song.shownDuration?.takeIf { cardOptions.isDurationShown },
        isShared = isShared,
        followedMark = followedMark,
        coverArtUrl = song.coverArtUrl?.takeIf { cardOptions.isCoverArtEnabled },
        labelsOnEverySong = labelsOnEverySong,
        isArtistShown = isArtistShown,
        songFilter = songFilter,
        painters = painters,
        onTagClicked = { onTagClicked(itemKey, it) },
        onLanguageClicked = { onLanguageClicked(itemKey, it) },
        onClick = if (isSelecting) {
            { if (isSelectable) songSelection.toggle(song.fileName) }
        } else {
            {
                keyboardController?.hide()
                navigator.openSong(song)
            }
        },
        // A shortcut to the row's own overflow menu, for a right click and, where holding a row is a
        // natural way to ask for it, a long press: the same menu, hanging from the same button, since
        // the same entries shown two different ways would read as two different things. In
        // performance mode there is nothing to open either way, so a row does nothing but open a song.
        toggleableState = if (isSelecting && isSelectable) ToggleableState(isTicked) else null,
        onContextClick = if (isPerformanceModeEnabled || isSelecting) {
            null
        } else {
            {
                keyboardController?.hide()
                actionsMenuState.open()
            }
        },
        actions = if (isPerformanceModeEnabled) {
            null
        } else {
            {
                SongRowActions(
                    songSelection = songSelection,
                    dialogHost = dialogHost,
                    songActions = songActions,
                    song = song,
                    actionsMenuState = actionsMenuState,
                    isSelecting = isSelecting,
                    isTicked = isTicked,
                    isInSetlist = isInSetlist,
                    areSetlistsEnabled = areSetlistsEnabled,
                    selectMultipleTitle = selectMultipleTitle,
                    painters = painters,
                )
            }
        },
    )
}

/** The star and the menu of a song's card, or, in the selection mode, the box that says whether it is ticked. */
@Composable
private fun SongRowActions(
    songSelection: SongSelection,
    dialogHost: DialogHost,
    songActions: SongActionHandler,
    song: Song,
    actionsMenuState: OverflowMenuState,
    isSelecting: Boolean,
    isTicked: Boolean,
    isInSetlist: Boolean,
    areSetlistsEnabled: Boolean,
    selectMultipleTitle: String,
    painters: SongCardPainters,
) = AnimatedContentOnChange(
    targetState = isSelecting,
    transitionSpec = { fadeIn() togetherWith fadeOut() },
    contentAlignment = Alignment.CenterEnd,
) { isShowingBox ->
    if (isShowingBox) {
        // The card is what ticks it, so the box takes no click of its own; it stands
        // in a touch target's room, where the menu button stood.
        Box(
            modifier = Modifier.size(SELECTION_BOX_SIZE),
            contentAlignment = Alignment.Center,
        ) {
            if (!FollowedName.isFollowed(song.fileName)) Checkbox(checked = isTicked, onCheckedChange = null)
        }
    } else {
        Row(
            horizontalArrangement = Arrangement.spacedBy(-ACTION_BUTTON_OVERLAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // A followed song is in its sender's setlist, and in none of the library's.
            val hasSetlistsButton = areSetlistsEnabled && !FollowedName.isFollowed(song.fileName)
            if (hasSetlistsButton) {
                SetlistAssignmentsButton(
                    actions = songActions,
                    song = song,
                    isInSetlist = isInSetlist,
                    painters = painters,
                )
            }
            SongActions(
                state = actionsMenuState,
                actions = songActions,
                song = song,
                isDeletable = true,
                isDuplicable = true,
                isAfterButton = hasSetlistsButton,
                // After the song's own metadata editors, the row's way into the
                // mode, which starts with this song ticked.
                fileEditItems = {
                    songLabelActions(
                        dialogHost = dialogHost,
                        song = song,
                        target = SongEditTarget.File(song.fileName),
                    ) + ActionsMenuItem(
                        title = selectMultipleTitle,
                        icon = painters.selectSongs,
                        isAlwaysInMenu = true,
                        onClick = { songSelection.start(song.fileName) },
                    )
                },
            )
        }
    }
}

/** How far the card of a song the selection mode cannot tick is faded: still read, and seen to be out of it. */
private const val UNSELECTABLE_ALPHA = 0.5f

/** The room a card's box stands in, which is a touch target's, where the menu button stood. */
private val SELECTION_BOX_SIZE = 48.dp
