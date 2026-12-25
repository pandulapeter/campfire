/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.instrument

import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.preferences.TunerSettings
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.tuner
import com.pandulapeter.campfire.presentation.ui.tuner.REFERENCE_NOTE
import com.pandulapeter.campfire.presentation.ui.tuner.ReferencePitchControls
import com.pandulapeter.campfire.presentation.ui.tuner.TunerController
import kotlinx.coroutines.flow.StateFlow
import com.pandulapeter.campfire.presentation.mapper.toChordNotation
import com.pandulapeter.campfire.presentation.ui.components.SHORT_WINDOW_HEIGHT
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.instrument.SheetInstrumentPill
import com.pandulapeter.campfire.presentation.ui.platform.rememberMicrophonePermission
import com.pandulapeter.campfire.presentation.ui.state.isDockInstrumentCardShown
import com.pandulapeter.campfire.presentation.ui.tuner.isInstrumentHeard
import com.pandulapeter.campfire.presentation.ui.settingsPage.AnimatedSettingsRow
import com.pandulapeter.campfire.presentation.ui.tuner.TunerAskOnOpenEffect
import com.pandulapeter.campfire.presentation.ui.tuner.TunerDisplay
import com.pandulapeter.campfire.presentation.ui.tuner.TunerListeningEffect
import com.pandulapeter.campfire.presentation.ui.tuner.TunerModeToggle
import com.pandulapeter.campfire.presentation.ui.instrument.model.instrumentTuning
import com.pandulapeter.campfire.presentation.ui.tuner.TunerNoticeCard
import com.pandulapeter.campfire.presentation.ui.tuner.TunerStringsSetting
import com.pandulapeter.campfire.presentation.ui.tuner.TunerInputIssueMessage
import com.pandulapeter.campfire.presentation.ui.tuner.canListenWithoutTap
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.components.controls.key.appBarKeyDensity
import com.pandulapeter.campfire.presentation.ui.tuner.tunerNoticeOf
import com.pandulapeter.campfire.tuner.api.model.TunerListening

/**
 * The tuner over the song being read, opened from the dock's tuner button, the overflow menu, or U, so that a string
 * that went flat between two songs is tuned without leaving the setlist, laid out as the Tuner tab is but for its
 * instrument pill, which it has only where the song's dock has no instrument card to change the instrument in
 * ([isDockInstrumentCardShown]), dimmed while it reads every note as the tab's is; its choices are put over the sheet, which stops listening while one covers it
 * ([isCovered]). Then its display at full size (compact only in a short window, as on the tab), giving way to its
 * notice the same way, and under them the strings of the player's instrument, with whether it reads
 * them or every note ([TunerModeToggle]) in the header, all of it scrolling under the sheet's header; last, scrolling
 * with the rest since it is set once, the reference pitch ([ReferencePitchControls]) the tab offers. It listens while it
 * is up and the app is in front, and the view model stops it as the sheet closes.
 */
