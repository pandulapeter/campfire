/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.tuner

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Alignment
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.preferences.TunerSettings
import com.pandulapeter.campfire.presentation.ui.tuner.isInstrumentHeard
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.mapper.toChordNotation
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.presentation.ui.navigation.ScrollToTopOnRequest
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.instrument.ToolInstrumentSetting
import com.pandulapeter.campfire.presentation.ui.instrument.model.instrumentTuning
import com.pandulapeter.campfire.presentation.ui.components.SHORT_WINDOW_HEIGHT
import com.pandulapeter.campfire.presentation.ui.components.only
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.platform.rememberMicrophonePermission
import com.pandulapeter.campfire.presentation.ui.settingsPage.AnimatedSettingsRow
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsPage
import com.pandulapeter.campfire.presentation.ui.components.TOOL_GROUP_GAP
import com.pandulapeter.campfire.presentation.ui.settingsPage.PAGE_TOP_PADDING
import com.pandulapeter.campfire.presentation.ui.settingsPage.PageWidthLayout
import com.pandulapeter.campfire.presentation.ui.tuner.REFERENCE_NOTE
import com.pandulapeter.campfire.presentation.ui.tuner.ReferencePitchControls
import com.pandulapeter.campfire.presentation.ui.tuner.TunerAskOnOpenEffect
import com.pandulapeter.campfire.presentation.ui.tuner.TunerDisplay
import com.pandulapeter.campfire.presentation.ui.tuner.TunerListeningEffect
import com.pandulapeter.campfire.presentation.ui.tuner.TunerModeToggle
import com.pandulapeter.campfire.presentation.ui.tuner.TUNER_MODE_TOGGLE_HEIGHT
import com.pandulapeter.campfire.presentation.ui.components.appBar.NEW_ITEM_BUTTON_END_INSET
import com.pandulapeter.campfire.presentation.ui.components.interfaceWindowSize
import com.pandulapeter.campfire.presentation.ui.tuner.TunerNoticeCard
import com.pandulapeter.campfire.presentation.ui.tuner.TunerStringsSetting
import com.pandulapeter.campfire.presentation.ui.tuner.TunerInputIssueMessage
import com.pandulapeter.campfire.presentation.ui.tuner.canListenWithoutTap
import com.pandulapeter.campfire.presentation.ui.tuner.tunerNoticeOf
import com.pandulapeter.campfire.tuner.api.model.TunerListening
import com.pandulapeter.campfire.tuner.api.model.TunerState

/**
 * The Tuner tab: the instrument ([ToolInstrumentSetting]) pinned at the top, as on the Chords and the Scales tabs, with the
 * reference pitch ([ReferencePitchControls]) on its line, in the corner the list screens' pill and New button stand in, or
 * under the pill, at the same end, where the line is too narrow for both (`ToolInstrumentSetting`), and under the play
 * circle whether it reads the strings or every note ([TunerModeToggle]); chromatic, the instrument is dimmed and does not
 * open. Under them, scrolling where the window has no room for it, what is heard ([TunerDisplay]), as wide as a page of two
 * sections like the Metronome tab's bar, and the strings it is played against ([TunerStringsSetting]). The instrument is offered here rather than on the sheet over a song, which tunes to what it is set to; the reference
 * pitch is offered on both. While the microphone cannot be listened to, a notice stands in the display's place
 * ([TunerNoticeCard]); its tones still play then.
 *
 * It listens while it is on screen and the app is in front ([TunerListeningEffect]) and nothing longer, keeping the
 * display on meanwhile, and asks for the microphone only as a tap opens it ([TunerAskOnOpenEffect]) or from the notice's
 * button.
 */
