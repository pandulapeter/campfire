/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.playing

import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.isKeyShown
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_dock_playing
import com.pandulapeter.campfire.presentation.resources.song_details_transposition
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_capo
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.controls.LabeledControlRow
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import com.pandulapeter.campfire.presentation.ui.dialogs.songLabel
import com.pandulapeter.campfire.presentation.ui.playing.PlayingOverrides
import com.pandulapeter.campfire.presentation.ui.playing.SongSavePart
import com.pandulapeter.campfire.presentation.ui.playing.songPlaybackOf
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.instrument.CapoControls
import com.pandulapeter.campfire.presentation.ui.songView.firstSection.SongKeyPicker
import com.pandulapeter.campfire.presentation.ui.songView.firstSection.TranspositionControls
import com.pandulapeter.campfire.presentation.ui.songView.firstSection.pickKeyChoice
import com.pandulapeter.campfire.presentation.ui.songView.firstSection.rememberSongKeyChoices
import com.pandulapeter.campfire.presentation.ui.songView.firstSection.rememberSongPlayingControls
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController
import com.pandulapeter.campfire.presentation.ui.state.songText.SongTextStore
import kotlinx.coroutines.flow.StateFlow

/**
 * How a song is played where it is read, opened from the key chip in song details' app bar: the transposition, by the
 * semitone or by the name of the key ([SongKeyPicker], for a song whose key is known), and the capo. The steppers
 * ([PlayingStepperRow]) are the very ones the song's first section had, writing the same overrides the same way (held
 * pending, written once they rest, see `PendingWrites`), so the song behind it follows every step. Nothing to save:
 * its close button only closes it. The instrument is the device's rather than the song's, so it is changed where the
 * diagrams it draws are (the dock's instrument card) and in the tools, not here. U opens the tuner over it
 * ([onTunerClicked], [tunerKeyShortcut]) with the Tuner feature on, as it does over the song.
 */
@Composable
fun PlayingSheet(
    songsByFileName: StateFlow<Map<String, Song>>,
    songTextStore: SongTextStore,
    preferencesController: PreferencesController,
    overrides: PlayingOverrides,
    songRenderer: SongRenderer,
    dialogHost: DialogHost,
    onTunerClicked: () -> Unit,
    dialog: DialogType.Playing,
) {
    val songs by songsByFileName.collectAsStateWithLifecycle()
    val song = songs[dialog.song.fileName] ?: dialog.song
    val userPreferences by preferencesController.userPreferences.collectAsStateWithLifecycle()
    val playingOverrides by overrides.playingOverrides.collectAsStateWithLifecycle()
    val inferredKeys by songTextStore.inferredKeys.keys.collectAsStateWithLifecycle()
    val playback = songPlaybackOf(song = song, setlistFileName = dialog.setlistFileName, overrides = playingOverrides)
    // One reading for the stepper and the keys, so that neither is behind the other once the song's file is written.
    val reading = playingOverrides.readingOf(song)
    val controls = rememberSongPlayingControls(
        overrides = overrides,
        songRenderer = songRenderer,
        song = reading,
        setlistFileName = dialog.setlistFileName,
        playback = playback,
        userPreferences = userPreferences,
        chordSpelling = userPreferences?.chordSpelling ?: UserPreferences.ChordSpelling.Default,
        shouldShowChords = userPreferences?.areChordsEnabled != false,
        isKeyShown = isKeyShown(userPreferences?.areChordsEnabled != false, dialog.setlistFileName),
        shouldShowTempo = false,
        inferredKey = inferredKeys[song.fileName],
    )
    val spelling = userPreferences?.chordSpelling ?: UserPreferences.ChordSpelling.Default
    val keyChoices = rememberSongKeyChoices(
        songRenderer = songRenderer,
        song = reading,
        playback = playback,
        spelling = spelling,
        inferredKey = inferredKeys[song.fileName],
    )
    val onSaveToSong = rememberSaveToSong(
        overrides = overrides,
        songTextStore = songTextStore,
        preferencesController = preferencesController,
        song = song,
        isInLibrary = song.fileName in songs && !FollowedName.isFollowed(song.fileName),
        setlistFileName = dialog.setlistFileName,
        playback = playback,
        part = SongSavePart.PLAYING,
    )
    CampfireBottomSheet(
        title = stringResource(Res.string.song_details_dock_playing),
        subtitle = songLabel(song),
        keyShortcut = tunerKeyShortcut(userPreferences, onTunerClicked),
        areMessagesOverHeader = true,
        onDismiss = { dialogHost.dismissSheet(dialog) },
    ) { contentPadding ->
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .fadingTopEdge(scrollState, sheetContainerColor())
                .bounceVerticalScroll(scrollState)
                .padding(contentPadding)
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AnimatedPlayingRow(value = controls?.key) { key ->
                PlayingStepperRow(label = stringResource(Res.string.song_details_transposition)) {
                    TranspositionControls(
                        transposition = key.transposition,
                        isDefault = key.isDefault,
                        key = key.key,
                        widestValues = key.labels,
                        // The song's screen hears them, which this sheet covers.
                        shortcuts = null,
                        onStep = { semitones ->
                            println("Playing sheet: transposition stepped")
                            key.onStep(semitones)
                        },
                        onReset = {
                            println("Playing sheet: transposition reset")
                            key.onReset()
                        },
                    )
                }
            }
            AnimatedPlayingRow(value = controls?.key?.takeIf { keyChoices.isNotEmpty() }?.let { it to keyChoices }) { (key, choices) ->
                SongKeyPicker(
                    choices = choices,
                    transposition = key.transposition,
                    namesShapes = controls?.capo?.namesShapes == true,
                    onPicked = { index ->
                        println("Playing sheet: key picked")
                        overrides.pickKeyChoice(songRenderer, song, dialog.setlistFileName, index, spelling, songTextStore.inferredKeys.keys)
                    },
                )
            }
            AnimatedPlayingRow(value = controls?.capo) { capo ->
                PlayingStepperRow(label = stringResource(Res.string.song_editor_insert_capo)) {
                    CapoControls(
                        capo = capo.capo,
                        onStep = { frets ->
                            println("Playing sheet: capo stepped")
                            capo.onStep(frets)
                        },
                        onReset = {
                            println("Playing sheet: capo reset")
                            capo.onReset()
                        },
                    )
                }
            }
            // About the steppers alone: the instrument is the app's, for every song.
            val isAdjusted = controls?.key?.isDefault == false || controls?.capo?.capo?.isDefault == false
            OverridesNote(setlistFileName = dialog.setlistFileName, isAdjusted = isAdjusted, onMoveToSongFile = onSaveToSong)
        }
    }
}

/** A setting of the sheet: its [label] at the start and its [stepper] at the end. */
@Composable
private fun PlayingStepperRow(
    label: String,
    stepper: @Composable () -> Unit,
) = LabeledControlRow(
    modifier = Modifier.fillMaxWidth(),
    label = { Text(text = label, style = MaterialTheme.typography.bodyLarge) },
    controls = stepper,
)

/**
 * [content] for [value] while there is one, coming and going as a switch gives and takes it, drawn while it leaves with
 * the value it last had.
 */
@Composable
private fun <T : Any> AnimatedPlayingRow(
    value: T?,
    content: @Composable (T) -> Unit,
) {
    val last = remember { LastValue<T>() }
    value?.let { last.value = it }
    AnimatedVisibility(
        visible = value != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        last.value?.let { content(it) }
    }
}

/** What [AnimatedPlayingRow] last drew. Not a state: it is written and read in the same composition. */
private class LastValue<T : Any>(var value: T? = null)