@Composable
fun TunerSheet(
    tunerController: TunerController,
    userPreferencesFlow: StateFlow<UserPreferences?>,
    isCovered: Boolean,
    showDialog: (DialogType) -> Unit,
    onDismiss: () -> Unit,
) {
    // The state changes with every reading, thirty times a second, so it is handed down as a State for the display to
    // read, and the rest of the page only reads what changes with a note or a setting.
    val state = tunerController.tunerState.collectAsStateWithLifecycle()
    val config by tunerController.tunerConfig.collectAsStateWithLifecycle()
    val userPreferences by userPreferencesFlow.collectAsStateWithLifecycle()
    val hasTurnedOnMicrophone by tunerController.hasTurnedOnMicrophone.collectAsStateWithLifecycle()
    val notation = (userPreferences?.chordSpelling ?: UserPreferences.ChordSpelling.Default).notation.toChordNotation()
    val permission = rememberMicrophonePermission()
    val status = permission.status
    // The flag means something only where opening the input is what asks: elsewhere it would hide the question a
    // lapsed grant needs asked again.
    val hasRequested = hasTurnedOnMicrophone && permission.request == null
    val notice by remember(status, hasRequested) {
        derivedStateOf { tunerNoticeOf(status = status, listening = state.value.listening, hasRequested = hasRequested) }
    }
    val tone by remember { derivedStateOf { state.value.tone } }
    val issue by remember { derivedStateOf { (state.value.listening as? TunerListening.Hearing)?.issue } }
    val heardNote by remember { derivedStateOf { (state.value.listening as? TunerListening.Hearing)?.reading?.note } }
    val tunedNotes by tunerController.tunedNotes.collectAsStateWithLifecycle()
    val mode = tunerController.tunerSettings.collectAsStateWithLifecycle().value.mode
    TunerListeningEffect(
        canListen = canListenWithoutTap(status = permission.status, hasRequested = hasRequested),
        isCovered = isCovered,
        onListeningChanged = tunerController::setTunerListening,
    )
    TunerAskOnOpenEffect(
        notice = notice,
        consumeOpenedByTap = tunerController::consumeOpenedByTap,
        ask = permission.request ?: tunerController::requestMicrophone,
    )
    CampfireBottomSheet(
        title = stringResource(Res.string.tuner),
        closeShortcut = KeyShortcut.TUNER,
        actions = {
            // The keyboard and Other are read note by note either way.
            AnimatedVisibility(
                visible = userPreferences?.instrumentTuning != null,
                enter = fadeIn() + expandHorizontally(),
                exit = fadeOut() + shrinkHorizontally(),
            ) {
                HeaderModeToggle(
                    mode = mode,
                    isEnabled = notice?.isMissingPermission != true,
                    onModeSelected = { value -> tunerController.updateTunerSettings { copy(mode = value) } },
                )
            }
        },
        onDismiss = onDismiss,
    ) { contentPadding ->
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .fadingTopEdge(scrollState, sheetContainerColor())
                .bounceVerticalScroll(scrollState)
                .padding(contentPadding)
                .padding(bottom = 8.dp),
        ) {
            userPreferences?.takeIf { !isDockInstrumentCardShown(it, isImportPreview = false) }?.let {
                SheetInstrumentPill(
                    preferences = it,
                    notation = notation,
                    isEnabled = isInstrumentHeard(mode = mode, instrumentTuning = it.instrumentTuning, isModeEnabled = notice?.isMissingPermission != true),
                    showDialog = showDialog,
                )
            }
            AnimatedVisibility(
                visible = notice == null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                TunerDisplay(
                    state = state,
                    notation = notation,
                    referencePitch = config.referencePitch,
                    isCompact = LocalWindowInfo.current.containerDpSize.height < SHORT_WINDOW_HEIGHT,
                )
            }
            AnimatedSettingsRow(value = notice) { shownNotice ->
                TunerNoticeCard(
                    notice = shownNotice,
                    permission = permission,
                    hasStrings = config.tuning != null,
                    onListen = tunerController::requestMicrophone,
                )
            }
            TunerInputIssueMessage(issue = issue, permission = permission)
            TunerStringsSetting(
                config = config,
                notation = notation,
                tone = tone,
                heardNote = heardNote,
                tunedNotes = tunedNotes,
                isTitled = true,
                onToggleTone = tunerController::toggleTunerTone,
            )
            ReferencePitchControls(
                // Under the strings, centered as they are, since it is set once and the strings are what is reached for.
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 16.dp),
                referencePitch = config.referencePitch,
                notation = notation,
                isReferenceTonePlaying = tone == REFERENCE_NOTE,
                onReferencePitchChanged = { value -> tunerController.updateTunerSettings { copy(referencePitch = value) } },
                onToggleReferenceTone = { tunerController.toggleTunerTone(REFERENCE_NOTE) },
            )
        }
    }
}

/**
 * The sheet's [TunerModeToggle], held to the text size the bars hold a song's key to and for the same reason: past it the
 * toggle would take all of the title's room.
 */
@Composable
private fun HeaderModeToggle(mode: TunerSettings.Mode, isEnabled: Boolean, onModeSelected: (TunerSettings.Mode) -> Unit) =
    CompositionLocalProvider(LocalDensity provides appBarKeyDensity()) {
        TunerModeToggle(
            // As far from the edge as the close button's icon is from the other one.
            modifier = Modifier.padding(start = 8.dp, end = 12.dp),
            mode = mode,
            isEnabled = isEnabled,
            onModeSelected = onModeSelected,
        )
    }
