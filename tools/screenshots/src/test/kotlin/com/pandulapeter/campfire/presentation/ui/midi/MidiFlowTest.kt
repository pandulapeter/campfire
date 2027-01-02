/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.midi

import com.pandulapeter.campfire.data.repository.api.SongRepository
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import kotlinx.coroutines.runBlocking
import org.koin.mp.KoinPlatform
import java.io.File
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.performTextInput
import com.pandulapeter.campfire.midi.api.MidiPorts
import com.pandulapeter.campfire.midi.testing.SimulatedMidiPorts
import com.pandulapeter.campfire.midi.testing.SimulatedOutput
import com.pandulapeter.campfire.midi.testing.device.KorgPa
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.midi
import com.pandulapeter.campfire.presentation.resources.midi_kind_korg
import com.pandulapeter.campfire.presentation.resources.midi_send_again
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.openSettingsCategory
import com.pandulapeter.campfire.screenshots.openSong
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.koin.dsl.module
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.TimeSource

/** A keyboard set up in Settings, given a song's entry on its sheet, and following the song from then on, over simulated MIDI. */
@OptIn(ExperimentalTestApi::class)
internal class MidiFlowTest {

    private var korg = KorgPa()
    private var output = SimulatedOutput(name = KEYBOARD, device = korg)
    private var ports = SimulatedMidiPorts(TimeSource.Monotonic, output)
    private val fakes = module { single<MidiPorts> { ports } }

    /** Messages that reached the keyboard, counted on the app's threads and read on the test's. */
    private val sentCount = AtomicInteger()

    @Test
    fun `a keyboard set up in Settings opens the entry typed for a song each time the song is opened`() = listOf(TestWindow.PHONE, TestWindow.DESKTOP).forEach { window ->
        korg = KorgPa()
        output = SimulatedOutput(name = KEYBOARD, device = korg)
        ports = SimulatedMidiPorts(TimeSource.Monotonic, output)
        sentCount.set(0)
        runAppTest(window = window, extraFakes = listOf(fakes)) {
            output.beforeMessage = { sentCount.incrementAndGet() }
            setUpKeyboard()
            openSong()
            openMidiSheet()
            onNode(hasSetTextAction()).performTextInput("412")
            waitUntil(timeoutMillis = WAIT_MILLIS) { korg.songBookEntry == 412 }
            pressBack()
            pressBack()
            val sentBefore = sentCount.get()
            openSong()
            waitUntil(timeoutMillis = WAIT_MILLIS) { sentCount.get() == 2 * sentBefore }
            assertEquals(412, korg.songBookEntry)
            // Typed over the number that is there.
            openMidiSheet()
            onNode(hasSetTextAction()).performTextInput("۳۵")
            waitUntil(timeoutMillis = WAIT_MILLIS) { korg.songBookEntry == 35 }
            assertEquals(emptyList(), korg.unexpected)
        }
    }

    @Test
    fun `a keyboard that is not there is named over the song in fullscreen and read only mode too and Send again reaches it`() =
        runAppTest(extraFakes = listOf(fakes)) {
            output.beforeMessage = { sentCount.incrementAndGet() }
            setUpKeyboard()
            openSong()
            openMidiSheet()
            onNode(hasSetTextAction()).performTextInput("7")
            waitUntil(timeoutMillis = WAIT_MILLIS) { korg.songBookEntry == 7 }
            pressBack()
            pressBack()
            output.isPluggedIn = false
            runOnIdle { viewModel.preferencesController.setPerformanceModeEnabled(true) }
            openSong()
            runOnIdle { viewModel.navigator.songFullscreen.enter() }
            waitUntil(timeoutMillis = WAIT_MILLIS) { onAllNodes(hasText(KEYBOARD, substring = true)).fetchSemanticsNodes().isNotEmpty() }
            val sentBefore = sentCount.get()
            output.isPluggedIn = true
            tap(hasText(string(Res.string.midi_send_again)) and hasClickAction())
            waitUntil(timeoutMillis = WAIT_MILLIS) { sentCount.get() == 2 * sentBefore }
            assertEquals(emptyList(), korg.unexpected)
        }

