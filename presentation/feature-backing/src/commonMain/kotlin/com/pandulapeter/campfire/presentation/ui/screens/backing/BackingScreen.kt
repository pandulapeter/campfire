/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import com.pandulapeter.campfire.presentation.resources.song_details_tempo
import com.pandulapeter.campfire.presentation.ui.workbench.LockableValue
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_apart_from_songs
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import com.pandulapeter.campfire.presentation.ui.metronome.StopSoundOnBack
import com.pandulapeter.campfire.presentation.ui.metronome.TempoStepper
import com.pandulapeter.campfire.presentation.ui.components.ScrollPosition
import com.pandulapeter.campfire.presentation.ui.components.playInvitation
import com.pandulapeter.campfire.presentation.ui.components.rememberRetainedScrollState
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.PreferencesContext
import com.pandulapeter.campfire.presentation.ui.dialogs.PreferencesPage
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.navigation.FeatureSwitches
import com.pandulapeter.campfire.presentation.ui.navigation.ScrollToTopOnRequest
import com.pandulapeter.campfire.presentation.ui.workbench.BackingEdits
import com.pandulapeter.campfire.presentation.ui.workbench.BackingMenu
import com.pandulapeter.campfire.presentation.ui.workbench.BackingWorkbench
import com.pandulapeter.campfire.presentation.ui.workbench.StyleSavingHost
import com.pandulapeter.campfire.presentation.ui.workbench.rememberStyleSaveEnabled
import com.pandulapeter.campfire.presentation.ui.workbench.rememberNewStyle

/**
 * The groovebox: the draft's backing played while it is edited ([BackingWorkbench]), its tempo written into the draft,
 * its menu ([BackingMenu]) saving the style, Start over, New style, and the Preferences. Only the menu's saves write
 * into the library (`BackingStyles`).
 */
@Composable
fun BackingScreen(
    modifier: Modifier = Modifier,
    holders: BackingHolders,
    scrollPosition: ScrollPosition,
    contentPadding: PaddingValues,
) {
    val controller = holders.metronomeController
    val session = controller.backingSession
    val styles = holders.backingStyles
    val edits = remember(session) { BackingEdits(session) }
    val scrollState = rememberRetainedScrollState(scrollPosition)
    ScrollToTopOnRequest(
        requests = holders.navigator.scrollToTopRequests,
        destination = CampfireDestination.Backing,
        scrollState = scrollState,
        onSelectDestination = holders.selectTopLevelDestination,
    )
    StopSoundOnBack(controller = controller, playback = holders.navigator.playback)
    StyleSavingHost(styles = styles)
    val isPlaying by session.player.isPlaying.collectAsStateWithLifecycle()
    val preferences by holders.userPreferences.collectAsStateWithLifecycle()
    // Everything that changes the draft or the library goes; a style or a chart is still picked to play.
    val isReadOnly by styles.isReadOnly.collectAsStateWithLifecycle()
    BackingWorkbench(
        modifier = modifier.playInvitation(
            isInvited = preferences?.isBackingPlayed == false,
            isStopped = !isPlaying,
            onPlayed = holders.preferencesController::rememberBackingPlayed,
            contentPadding = contentPadding,
        ),
        session = session,
        styles = styles,
        controller = controller,
        userPreferences = holders.userPreferences,
        scrollState = scrollState,
        isSong = false,
        isBackingShown = true,
        tempo = { reading ->
            val setTempo = { bpm: Int ->
                if (!session.draft.continues(TEMPO_EDIT)) println("Backing tempo set")
                edits.change(merge = TEMPO_EDIT) { BackingDraftText.withTempo(it, MetronomePattern.coerceBpm(bpm)) }
            }
            LockableValue(isLocked = isReadOnly, value = stringResource(Res.string.song_details_tempo, reading.tempo.toString())) {
                TempoStepper(
                    bpm = reading.tempo,
                    // The groovebox's tempo is nobody's override, as the Metronome tab's is not.
                    isDefault = true,
                    onStep = { delta -> setTempo(reading.tempo + delta) },
                    onSet = setTempo,
                    onReset = null,
                )
            }
        },
        menu = {
            val isSaveEnabled = rememberStyleSaveEnabled(styles = styles, session = session)
            BackingMenu(
                onSave = if (isSaveEnabled != null && !isReadOnly) styles::save else null,
                isSaveEnabled = isSaveEnabled == true,
                onSaveAsNew = if (isReadOnly) null else ({ styles.saveAsNew() }),
                onSaveAsSong = if (isReadOnly) null else styles::saveAsSong,
                onNewStyle = rememberNewStyle(session, styles).takeUnless { isReadOnly },
                onStartOver = if (isReadOnly) null else styles::startOver,
                onPreferencesClicked = { holders.dialogHost.showDialog(DialogType.Preferences(PreferencesContext.BACKING, PreferencesPage.BACKING)) },
            )
        },
        contentPadding = contentPadding,
        chartLead = {
            // Nothing is added to a song in read only mode, and there is none with the songs off.
            ApartFromSongsNote(isShown = FeatureSwitches.of(preferences).areSongsEnabled && !isReadOnly)
        },
        onLockClicked = if (isReadOnly) ({ holders.dialogHost.showDialog(DialogType.Preferences.forReadOnly(PreferencesContext.BACKING)) }) else null,
    )
}

/**
 * Says that the draft is no song's, and where a song's backing is made. Under the Chart heading rather than over the step
 * grid, which keeps its height.
 */
@Composable
private fun ApartFromSongsNote(isShown: Boolean) = AnimatedVisibility(
    visible = isShown,
    enter = fadeIn() + expandVertically(),
    exit = fadeOut() + shrinkVertically(),
) {
    Text(
        modifier = Modifier.padding(top = 8.dp),
        text = stringResource(Res.string.backing_apart_from_songs),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** What the tempo's steps, taps, and typed values merge by, so that a run of them is undone as one. */
private const val TEMPO_EDIT = "tempo"
