/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.metronome

import androidx.compose.runtime.mutableIntStateOf
import androidx.lifecycle.SavedStateHandle
import com.pandulapeter.campfire.chordpro.model.Chord
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.chords.ChordLibraryState
import com.pandulapeter.campfire.presentation.ui.chords.model.SongChord
import com.pandulapeter.campfire.presentation.ui.components.SearchState
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.navigation.Navigator
import com.pandulapeter.campfire.presentation.ui.navigation.OnboardingStep
import com.pandulapeter.campfire.presentation.ui.scales.ScaleLibraryState
import com.pandulapeter.campfire.presentation.ui.state.SavedStateStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class SoundLifetimeTest {

    private var soundStops = 0
    private var tunerStops = 0
    private var phraseStops = 0
    private val coverings = mutableListOf<Boolean>()

    private fun soundLifetime(scope: CoroutineScope): Pair<Navigator, DialogHost> {
        val dialogHost = DialogHost(scope)
        val soundLifetime = SoundLifetime(
            stopSound = { soundStops++ },
            stopTuner = { tunerStops++ },
            stopPhrase = { phraseStops++ },
            coverSound = { coverings += it },
            dismissTunerSheet = { dialogHost.dismissWithDialogsOver(DialogType.Tuner) },
        )
        dialogHost.addBeforeDialogChange(soundLifetime::onBeforeDialogChange)
        val navigator = Navigator(
            savedStateStore = SavedStateStore(SavedStateHandle(), scope),
            dialogHost = dialogHost,
            songsSearch = { SearchState() },
            setlistsSearch = { SearchState() },
            importReportSearch = { SearchState(isInitiallyOpen = true) },
            chordLibrary = { ChordLibraryState(keyIndex = mutableIntStateOf(0)) },
            scaleLibrary = { ScaleLibraryState(keyIndex = mutableIntStateOf(0)) },
            onboardingSteps = { listOf(OnboardingStep.WELCOME) },
            topLevelDestinations = { CampfireDestination.TopLevel.entries },
            userPreferences = { null as UserPreferences? },
            hasUnsavedEditorText = { false },
            unsavedChangesQuestion = { null },
            isSetlistReordering = { false },
            endSetlistReordering = {},
            isSongSelecting = { false },
            endSongSelection = {},
            onTransitionEnded = {},
        )
        navigator.addOnBackStackChanged(soundLifetime::onBackStackChanged)
        return navigator to dialogHost
    }

    @Test
    fun `leaving the song a click was started on stops it`() = runTest {
        val (navigator, _) = soundLifetime(backgroundScope)
        navigator.updateBackStack { add(song()) }
        val stopsWhileOpen = soundStops
        navigator.updateBackStack { removeAt(lastIndex) }
        assertEquals(stopsWhileOpen + 1, soundStops)
    }

    @Test
    fun `leaving the Backing screen or a song opened over it stops the engine and its backing with it`() = runTest {
        val (navigator, _) = soundLifetime(backgroundScope)
        navigator.updateBackStack { add(CampfireDestination.Backing) }
        val stopsWhileOpen = soundStops
        navigator.updateBackStack { add(song()) }
        assertEquals(stopsWhileOpen + 1, soundStops)
        navigator.updateBackStack { removeAt(lastIndex) }
        val stopsBack = soundStops
        navigator.updateBackStack { set(lastIndex, CampfireDestination.Songs) }
        assertEquals(stopsBack + 1, soundStops)
    }

    @Test
    fun `a sheet over the song leaves the click going`() = runTest {
        val (navigator, dialogHost) = soundLifetime(backgroundScope)
        navigator.updateBackStack { add(song()) }
        val stopsWhileOpen = soundStops
        dialogHost.showDialog(DialogType.Instrument)
        dialogHost.dismissDialog()
        assertEquals(stopsWhileOpen, soundStops)
    }

    @Test
    fun `opening the export screen or the tuner sheet stops the click`() = runTest {
        val (navigator, dialogHost) = soundLifetime(backgroundScope)
        navigator.updateBackStack { add(song()) }
        val stopsWhileOpen = soundStops
        dialogHost.showDialog(DialogType.Export())
        assertEquals(stopsWhileOpen + 1, soundStops)
        dialogHost.dismissDialog()
        dialogHost.showDialog(DialogType.Tuner)
        assertEquals(stopsWhileOpen + 2, soundStops)
    }

    @Test
    fun `the export screen and the tuner sheet cover the sound for as long as they are up`() = runTest {
        val (navigator, dialogHost) = soundLifetime(backgroundScope)
        navigator.updateBackStack { add(song()) }
        dialogHost.showDialog(DialogType.Export())
        assertEquals(true, coverings.last())
        dialogHost.dismissDialog()
        assertEquals(false, coverings.last())
        dialogHost.showDialog(DialogType.Tuner)
        assertEquals(true, coverings.last())
        dialogHost.dismissDialog()
        assertEquals(false, coverings.last())
    }

    @Test
    fun `another song arriving on top stops the tuner and closes its sheet`() = runTest {
        val (navigator, dialogHost) = soundLifetime(backgroundScope)
        navigator.updateBackStack { add(song()) }
        dialogHost.showDialog(DialogType.Tuner)
        val tunerStopsWhileOpen = tunerStops
        navigator.updateBackStack { add(song()) }
        assertEquals(null, dialogHost.visibleDialog.value)
        assertEquals(true, tunerStops > tunerStopsWhileOpen)
    }

    @Test
    fun `another song arriving on top closes the tuner sheet under its instrument’s choices too`() = runTest {
        val (navigator, dialogHost) = soundLifetime(backgroundScope)
        navigator.updateBackStack { add(song()) }
        dialogHost.showDialog(DialogType.Tuner)
        val tunerStopsWhileOpen = tunerStops
        dialogHost.showDialog(DialogType.Instrument)
        assertEquals(tunerStopsWhileOpen + 1, tunerStops)
        navigator.updateBackStack { add(song()) }
        assertEquals(emptyList(), dialogHost.openDialogs.value)
    }

    @Test
    fun `covering the scale sheet with a chord’s sheet stops the scale`() = runTest {
        val (_, dialogHost) = soundLifetime(backgroundScope)
        dialogHost.showDialog(DialogType.Scale(scaleId = "major", rootName = "C"))
        assertEquals(0, phraseStops)
        dialogHost.showDialog(DialogType.ChordReference(SongChord(name = "C", chord = Chord(root = 0, intervals = listOf(0, 4, 7)))))
        assertEquals(1, phraseStops)
    }

    @Test
    fun `covering the scale sheet with its instrument’s choices stops the scale`() = runTest {
        val (_, dialogHost) = soundLifetime(backgroundScope)
        dialogHost.showDialog(DialogType.Scale(scaleId = "major", rootName = "C", hasInstrumentPill = true))
        dialogHost.showDialog(DialogType.Instrument)
        assertEquals(1, phraseStops)
    }

    @Test
    fun `closing a chord’s sheet stops its chord and covering it with a scale’s does too`() = runTest {
        val (_, dialogHost) = soundLifetime(backgroundScope)
        val chordSheet = DialogType.ChordReference(SongChord(name = "C", chord = Chord(root = 0, intervals = listOf(0, 4, 7))))
        dialogHost.showDialog(chordSheet)
        dialogHost.dismissSheet(chordSheet)
        assertEquals(1, phraseStops)
        dialogHost.showDialog(chordSheet)
        dialogHost.showDialog(DialogType.Scale(scaleId = "major", rootName = "C"))
        assertEquals(2, phraseStops)
    }

    @Test
    fun `the tuner sheet over the Playing sheet stops listening once it is closed`() = runTest {
        val (_, dialogHost) = soundLifetime(backgroundScope)
        val playing = DialogType.Playing(
            song = Song(
                fileName = "song.cho",
                title = "Song",
                artist = "",
                key = null,
                transpose = 0,
                tags = emptyList(),
                languages = emptyList(),
                coverArtUrl = null,
                hasChords = true,
                canUpdateFileName = false,
                lastModified = 0,
                size = 0,
            ),
            setlistFileName = null,
        )
        dialogHost.showDialog(playing)
        dialogHost.showDialog(DialogType.Tuner)
        val tunerStopsWhileOpen = tunerStops
        dialogHost.dismissDialog()
        assertEquals(playing, dialogHost.visibleDialog.value)
        assertEquals(true, tunerStops > tunerStopsWhileOpen)
    }

    private fun song() = CampfireDestination.SongDetails(songFileNames = listOf("song.cho"), setlistFileName = null, initialIndex = 0)
}
