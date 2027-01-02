/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.lookup

import com.pandulapeter.campfire.presentation.ui.components.RemoveButton
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsUnsavedForm
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.SongEditTarget
import com.pandulapeter.campfire.presentation.ui.dialogs.rememberSingleConfirmation
import com.pandulapeter.campfire.presentation.ui.dialogs.songLabel
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.BottomSheetConfirmButton
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.LocalIsSheetClosing
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.edit.ChordProCoverArt
import com.pandulapeter.campfire.data.model.catalogue.CoverArtQuery
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.cover_art_address_mode
import com.pandulapeter.campfire.presentation.resources.cover_art_search
import com.pandulapeter.campfire.presentation.resources.cover_art_search_remove
import com.pandulapeter.campfire.presentation.resources.done
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_details_change_cover_art
import com.pandulapeter.campfire.presentation.resources.song_details_set_cover_art
import com.pandulapeter.campfire.presentation.ui.state.online.CoverArtSearchController
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.components.controls.SegmentedChoice
import com.pandulapeter.campfire.presentation.ui.components.interfaceWindowSize
import kotlinx.coroutines.Deferred

/**
 * The cover search: the song's artist, album and title as fields, and under them the records MusicBrainz and iTunes
 * know by those, each with its front cover, one of which is made the song's cover by Save. The other tab takes the
 * address of an image instead, for a cover neither catalogue has.
 *
 * The search is asked by the view model as the sheet is put up, with the fields as the file fills them, and after that
 * only when it is asked for — the keyboard's search key or the button — never per keystroke, since MusicBrainz allows
 * one request a second from the whole app. Its state is the view model's (`CoverArtSearchController.coverArtSearch`), so that
 * it outlives the Android activity being recreated, and goes with the sheet.
 *
 * The sheet opens at its full height whatever it holds, since what it holds changes after it has opened: a sheet that
 * grew from a line saying the search is running to a grid of covers moved while it was still sliding up, and again
 * with every catalogue that answered.
 *
 * A record can be chosen only once its thumbnail has loaded, or Save would write an address nobody has seen, and one
 * whose thumbnail does not load is taken off the grid rather than left as an empty square: the archive only says that a
 * record has no cover by answering its address with nothing. A new search gives every record back its place and asks every thumbnail again, since
 * the repository forgets the addresses it could not reach when a search starts, while a record really without a cover
 * is answered at once from its memory and drops out again.
 */