    @Test
    fun `songs a sync takes out of the setlist being played send nothing and the next one turned to does`() =
        runAppTest(
            libraryFiles = ('a'..'d').associate { "songs/nobody-$it.cho" to "{title: Song $it}\n{artist: Nobody}\n\nOne line of $it\n".encodeToByteArray() } +
                ("setlists/friday.setlist.json" to """{"title": "Friday", "songs": [${('a'..'d').joinToString { """{"file": "nobody-$it.cho"}""" }}]}""".encodeToByteArray()),
            extraFakes = listOf(fakes),
        ) {
            output.beforeMessage = { sentCount.incrementAndGet() }
            setUpKeyboard()
            waitUntil(timeoutMillis = WAIT_MILLIS) { viewModel.setlistsController.setlistsWithSongs.value.setlists.any { it.songs.size > 3 } }
            val setlist = viewModel.setlistsController.setlistsWithSongs.value.setlists.first { it.songs.size > 3 }
            val names = setlist.songs.map { it.fileName }
            val deviceId = checkNotNull(viewModel.userPreferences.value).midiDevices.keys.single()
            runOnIdle { names.forEachIndexed { index, name -> viewModel.midiController.typeNumbers(name, deviceId, listOf(100 + index)) } }
            waitUntil(timeoutMillis = WAIT_MILLIS) { viewModel.userPreferences.value?.midiNumbers?.size == names.size }
            runOnIdle { viewModel.navigator.openSongInSetlist(setlist, setlist.songs[1]) }
            waitUntil(timeoutMillis = WAIT_MILLIS) { korg.songBookEntry == 101 }
            fun shown() = (viewModel.navigator.backStack.last() as CampfireDestination.SongDetails).let(viewModel.navigator::currentSongFileName)
            waitForIdle()
            val sentBefore = sentCount.get()
            listOf(names[1], names[0]).forEach { name ->
                check(File(songsFolder, name).delete())
                runBlocking { KoinPlatform.getKoin().get<SongRepository>().refresh(setOf(name)) }
                waitUntil(timeoutMillis = WAIT_MILLIS) { viewModel.libraryState.allSongs.value.none { it.fileName == name } && shown() == names[2] }
                waitForIdle()
            }
            mainClock.advanceTimeBy(1_000)
            waitForIdle()
            assertEquals(sentBefore, sentCount.get())
            assertEquals(101, korg.songBookEntry)
            onRoot().performTouchInput { swipeLeft() }
            waitUntil(timeoutMillis = WAIT_MILLIS) { korg.songBookEntry == 103 }
            assertEquals(emptyList(), korg.unexpected)
        }

    @Test
    fun `a device is renamed by what is typed into its name`() = runAppTest(extraFakes = listOf(fakes)) {
        setUpKeyboard()
        val deviceId = checkNotNull(viewModel.userPreferences.value).midiDevices.keys.single()
        runOnIdle { viewModel.dialogHost.setVisibleDialog(DialogType.MidiDeviceName(deviceId = deviceId, name = KEYBOARD)) }
        waitForIdle()
        onNode(hasSetTextAction()).performTextInput(" on top")
        tap(hasText(string(Res.string.save)) and hasClickAction())
        waitUntil(timeoutMillis = WAIT_MILLIS) { viewModel.userPreferences.value?.midiDevices?.get(deviceId)?.name == "$KEYBOARD on top" }
    }

    private fun AppTestScope.setUpKeyboard() {
        openSettingsCategory(string(Res.string.midi))
        waitUntil(timeoutMillis = WAIT_MILLIS) { onAllNodes(hasText(KEYBOARD) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        tap(hasText(KEYBOARD) and hasClickAction())
        val korgPreset = hasText(string(Res.string.midi_kind_korg)) and isSelectable()
        waitUntil(timeoutMillis = WAIT_MILLIS) { onAllNodes(korgPreset).fetchSemanticsNodes().isNotEmpty() }
        tap(korgPreset)
        repeat(2) { pressBack() }
    }

    private fun AppTestScope.openMidiSheet() {
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.midi)) and hasClickAction())
    }

    private companion object {
        const val KEYBOARD = "Pa1000 KEYBOARD"
        const val WAIT_MILLIS = 10_000L
    }
}
