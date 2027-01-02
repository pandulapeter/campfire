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

import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.preferences.MidiDevice
import com.pandulapeter.campfire.data.model.preferences.MidiDeviceOutput
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.domain.api.preferences.UpdateUserPreferencesUseCase
import com.pandulapeter.campfire.midi.api.Midi
import com.pandulapeter.campfire.midi.api.model.MidiFailure
import com.pandulapeter.campfire.midi.api.model.MidiListing
import com.pandulapeter.campfire.midi.api.model.MidiOutput
import com.pandulapeter.campfire.midi.api.model.MidiSending
import com.pandulapeter.campfire.midi.api.model.MidiStep
import com.pandulapeter.campfire.midi.api.model.MidiTarget
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import com.pandulapeter.campfire.presentation.ui.state.PendingWrites
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MidiControllerTest {

    private val preferences = MutableStateFlow<UserPreferences?>(
        testPreferences().copy(
            midiDevices = mapOf("korg" to MidiDevice(name = "Korg", channel = 15, kindId = MidiDevice.Kind.KORG_PA_SONG_BOOK.id), "helix" to MidiDevice(name = "Helix"), "theirs" to MidiDevice(name = "Theirs")),
            midiOutputs = mapOf("korg" to MidiDeviceOutput(name = "Korg"), "helix" to MidiDeviceOutput(name = "Helix")),
            midiNumbers = mapOf(
                "a.cho" to mapOf("korg" to listOf(1234), "helix" to listOf(17), "theirs" to listOf(3)),
                "b.cho" to mapOf("korg" to listOf(7)),
            ),
        ),
    )
    private val midi = RecordingMidi()
    private lateinit var messageSink: MessageSink
    private lateinit var pendingWrites: PendingWrites

    private fun TestScope.controller(): MidiController {
        messageSink = MessageSink(backgroundScope)
        pendingWrites = PendingWrites(backgroundScope, DELAY, writePreferences = {}, storePreferences = {}, awaitLaunchedWrites = messageSink::awaitWrites)
        return MidiController(
            scope = backgroundScope,
            midi = midi,
            userPreferences = preferences,
            updateUserPreferences = object : UpdateUserPreferencesUseCase {
                override suspend fun invoke(update: (UserPreferences) -> UserPreferences) {
                    preferences.value = preferences.value?.let(update)
                }
            },
            messageSink = messageSink,
            pendingWrites = pendingWrites,
        )
    }

    private val message get() = messageSink.messageQueue.value.singleOrNull()?.value as Message.MidiDevicesNotReached?

    @Test
    fun `a song opened tells each device with an output here its own number`() = runTest {
        controller().onSongOpened("a.cho")
        runCurrent()
        assertEquals(setOf("korg", "helix"), midi.sent.map { it.first }.toSet())
        assertEquals(4, midi.sent.single { it.first == "korg" }.second.size)
        assertEquals(1, midi.sent.single { it.first == "helix" }.second.size)
        assertTrue(messageSink.messageQueue.value.isEmpty())
    }

    @Test
    fun `a song with no number or followed from a link and a platform without MIDI send nothing and ask nothing`() = runTest {
        val controller = controller()
        controller.onSongOpened("c.cho")
        val followed = FollowedName(key = "k3jq7abcdz2m5x6y", fileName = "a.cho").toString()
        controller.onSongOpened(followed)
        midi.isSupported = false
        controller.onSongOpened("a.cho")
        runCurrent()
        assertTrue(midi.sent.isEmpty())
        assertEquals(0, midi.accessRequests)
    }

    @Test
    fun `a song opened before the preferences are read is sent once they are`() = runTest {
        val read = preferences.value
        preferences.value = null
        controller().onSongOpened("b.cho")
        runCurrent()
        assertTrue(midi.sent.isEmpty())
        preferences.value = read
        runCurrent()
        assertEquals(listOf("korg"), midi.sent.map { it.first })
    }

    @Test
    fun `a device not reached is told of once until it is reached and again after that`() = runTest {
        val controller = controller()
        midi.answers["korg"] = MidiSending.Failed(MidiFailure.Missing)
        controller.onSongOpened("a.cho")
        runCurrent()
        assertEquals(listOf("Korg" to MidiDeviceState.NOT_CONNECTED), message?.devices)
        // The next song takes the message away, and being told once is enough.
        controller.onSongOpened("b.cho")
        runCurrent()
        assertNull(message)
        midi.answers.clear()
        controller.onSongOpened("a.cho")
        runCurrent()
        midi.answers["korg"] = MidiSending.NotAnswering
        controller.onSongOpened("b.cho")
        runCurrent()
        assertEquals(listOf("Korg" to MidiDeviceState.NOT_ANSWERING), message?.devices)
    }

    @Test
    fun `Send again sends to the devices not reached alone and says so again where it fails again`() = runTest {
        val controller = controller()
        midi.answers["korg"] = MidiSending.Failed(MidiFailure.InUse)
        controller.onSongOpened("a.cho")
        runCurrent()
        val first = message
        midi.sent.clear()
        first?.sendAgain?.invoke()
        runCurrent()
        assertEquals(listOf("korg"), midi.sent.map { it.first })
        assertFalse(first === message)
        assertEquals(listOf("Korg" to MidiDeviceState.IN_USE), message?.devices)
    }

    @Test
    fun `several devices are one message and only its button asks for a permission that is missing`() = runTest {
        val controller = controller()
        midi.answers["korg"] = MidiSending.Failed(MidiFailure.NotAllowed)
        midi.answers["helix"] = MidiSending.Ambiguous
        controller.onSongOpened("a.cho")
        runCurrent()
        assertEquals(2, message?.devices?.size)
        assertEquals(true, message?.isAccessMissing)
        assertEquals(0, midi.accessRequests)
        midi.sent.clear()
        message?.sendAgain?.invoke()
        runCurrent()
        assertEquals(1, midi.accessRequests)
        assertEquals(2, midi.sent.size)
    }

    @Test
    fun `what came of an earlier song is not said over a later one`() = runTest {
        val controller = controller()
        val answer = CompletableDeferred<Unit>()
        midi.gate = answer
        midi.answers["korg"] = MidiSending.NotAnswering
        controller.onSongOpened("b.cho")
        runCurrent()
        midi.gate = null
        midi.answers.clear()
        controller.onSongOpened("a.cho")
        runCurrent()
        midi.answers["korg"] = MidiSending.NotAnswering
        answer.complete(Unit)
        runCurrent()
        assertNull(message)
    }

    @Test
    fun `a typed number is written and sent once it holds still and not before`() = runTest {
        val controller = controller()
        controller.typeNumbers("c.cho", "helix", listOf(1))
        advanceTimeBy(DELAY / 2)
        controller.typeNumbers("c.cho", "helix", listOf(12))
        advanceTimeBy(DELAY / 2)
        runCurrent()
        assertTrue(midi.sent.isEmpty())
        advanceTimeBy(DELAY)
        runCurrent()
        assertEquals(listOf(12), preferences.value?.midiNumbers?.get("c.cho")?.get("helix"))
        assertEquals(listOf("helix"), midi.sent.map { it.first })
    }

    @Test
    fun `closing the sheet settles what was typed at once and an emptied field removes the number and sends nothing`() = runTest {
        val controller = controller()
        controller.typeNumbers("b.cho", "korg", listOf(null))
        assertTrue(pendingWrites.isHoldingUnwritten)
        controller.settleTypedNumbers()
        advanceTimeBy(DELAY * 2)
        runCurrent()
        assertFalse(pendingWrites.isHoldingUnwritten)
        assertNull(preferences.value?.midiNumbers?.get("b.cho"))
        assertTrue(midi.sent.isEmpty())
    }

    @Test
    fun `a permission given after the player turned to another song sends nothing of the one before`() = runTest {
        val controller = controller()
        midi.answers["korg"] = MidiSending.Failed(MidiFailure.NotAllowed)
        controller.onSongOpened("a.cho")
        runCurrent()
        val sendAgain = checkNotNull(message).sendAgain
        sendAgain()
        controller.onSongOpened("b.cho")
        midi.sent.clear()
        runCurrent()
        assertEquals(1, midi.accessRequests)
        assertEquals(1, midi.sent.size)
    }

    @Test
    fun `a permission refused is said so once asked for and no more offered`() = runTest {
        val controller = controller()
        midi.answers["korg"] = MidiSending.Failed(MidiFailure.NotAllowed)
        midi.isAccessGiven = false
        controller.onSongOpened("a.cho")
        runCurrent()
        assertEquals(false, message?.isRefused)
        message?.sendAgain?.invoke()
        runCurrent()
        assertEquals(true, message?.isRefused)
        assertTrue(controller.isAccessRefused.value)
    }

    @Test
    fun `Send again right after typing writes the number and sends it once`() = runTest {
        val controller = controller()
        controller.typeNumbers("c.cho", "helix", listOf(12))
        controller.sendAgain("c.cho", "helix", listOf(12))
        advanceTimeBy(DELAY * 2)
        runCurrent()
        assertEquals(listOf(12), preferences.value?.midiNumbers?.get("c.cho")?.get("helix"))
        assertEquals(1, midi.sent.size)
    }

    @Test
    fun `a number still being typed is written as the app is left`() = runTest {
        val controller = controller()
        controller.typeNumbers("c.cho", "korg", listOf(99))
        pendingWrites.flushAll()
        assertEquals(listOf(99), preferences.value?.midiNumbers?.get("c.cho")?.get("korg"))
    }

    @Test
    fun `setting a device up sends nothing and removing it keeps the songs’ numbers`() = runTest {
        val controller = controller()
        controller.addDevice(MidiOutput(name = "Nord", handle = 0, uniqueId = "n"))
        runCurrent()
        val id = preferences.value?.midiDevices?.entries?.single { it.value.name == "Nord" }?.key
        assertEquals(MidiDeviceOutput(name = "Nord", uniqueId = "n"), preferences.value?.midiOutputs?.get(id))
        controller.changeDevice("korg") { copy(channel = 3) }
        controller.setOutput("helix", null)
        controller.removeDevice("korg")
        runCurrent()
        assertEquals(setOf("helix", "theirs", id), preferences.value?.midiDevices?.keys?.toSet<String?>())
        assertEquals(setOf(id), preferences.value?.midiOutputs?.keys?.toSet<String?>())
        assertEquals(listOf(1234), preferences.value?.midiNumbers?.get("a.cho")?.get("korg"))
        assertTrue(midi.sent.isEmpty())
    }

    /** Answers each sender with what [answers] has for it, once [gate] opens. */
    private class RecordingMidi : Midi {
        override var isSupported = true
        val sent = mutableListOf<Pair<String, List<MidiStep>>>()
        val answers = mutableMapOf<String, MidiSending>()
        var gate: CompletableDeferred<Unit>? = null
        var accessRequests = 0

        var isAccessGiven = true

        override suspend fun requestAccess() = isAccessGiven.also { accessRequests++ }

        override suspend fun outputs() = MidiListing.Found(emptyList())

        override suspend fun send(sender: String, target: MidiTarget, steps: List<MidiStep>): MidiSending {
            sent += sender to steps
            gate?.await()
            return answers[sender] ?: MidiSending.Sent
        }
    }

    private companion object {
        const val DELAY = 500L
    }
}