@Composable
fun TunerScreen(
    modifier: Modifier = Modifier,
    holders: TunerHolders,
    layout: PageWidthLayout,
    contentPadding: PaddingValues,
) {
    // The state changes with every reading, thirty times a second, so it is handed down as a State for the display to
    // read, and the rest of the page only reads what changes with a note or a setting.
    val state = holders.tunerController.tunerState.collectAsStateWithLifecycle()
    val config by holders.tunerController.tunerConfig.collectAsStateWithLifecycle()
    val userPreferences by holders.userPreferences.collectAsStateWithLifecycle()
    val hasTurnedOnMicrophone by holders.tunerController.hasTurnedOnMicrophone.collectAsStateWithLifecycle()
    val notation = (userPreferences?.chordSpelling ?: UserPreferences.ChordSpelling.Default).notation.toChordNotation()
    val permission = rememberMicrophonePermission()
    val status = permission.status
    // The flag means something only where opening the input is what asks: elsewhere it would hide the question a
    // lapsed grant needs asked again.
    val hasRequested = hasTurnedOnMicrophone && permission.request == null
    val notice by remember(status, hasRequested) {
        derivedStateOf { tunerNoticeOf(status = status, listening = state.value.listening, hasRequested = hasRequested) }
    }
    val isHearing by remember { derivedStateOf { state.value.listening is TunerListening.Hearing } }
    val tone by remember { derivedStateOf { state.value.tone } }
    val issue by remember { derivedStateOf { (state.value.listening as? TunerListening.Hearing)?.issue } }
    val heardNote by remember { derivedStateOf { (state.value.listening as? TunerListening.Hearing)?.reading?.note } }
    val tunedNotes by holders.tunerController.tunedNotes.collectAsStateWithLifecycle()
    val mode = holders.tunerController.tunerSettings.collectAsStateWithLifecycle().value.mode
    TunerListeningEffect(
        canListen = canListenWithoutTap(status = permission.status, hasRequested = hasRequested),
        onListeningChanged = holders.tunerController::setTunerListening,
    )
    TunerAskOnOpenEffect(
        notice = notice,
        consumeOpenedByTap = holders.tunerController::consumeOpenedByTap,
        ask = permission.request ?: holders.tunerController::requestMicrophone,
    )
    // Not kept from the last visit, as the other tabs' is: the reading, at the top, is what the tab is opened for.
    val scrollState = rememberScrollState()
    ScrollToTopOnRequest(
        requests = holders.navigator.scrollToTopRequests,
        destination = CampfireDestination.Tuner,
        scrollState = scrollState,
        onSelectDestination = holders.selectTopLevelDestination,
    )
    Column(
        // A tuner is used with both hands on the instrument, and a screen that dims and locks stops the listening.
        modifier = modifier.fillMaxSize().padding(contentPadding.only(top = true)).then(if (isHearing) Modifier.keepScreenOn() else Modifier),
    ) {
        userPreferences?.let { preferences ->
            TunerInstrumentRow(
                // At the top, as the list screens' bar is, so that the reference pitch stands on the New button's spot.
                modifier = Modifier.padding(contentPadding.only(start = true, end = true)),
                preferences = preferences,
                notation = notation,
                mode = mode,
                referencePitch = config.referencePitch,
                isReferenceTonePlaying = tone == REFERENCE_NOTE,
                onInstrumentClicked = { holders.dialogHost.showDialog(DialogType.Instrument) },
                onTuningClicked = { holders.dialogHost.showDialog(DialogType.Tuning) },
                onReferencePitchChanged = { value -> holders.tunerController.updateTunerSettings { copy(referencePitch = value) } },
                onToggleReferenceTone = { holders.tunerController.toggleTunerTone(REFERENCE_NOTE) },
            )
        }
        TunerModeLine(
            modifier = Modifier.padding(contentPadding.only(start = true, end = true)),
            mode = mode,
            isShown = userPreferences?.instrumentTuning != null,
            onModeSelected = { value -> holders.tunerController.updateTunerSettings { copy(mode = value) } },
        )
        SettingsPage(
            modifier = Modifier.weight(1f),
            sectionColumns = layout.sectionColumns,
            scrollState = scrollState,
            contentPadding = contentPadding.only(start = true, end = true, bottom = true),
            // Two columns, so that the meter is no longer than it can be read at, centered on the window with the strings under it.
            headerColumns = 2,
            isCentered = true,
            header = {
                TunerReading(
                    modifier = Modifier.padding(top = TOOL_GROUP_GAP - PAGE_TOP_PADDING, bottom = PAGE_TOP_PADDING),
                    isShown = notice == null,
                    state = state,
                    notation = notation,
                    referencePitch = config.referencePitch,
                )
                AnimatedSettingsRow(value = notice) { shownNotice ->
                    TunerNoticeCard(
                        notice = shownNotice,
                        permission = permission,
                        hasStrings = config.tuning != null,
                        onListen = holders.tunerController::requestMicrophone,
                    )
                }
                TunerInputIssueMessage(issue = issue, permission = permission)
                TunerStringsSetting(
                    config = config,
                    notation = notation,
                    tone = tone,
                    heardNote = heardNote,
                    tunedNotes = tunedNotes,
                    isTitled = false,
                    onToggleTone = holders.tunerController::toggleTunerTone,
                )
            },
        )
    }
}

