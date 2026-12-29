/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.songDisplay

import kotlinx.coroutines.delay
import com.pandulapeter.campfire.presentation.ui.components.rememberArrivalFlash
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.settings
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.audience.AudienceController
import com.pandulapeter.campfire.presentation.ui.components.only
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeController
import com.pandulapeter.campfire.presentation.ui.preferences.PreferencesContent
import com.pandulapeter.campfire.presentation.ui.preferences.PreferencesFrame
import com.pandulapeter.campfire.presentation.ui.dialogs.PreferencesPage
import com.pandulapeter.campfire.presentation.ui.dialogs.preferencesPages
import com.pandulapeter.campfire.presentation.ui.preferences.shownPreferencesPage
import kotlinx.coroutines.launch
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController
import com.pandulapeter.campfire.presentation.ui.tuner.TunerController

/**
 * Settings' General, Song, Chords, Metronome, Backing, and Audience tabs as one sheet over the screen it was opened from
 * ([DialogType.Preferences]), with only the pages that change something there: the same rows, written at once as they are there, so the screen behind the sheet changes as a
 * switch is flipped. It opens on the page its caller names, as tall as that page; each page scrolls on its own above the
 * buttons that pick another ([PreferencesFrame]), which stay pinned at the bottom of the sheet.
 */
@Composable
fun PreferencesSheet(
    preferencesController: PreferencesController,
    metronomeController: MetronomeController,
    tunerController: TunerController,
    audienceController: AudienceController,
    dialogHost: DialogHost,
    dialog: DialogType.Preferences,
) {
    val userPreferences by preferencesController.userPreferences.collectAsStateWithLifecycle()
    val isPerformanceModeEnabled by preferencesController.isPerformanceModeEnabled.collectAsStateWithLifecycle()
    val audienceTargets by audienceController.targets.collectAsStateWithLifecycle()
    val pages = preferencesPages(context = dialog.context, userPreferences = userPreferences, isAudienceScreenSupported = audienceTargets != null)
    var selectedPage by rememberSaveable { mutableStateOf(dialog.page) }
    val readOnlyFlash = rememberArrivalFlash()
    // Once per opening, a rotation not playing it again.
    var isFlashOwed by rememberSaveable { mutableStateOf(dialog.isReadOnlyHighlighted) }
    LaunchedEffect(Unit) {
        if (isFlashOwed) {
            delay(SHEET_ARRIVAL_MILLIS)
            isFlashOwed = false
            readOnlyFlash.flash(holdMillis = READ_ONLY_FLASH_HOLD_MILLIS)
        }
    }
    CampfireBottomSheet(
        title = stringResource(Res.string.settings),
        onDismiss = { dialogHost.dismissSheet(dialog) },
    ) { contentPadding ->
        // One per page, so that a page picked opens where it was left (at its top the first time), as Settings' pages do.
        val scrollStates = PreferencesPage.entries.associateWith { rememberScrollState() }
        val coroutineScope = rememberCoroutineScope()
        PreferencesFrame(
            modifier = Modifier.weight(1f, fill = false),
            pages = pages,
            selectedPage = selectedPage,
            isKeyboard = userPreferences?.instrument == UserPreferences.Instrument.KEYBOARD,
            buttonsPadding = contentPadding.only(bottom = true),
            // The page already open is taken to its top, as a tab pressed again is everywhere else.
            onPageSelected = { page ->
                if (page == shownPreferencesPage(pages, selectedPage)) {
                    coroutineScope.launch { scrollStates.getValue(page).animateScrollTo(0) }
                } else {
                    selectedPage = page
                }
            },
        ) {
            PreferencesContent(
                scrollStates = scrollStates,
                fadeColor = sheetContainerColor(),
                preferencesController = preferencesController,
                metronomeController = metronomeController,
                tunerController = tunerController,
                userPreferences = userPreferences,
                isPerformanceModeEnabled = isPerformanceModeEnabled,
                pages = pages,
                selectedPage = selectedPage,
                readOnlyFlash = readOnlyFlash,
                areSongPartsShown = dialog.context.playsSongParts,
                // Over this sheet rather than in its place, so that picking one comes back here (DialogStack).
                showDialog = dialogHost::showDialog,
            )
        }
    }
}

/** The sheet has slid in by then, so that the flash is not spent on a switch still moving. */
private const val SHEET_ARRIVAL_MILLIS = 450L

/** Longer than a jump's: the eye has a whole sheet to look over first. */
private const val READ_ONLY_FLASH_HOLD_MILLIS = 900L
