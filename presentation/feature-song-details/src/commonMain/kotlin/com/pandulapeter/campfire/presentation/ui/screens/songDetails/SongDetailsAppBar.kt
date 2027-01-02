/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.presentation.ui.midi.midiDevicesHere
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.fullscreen.AppBarFullscreenButton
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.back
import com.pandulapeter.campfire.presentation.resources.ic_back
import com.pandulapeter.campfire.presentation.ui.playing.songPlaybackOf
import com.pandulapeter.campfire.presentation.ui.components.appBar.CampfireTopAppBar
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.PreferencesContext
import com.pandulapeter.campfire.presentation.ui.dialogs.PreferencesPage
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.components.actions.SongActionHandler
import org.jetbrains.compose.resources.painterResource
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.audience.AppBarAudiencePill
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.audience.rememberAppBarAudience
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.DOCK_COMPACT_WINDOW_WIDTH

/**
 * The song details screen's app bar: the way back, the title block that opens the sheet of what the song is, the links
 * and attachments of [currentSongText] beside it where there is room ([AppBarLinks]), the key
 * chip where the key is shown ([isKeyShown]) for the page the pager is on or heading for ([targetPage]), and the
 * song's actions, whose menu holds the tuner where the dock does not open it ([isTunerInMenu]), never an import
 * preview's, which has none. A song whose content alone is locked ([isContentLocked]) keeps the key
 * chip opening its sheet. A composable of its own because [SongDetailsScreen] recomposes on every
 * page change: what only the bar reads is collected and decided here, so that a change of it recomposes the bar rather
 * than the whole screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SongDetailsAppBar(
    holders: SongDetailsHolders,
    songActions: SongActionHandler,
    destination: CampfireDestination.SongDetails,
    currentSong: Song?,
    currentSongText: String?,
    isReadOnly: Boolean,
    isPerformanceModeEnabled: Boolean,
    shouldShowChords: Boolean,
    isTunerInMenu: Boolean,
    targetPage: () -> Int,
    isCoverArtEnabled: Boolean,
    chordSpelling: UserPreferences.ChordSpelling,
    userPreferences: UserPreferences?,
    openCurrentSongInfo: SongInfoOpener?,
    songs: List<Song>,
    settledWidth: Dp,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onDrawClicked: (() -> Unit)?,
) {
    val isContentLocked = isContentLocked(currentSong, isReadOnly)
    val playingOverrides by holders.overrides.playingOverrides.collectAsStateWithLifecycle()
    val inferredKeys by holders.songTextStore.inferredKeys.keys.collectAsStateWithLifecycle()
    val isKeyShown = isKeyShown(shouldShowChords, destination.setlistFileName)
    val keyChipOf = { song: Song ->
        keyChipTextOf(
            song = song,
            playback = songPlaybackOf(song = song, setlistFileName = destination.setlistFileName, overrides = playingOverrides),
            preferences = userPreferences,
            songRenderer = holders.songRenderer,
            spelling = chordSpelling,
            inferredKey = inferredKeys[song.fileName],
            shouldShowChords = shouldShowChords,
            isKeyShown = isKeyShown,
            isReadOnly = isReadOnly,
        )
    }
    // Decided from the settled width and for every song of the pager at once, like the song actions, so that the
    // cover and the star do not come and go during a navigation transition or a page change. The cover's room is
    // reserved for every song of the pager, so that paging to a song without one does not move the star in and out of
    // the menu.
    val appBarWidth = widthInside(contentPadding, settledWidth)
    val audience = rememberAppBarAudience(holders, userPreferences, isCompact = appBarWidth < DOCK_COMPACT_WINDOW_WIDTH, isImportPreview = destination.importPreview != null)
    val hasCover = isCoverArtEnabled && songs.any { it.coverArtUrl != null }
    val appBarButtons = appBarButtons(appBarWidth, hasCover, isReadOnly = isContentLocked, hasKeyChip = isKeyShown, audiencePillRoom = audience.pillRoom, isFullscreenOffered = destination.importPreview == null)
    val areSetlistsEnabled = userPreferences?.areSetlistsEnabled != false
    val openPreferences = { page: PreferencesPage -> holders.dialogHost.showDialog(DialogType.Preferences(PreferencesContext.SONG_DETAILS, page)) }
    val enterFullscreen: () -> Unit = { holders.navigator.songFullscreen.enter() }
    val toolActions = songToolActions(onFullscreenClicked = enterFullscreen.takeUnless { appBarButtons.isFullscreenShown || destination.importPreview != null }, onDrawClicked = onDrawClicked, onMidiClicked = openMidiOf(currentSong, destination, userPreferences, holders), onAudienceScreenClicked = audience.onPickerClicked, onTunerClicked = holders.openTunerSheet.takeIf { isTunerInMenu })
    CampfireTopAppBar(
        navigationIcon = {
            CampfireIconButton(icon = painterResource(Res.drawable.ic_back), label = stringResource(Res.string.back), onClick = onBack)
        },
        title = {
            TitleBesideLinks(
                title = {
                    SongDetailsTitle(
                        currentSong = currentSong,
                        setlistFileName = destination.setlistFileName,
                        shouldShowChords = shouldShowChords,
                        chordSpelling = chordSpelling,
                        playingOverrides = playingOverrides,
                        songRenderer = holders.songRenderer,
                        showsCoverInBar = isCoverArtEnabled && appBarButtons.isCoverShown,
                        openCurrentSongInfo = openCurrentSongInfo,
                        // Read through a lambda, so that a key arriving recomposes the title alone rather than the whole bar.
                        inferredKeyOf = { fileName -> inferredKeys[fileName] },
                        keyChipOf = keyChipOf,
                        marksOf = { song -> SongDetailsLinkMarks(holders, destination, song.fileName) },
                    )
                },
                links = {
                    AppBarLinks(
                        holders = holders,
                        song = currentSong,
                        songText = currentSongText,
                        isOffered = appBarButtons.areLinksShown && destination.importPreview == null,
                        isReadOnly = isContentLocked,
                        userPreferences = userPreferences,
                    )
                },
            )
        },
        actions = {
            SongDetailsActions(
                keyChip = {
                    AppBarAudiencePill(controller = holders.audienceController, isCompact = audience.isCompact, onPreferencesClicked = audience.onPreferencesClicked)
                    AppBarKeyChip(
                        isShown = isKeyShown,
                        songs = songs,
                        targetPage = targetPage,
                        keyChipOf = keyChipOf,
                        onPlayingClicked = { song ->
                            println("App bar: key chip")
                            holders.dialogHost.showDialog(DialogType.Playing(song = song, setlistFileName = destination.setlistFileName))
                        },
                    )
                    AppBarFullscreenButton(isShown = appBarButtons.isFullscreenShown, onClick = enterFullscreen)
                },
                fontScaleController = holders.fontScaleController,
                songFileNamesInSetlistsFlow = holders.libraryState.songFileNamesInSetlists,
                songActions = songActions,
                currentSong = currentSong,
                setlistFileName = destination.setlistFileName,
                isReadOnly = isContentLocked,
                isPerformanceModeEnabled = isPerformanceModeEnabled,
                isImportPreview = destination.importPreview != null,
                areSetlistsEnabled = areSetlistsEnabled,
                showsSetlistAssignmentsInBar = areSetlistsEnabled && appBarButtons.isSetlistAssignmentsShown,
                aboutSongAction = openCurrentSongInfo?.let { aboutSongAction(onClick = it.open) },
                toolActions = toolActions,
                preferencesAction = preferencesAction(onClick = { openPreferences(PreferencesPage.SONG) }),
                onReadOnlyMarkClicked = { holders.dialogHost.showDialog(DialogType.Preferences.forReadOnly(PreferencesContext.SONG_DETAILS)) },
            )
        },
    )
}

/** Opens the MIDI sheet of [song], null where it has none: no device has an output here, or the song is not one of the library's own. */
private fun openMidiOf(song: Song?, destination: CampfireDestination.SongDetails, userPreferences: UserPreferences?, holders: SongDetailsHolders): (() -> Unit)? {
    if (song == null || destination.importPreview != null || FollowedName.isFollowed(song.fileName) || !holders.isMidiSupported) return null
    if (userPreferences?.midiDevicesHere.isNullOrEmpty()) return null
    return { holders.dialogHost.showDialog(DialogType.Midi(song)) }
}

/** What of [settledWidth] is left between the start and end of [contentPadding]. */
@Composable
private fun widthInside(contentPadding: PaddingValues, settledWidth: Dp): Dp {
    val layoutDirection = LocalLayoutDirection.current
    return settledWidth - contentPadding.calculateStartPadding(layoutDirection) - contentPadding.calculateEndPadding(layoutDirection)
}