/** The [TunerDisplay], shown while nothing stands in its place ([isShown]). */
@Composable
private fun TunerReading(
    modifier: Modifier,
    isShown: Boolean,
    state: State<TunerState>,
    notation: ChordNotation,
    referencePitch: Int,
) = AnimatedVisibility(
    visible = isShown,
    enter = fadeIn() + expandVertically(),
    exit = fadeOut() + shrinkVertically(),
) {
    TunerDisplay(
        modifier = modifier,
        state = state,
        notation = notation,
        referencePitch = referencePitch,
        isCompact = interfaceWindowSize.height < SHORT_WINDOW_HEIGHT,
    )
}

/** The instrument pill, dimmed while the tuner reads every note, with the reference pitch at the end of its line. */
@Composable
private fun TunerInstrumentRow(
    modifier: Modifier,
    preferences: UserPreferences,
    notation: ChordNotation,
    mode: TunerSettings.Mode,
    referencePitch: Int,
    isReferenceTonePlaying: Boolean,
    onInstrumentClicked: () -> Unit,
    onTuningClicked: () -> Unit,
    onReferencePitchChanged: (Int) -> Unit,
    onToggleReferenceTone: () -> Unit,
) = ToolInstrumentSetting(
    modifier = modifier,
    instrument = preferences.instrument,
    tuning = preferences.instrumentTuning,
    notation = notation,
    isEnabled = isInstrumentHeard(mode = mode, instrumentTuning = preferences.instrumentTuning),
    onInstrumentClicked = onInstrumentClicked,
    onTuningClicked = onTuningClicked,
) {
    ReferencePitchControls(
        referencePitch = referencePitch,
        notation = notation,
        isReferenceTonePlaying = isReferenceTonePlaying,
        onReferencePitchChanged = onReferencePitchChanged,
        onToggleReferenceTone = onToggleReferenceTone,
        isTabChromePart = true,
    )
}

/**
 * The mode toggle under the reference pitch's play circle, its end where the circle's is. The keyboard and Other are
 * read note by note either way, so it fades out for them, but its line stays: the display under it never moves.
 */
@Composable
private fun TunerModeLine(
    modifier: Modifier,
    mode: TunerSettings.Mode,
    isShown: Boolean,
    onModeSelected: (TunerSettings.Mode) -> Unit,
) = Box(
    modifier = modifier
        .fillMaxWidth()
        // Parted from the play circle above it, which it would otherwise read as hanging from.
        .padding(top = 8.dp, end = NEW_ITEM_BUTTON_END_INSET)
        .height(TUNER_MODE_TOGGLE_HEIGHT),
    contentAlignment = Alignment.CenterEnd,
) {
    AnimatedVisibility(
        visible = isShown,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        TunerModeToggle(
            mode = mode,
            onModeSelected = onModeSelected,
        )
    }
}