@Composable
fun CoverArtSearchSheet(
    coverArtSearchController: CoverArtSearchController,
    dialogHost: DialogHost,
    setSongCoverArt: (target: SongEditTarget, url: String?) -> Deferred<Boolean>?,
    dialog: DialogType.CoverArtSearch,
) {
    val searchState by coverArtSearchController.coverArtSearch.collectAsStateWithLifecycle()
    val initialQuery = remember(dialog.song.fileName) { coverArtSearchController.coverArtQueryOf(song = dialog.song, target = dialog.target) }
    var mode by rememberSaveable { mutableStateOf(CoverArtSheetMode.SEARCH) }
    var artist by rememberSaveable { mutableStateOf(initialQuery.artist) }
    var album by rememberSaveable { mutableStateOf(initialQuery.album) }
    var title by rememberSaveable { mutableStateOf(initialQuery.title) }
    var address by rememberSaveable { mutableStateOf(dialog.song.coverArtUrl.orEmpty()) }
    var selectedUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var unavailableKeys by rememberSaveable { mutableStateOf(emptySet<String>()) }
    var unreachableKeys by rememberSaveable { mutableStateOf(emptySet<String>()) }
    // Saved like the selection it vouches for, and kept across searches: a thumbnail that has loaded is in Coil's
    // memory and draws again at once.
    var loadedUrls by rememberSaveable { mutableStateOf(emptySet<String>()) }
    val confirmOnce = rememberSingleConfirmation()
    val query = CoverArtQuery(artist = artist, album = album, title = title)
    val usableAddress = ChordProCoverArt.usableUrl(address)
    val pickedUrl = when (mode) {
        CoverArtSheetMode.SEARCH -> selectedUrl
        CoverArtSheetMode.ADDRESS -> usableAddress
    }
    CountAsUnsavedForm((selectedUrl != null || address.trim() != dialog.song.coverArtUrl.orEmpty().trim()) && !confirmOnce.isConfirmed)
    CampfireBottomSheet(
        title = stringResource(if (dialog.song.coverArtUrl == null) Res.string.song_details_set_cover_art else Res.string.song_details_change_cover_art),
        subtitle = songLabel(dialog.song),
        sheetMaxWidth = SHEET_MAX_WIDTH,
        confirmation = confirmOnce,
        actions = { close ->
            CoverArtSearchActions(
                target = dialog.target,
                canRemove = dialog.song.coverArtUrl != null,
                canSave = pickedUrl != null && pickedUrl != dialog.song.coverArtUrl && (mode == CoverArtSheetMode.ADDRESS || pickedUrl in loadedUrls),
                onRemove = { dialogHost.showDialog(DialogType.RemoveSongCoverArt(song = dialog.song, target = dialog.target)) },
                onSave = { confirmOnce(close) { setSongCoverArt(dialog.target, pickedUrl) } },
            )
        },
        onDismiss = { dialogHost.dismissSheet(dialog) },
    ) { contentPadding ->
        val keyboardController = LocalSoftwareKeyboardController.current
        val search = {
            keyboardController?.hide()
            selectedUrl = null
            // A new search asks every thumbnail again, since the repository forgets the addresses it could not reach when a
            // search starts, while a record really without a cover is answered at once from its memory and drops out again.
            unavailableKeys = emptySet()
            unreachableKeys = emptySet()
            coverArtSearchController.searchCoverArt(query)
        }
        val pinFields = areFieldsPinned()
        val modeControls: @Composable () -> Unit = {
            SegmentedChoice(
                modifier = Modifier.padding(top = if (pinFields) 8.dp else 0.dp),
                shouldApplyPadding = pinFields,
                options = listOf(
                    CoverArtSheetMode.SEARCH to stringResource(Res.string.cover_art_search),
                    CoverArtSheetMode.ADDRESS to stringResource(Res.string.cover_art_address_mode),
                ),
                selected = mode,
                onSelected = {
                    keyboardController?.hide()
                    mode = it
                },
            )
        }
        if (pinFields) modeControls()
        AnimatedContent(
            modifier = Modifier.weight(1f),
            targetState = mode,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
        ) { currentMode ->
            when (currentMode) {
                CoverArtSheetMode.SEARCH -> CoverArtResults(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = contentPadding,
                    pinFields = pinFields,
                    scrollingControls = modeControls.takeUnless { pinFields },
                    state = searchState,
                    unavailableKeys = unavailableKeys,
                    unreachableKeys = unreachableKeys,
                    loadedUrls = loadedUrls,
                    selectedUrl = selectedUrl,
                    onSelected = { selectedUrl = it.coverArtUrl.takeUnless { url -> url == selectedUrl } },
                    onLoaded = { candidate -> loadedUrls += candidate.coverArtUrl },
                    onUnavailable = { candidate, isUnreachable ->
                        unavailableKeys += candidate.key
                        if (isUnreachable) {
                            unreachableKeys += candidate.key
                        }
                        if (candidate.coverArtUrl == selectedUrl) {
                            selectedUrl = null
                        }
                    },
                    onRetry = search,
                ) {
                    CatalogueQueryFields(
                        artist = artist,
                        album = album,
                        title = title,
                        onArtistChange = { artist = it },
                        onAlbumChange = { album = it },
                        onTitleChange = { title = it },
                        canSearch = query.isSearchable,
                        onSearch = search,
                    )
                }

                CoverArtSheetMode.ADDRESS -> CoverArtAddress(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = contentPadding,
                    pinFields = pinFields,
                    scrollingControls = modeControls.takeUnless { pinFields },
                    address = address,
                    usableAddress = usableAddress,
                    onAddressChange = { address = it },
                    onDone = { keyboardController?.hide() },
                )
            }
        }
    }
}

/**
 * Whether the fields stay over the covers rather than scrolling with them. Chosen from the window, not the space above the
 * keyboard. Moving a focused field between the pinned area and a lazy grid item disposes that input as the IME opens and
 * ends its editing session. Small windows keep their fields in the scroll from the start; keyboard insets only change the
 * padding.
 */
@Composable
private fun areFieldsPinned(): Boolean {
    val windowSize = interfaceWindowSize
    return minOf(windowSize.width, windowSize.height) >= MIN_WINDOW_SIZE_FOR_PINNED_FIELDS
}

/** The two ways the sheet finds a cover: picking one of the records a search found, or typing the address of one. */
private enum class CoverArtSheetMode {
    SEARCH,
    ADDRESS,
}

/**
 * Save and, where the song has a cover to take off, Remove, at the end of the sheet's header rather than in a bar of
 * their own under the results: a bar held at the bottom of the sheet sat on the keyboard and took the room the covers
 * had left. Remove is the bin rather than a labelled button, since it is the rare one of the two and asks before it
 * does anything.
 */
@Composable
private fun CoverArtSearchActions(
    target: SongEditTarget,
    canRemove: Boolean,
    canSave: Boolean,
    onRemove: () -> Unit,
    onSave: () -> Unit,
) = Row(
    verticalAlignment = Alignment.CenterVertically,
) {
    if (canRemove) {
        val isClosing = LocalIsSheetClosing.current
        RemoveButton(
            label = stringResource(Res.string.cover_art_search_remove),
            onClick = { if (!isClosing()) onRemove() },
        )
    }
    BottomSheetConfirmButton(
        enabled = canSave,
        onClick = onSave,
    ) {
        Text(stringResource(if (target is SongEditTarget.EditorDraft) Res.string.done else Res.string.save))
    }
}

/** Wide enough for four or five covers side by side on a tablet or a desktop window, where a sheet is otherwise 640dp. */
private val SHEET_MAX_WIDTH = 840.dp

/** Small windows scroll the fields with the covers, even before the keyboard opens, so focusing never relocates them. */
private val MIN_WINDOW_SIZE_FOR_PINNED_FIELDS = 600.dp
