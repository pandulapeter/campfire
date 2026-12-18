/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.metronome

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.keepScreenOn
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.metronome.api.model.MetronomeAudioIssue
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.metronome_accent_hint
import com.pandulapeter.campfire.presentation.resources.metronome_audio_unavailable
import com.pandulapeter.campfire.presentation.resources.metronome_audio_waiting
import com.pandulapeter.campfire.presentation.resources.metronome_group_rhythm
import com.pandulapeter.campfire.presentation.resources.metronome_time_signature
import com.pandulapeter.campfire.presentation.ui.components.ScrollPosition
import com.pandulapeter.campfire.presentation.ui.navigation.ScrollToTopOnRequest
import com.pandulapeter.campfire.presentation.ui.components.appBar.NEW_ITEM_BUTTON_TOP_INSET
import com.pandulapeter.campfire.presentation.ui.components.only
import com.pandulapeter.campfire.presentation.ui.components.playInvitation
import com.pandulapeter.campfire.presentation.ui.components.rememberRetainedScrollState
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomePanel
import com.pandulapeter.campfire.presentation.ui.components.controls.TimeSignaturePicker
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomePlaybackSection
import com.pandulapeter.campfire.presentation.ui.metronome.timeSignatureOrDefault
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.metronome.StopSoundOnBack
import com.pandulapeter.campfire.presentation.ui.metronome.rememberMetronomePanelState
import com.pandulapeter.campfire.presentation.ui.settingsPage.AnimatedSettingsRow
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsMessage
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsPage
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSection
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSubsection
import com.pandulapeter.campfire.presentation.ui.settingsPage.PageWidthLayout

/**
 * The whole instrument: the song details screen's own metronome panel ([MetronomePanel]) pinned at the top - the bar as
 * it is heard, accented by tapping it, and play and stop at the end of it - so that the click is played the same way
 * on both screens and can be stopped wherever the page has been scrolled to; and under it, scrolling, the rest of what
 * a click is, as rows of a settings page ([SettingsPage]) in two titled sections that a wide window sets side by side,
 * as every settings page does: what is played ([MetronomeBarOptions]) and how it reaches the player
 * ([MetronomePlaybackSection], also the Preferences' Metronome page).
 *
 * The tab always shows and plays its own tempo and time signature: every way onto it clears the back stack, so no song
 * is open behind it, and a click played for a song is stopped with the song long before this screen is shown.
 * Nothing here changes a song or a setlist, so performance mode leaves all of it in place.
 */
@Composable
fun MetronomeScreen(
    modifier: Modifier = Modifier,
    holders: MetronomeHolders,
    layout: PageWidthLayout,
    scrollPosition: ScrollPosition,
    contentPadding: PaddingValues,
) {
    val playback by holders.metronomeController.metronomePlayback.collectAsStateWithLifecycle()
    val isPlaying = playback is MetronomePlayback.Playing
    val preferences by holders.userPreferences.collectAsStateWithLifecycle()
    val scrollState = rememberRetainedScrollState(scrollPosition)
    StopSoundOnBack(controller = holders.metronomeController, playback = holders.navigator.playback)
    ScrollToTopOnRequest(
        requests = holders.navigator.scrollToTopRequests,
        destination = CampfireDestination.Metronome,
        scrollState = scrollState,
        onSelectDestination = holders.selectTopLevelDestination,
    )
    Column(
        // A metronome is practised with both hands on the instrument, and a screen that dims and locks takes the beat row
        // with it.
        modifier = modifier
            .fillMaxSize()
            .playInvitation(
                isInvited = preferences?.isMetronomePlayed == false,
                isStopped = !isPlaying,
                onPlayed = holders.preferencesController::rememberMetronomePlayed,
                contentPadding = contentPadding,
            )
            .padding(contentPadding.only(top = true))
            .then(if (isPlaying) Modifier.keepScreenOn() else Modifier),
    ) {
        val panel = rememberMetronomePanelState(holders.metronomeController, holders.libraryState, holders.songTextStore)
        MetronomePanel(
            // Where the list screens' bar would stand, so that the play button is on the New button's spot, as the Tuner
            // tab's reference tone is.
            modifier = Modifier.padding(top = NEW_ITEM_BUTTON_TOP_INSET),
            isPlaying = panel.isPlaying,
            beatLevels = panel.beatLevels,
            beats = holders.metronomeController.metronomeBeats,
            isFlashEnabled = panel.isFlashEnabled,
            onBeatLevelsChanged = { levels -> holders.metronomeController.setBeatLevels(panel.timeSignature, levels) },
            onPlayStop = holders.metronomeController::toggleMetronome,
            // As wide as the page under it and centered as it is, so that the bar starts and ends where the rows it heads do.
            pageMaxWidth = layout.animatedPageMaxWidth(sections = 2),
            contentPadding = contentPadding.only(start = true, end = true),
        )
        SettingsPage(
            modifier = Modifier.weight(1f),
            sectionColumns = layout.sectionColumns,
            scrollState = scrollState,
            contentPadding = contentPadding.only(start = true, end = true, bottom = true),
            // Under the beats, which are centered on the window.
            isCentered = true,
            section = {
                MetronomeBarOptions(
                    holders = holders,
                    playback = playback,
                )
            },
            secondSection = {
                MetronomePlaybackSection(metronomeController = holders.metronomeController)
            },
        )
    }
}

/**
 * What the tab plays, in the order it is reached for: why nothing is heard where that is so, the tempo, and how the bar
 * is counted. Both are the tab's own, a song bringing its own of both; what each beat is divided into is every click's,
 * so it is in [MetronomePlaybackSection].
 */
@Composable
private fun MetronomeBarOptions(
    holders: MetronomeHolders,
    playback: MetronomePlayback,
) = SettingsSection(title = stringResource(Res.string.metronome_group_rhythm)) {
    val settings by holders.metronomeController.metronomeSettings.collectAsStateWithLifecycle()
    AnimatedSettingsRow(value = (playback as? MetronomePlayback.Playing)?.audioIssue) { issue ->
        SettingsMessage(
            text = stringResource(
                when (issue) {
                    MetronomeAudioIssue.UNAVAILABLE -> Res.string.metronome_audio_unavailable
                    MetronomeAudioIssue.WAITING_FOR_GESTURE -> Res.string.metronome_audio_waiting
                }
            ),
            isAnnounced = true,
        )
    }
    TempoSetting(
        bpm = settings.bpm,
        timeSignature = settings.timeSignatureOrDefault,
        onBpmChanged = { value -> holders.metronomeController.updateMetronomeSettings { copy(bpm = MetronomePattern.coerceBpm(value)) } },
    )
    SettingsSubsection(
        title = stringResource(Res.string.metronome_time_signature),
        // The one place that says the bar pinned above is an editor too, next to what decides how many beats it has.
        description = stringResource(Res.string.metronome_accent_hint),
    ) {
        TimeSignaturePicker(
            timeSignature = settings.timeSignatureOrDefault,
            onChange = { value -> holders.metronomeController.updateMetronomeSettings { copy(timeSignature = value.toString()) } },
        )
    }
}
