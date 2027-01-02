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

import androidx.compose.runtime.mutableStateMapOf
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.preferences.MidiDevice
import com.pandulapeter.campfire.data.model.preferences.MidiDeviceOutput
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.domain.api.preferences.UpdateUserPreferencesUseCase
import com.pandulapeter.campfire.midi.api.Midi
import com.pandulapeter.campfire.midi.api.model.MidiListing
import com.pandulapeter.campfire.midi.api.model.MidiOutput
import com.pandulapeter.campfire.midi.api.model.MidiSending
import com.pandulapeter.campfire.midi.api.model.MidiStep
import com.pandulapeter.campfire.midi.api.model.MidiTarget
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.state.PendingWrites
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.Uuid

/**
 * The player's MIDI devices, each told which of its sounds goes with a song as the song is opened ([onSongOpened]), or as the
 * player asks. Nothing else sends: what the player did not do must never change a sound on stage.
 */
class MidiController(
    private val scope: CoroutineScope,
    private val midi: Midi,
    private val userPreferences: StateFlow<UserPreferences?>,
    private val updateUserPreferences: UpdateUserPreferencesUseCase,
    private val messageSink: MessageSink,
    private val pendingWrites: PendingWrites,
) {

    /** Whether this platform can send at all: where it cannot, nothing of MIDI is shown. */
    val isSupported get() = midi.isSupported

    /**
     * The outputs there are, asked for only while a screen showing them is, since the first question creates the system's MIDI
     * client. Null until the first answer.
     */
    val listing: StateFlow<MidiListing?> = flow {
        var last: MidiListing? = null
        while (true) {
            val now = midi.outputs() ?: MidiListing.Unavailable(NO_ANSWER)
            if (now != last) println("MIDI: outputs: ${(now as? MidiListing.Found)?.outputs?.joinToString { it.name } ?: now}")
            last = now
            emit(now)
            delay(LISTING_INTERVAL)
        }
    }.stateIn(scope, SharingStarted.WhileSubscribed(), null)

    private val _lastSendings = MutableStateFlow(emptyMap<String, MidiSending>())

    /** What came of the last sound sent to each device, by its ID. */
    val lastSendings: StateFlow<Map<String, MidiSending>> = _lastSendings.asStateFlow()

    /** The devices the player has been told of as not reached, until one is: told at every song, it would only be in the way. */
    private val reportedDeviceIds = mutableSetOf<String>()

    /** Counts the songs opened, so that what came of an earlier one's sounds is not said over a later one. */
    private var openedCount = 0

    /** The numbers typed into the sheet that are neither written nor sent yet, and what does both once they hold still. */
    private val typedNumbers = mutableStateMapOf<NumberPlace, List<Int?>>()
    private val typedJobs = mutableMapOf<NumberPlace, Job>()

    init {
        val _ = pendingWrites.hold(isUnwritten = { typedNumbers.isNotEmpty() }) {
            typedNumbers.keys.toList().forEach { place -> takeTyped(place)?.let { write(place, it) } }
        }
    }

    /** Sends the numbers the song [songFileName] has to the devices here. A followed song has none. */
    fun onSongOpened(songFileName: String) {
        openedCount++
        // Its Send again is about the song before.
        messageSink.withdraw { it is Message.MidiDevicesNotReached }
        if (!isSupported || FollowedName.isFollowed(songFileName)) return
        scope.launch { sendSong(songFileName, deviceIds = null, isAsked = false) }
    }

    /** [send] from the sheet of the song [songFileName], with what was typed there and waits yet, which is then sent once. */
    fun sendAgain(songFileName: String, deviceId: String, numbers: List<Int?>) {
        val place = NumberPlace(songFileName, deviceId)
        if (typedNumbers[place] == null) send(deviceId, numbers) else settle(place)
    }

    /** Sends [numbers] to the device [deviceId], whose row says what came of it; nothing where they are not a whole sound. */
    fun send(deviceId: String, numbers: List<Int?>) {
        scope.launch { sendAll(listOfNotNull(userPreferences.filterNotNull().first().soundOf(deviceId, numbers))) }
    }

    /**
     * Takes [numbers] as the ones of the song [songFileName] for the device [deviceId]. They are written and sent once they have
     * held still, so that a number is heard as it is typed and not every digit of it is.
     */
    fun typeNumbers(songFileName: String, deviceId: String, numbers: List<Int?>) {
        val place = NumberPlace(songFileName, deviceId)
        typedNumbers[place] = numbers
        typedJobs.remove(place)?.cancel()
        typedJobs[place] = scope.launch {
            delay(pendingWrites.delayMillis)
            settle(place)
        }
    }

    /** Writes and sends at once what was typed last, for the sheet closing, which never leaves one unsent. */
    fun settleTypedNumbers() = typedNumbers.keys.toList().forEach(::settle)

    private fun settle(place: NumberPlace) {
        val numbers = takeTyped(place) ?: return
        println("MIDI: the song's number ${if (numbers.all { it == null }) "removed" else "set"}")
        messageSink.launch { write(place, numbers) }
        send(place.deviceId, numbers)
    }

    private fun takeTyped(place: NumberPlace): List<Int?>? {
        typedJobs.remove(place)?.cancel()
        return typedNumbers.remove(place)
    }

    private suspend fun write(place: NumberPlace, numbers: List<Int?>) =
        updateUserPreferences { it.withMidiNumbers(place.songFileName, place.deviceId, numbers) }

    private val _isAccessRefused = MutableStateFlow(false)

    /** Whether the system answered no when asked, which a browser goes on doing without asking the user again. */
    val isAccessRefused: StateFlow<Boolean> = _isAccessRefused.asStateFlow()

    /** Asks for the permission to use MIDI where the system wants the user asked. Only for a button of theirs. */
    fun requestAccess() {
        scope.launch { askForAccess() }
    }

    private suspend fun askForAccess() {
        _isAccessRefused.value = !midi.requestAccess()
    }

    /** Sets up the device behind [output], named after it until the player names it. */
    fun addDevice(output: MidiOutput) {
        println("MIDI: device added")
        val id = Uuid.random().toString()
        change { copy(midiDevices = midiDevices + (id to MidiDevice(name = output.name.ifBlank { UNNAMED })), midiOutputs = midiOutputs + (id to output.picked)) }
    }

    /** Changes how the device [deviceId] is set up, which sends nothing. */
    fun changeDevice(deviceId: String, change: MidiDevice.() -> MidiDevice) {
        forgetSending(deviceId)
        change {
            val changed = midiDevices[deviceId]?.change() ?: return@change this
            println("MIDI: device set up, ${changed.kindId}, channel ${changed.channel + 1}, first program ${changed.firstProgram}, first bank ${changed.firstBank}")
            copy(midiDevices = midiDevices + (deviceId to changed))
        }
    }

    /** Has the device [deviceId] reached through [output] on this installation, null for not at all. */
    fun setOutput(deviceId: String, output: MidiOutput?) {
        println("MIDI: output ${if (output == null) "taken away" else "picked"}")
        forgetSending(deviceId)
        change { copy(midiOutputs = if (output == null) midiOutputs - deviceId else midiOutputs + (deviceId to output.picked)) }
    }

    /** Removes the device [deviceId] everywhere the library is synced to; its songs keep their numbers (`MidiDevice`). */
    fun removeDevice(deviceId: String) {
        println("MIDI: device removed")
        forgetSending(deviceId)
        change { copy(midiDevices = midiDevices - deviceId, midiOutputs = midiOutputs - deviceId) }
    }

    private fun change(change: UserPreferences.() -> UserPreferences) {
        messageSink.launch { updateUserPreferences { it.change() } }
    }

    /** What came of a sound says nothing of a device set up anew, which is told of again where it is not reached. */
    private fun forgetSending(deviceId: String) {
        reportedDeviceIds -= deviceId
        _lastSendings.update { it - deviceId }
    }

    /**
     * Sends the song's numbers to [deviceIds], null for every device here, and says where one was not reached: once for a device
     * until it is, or whenever the player asked for it ([isAsked]), in one message however many there are.
     */
    private suspend fun sendSong(songFileName: String, deviceIds: Set<String>?, isAsked: Boolean) {
        val count = openedCount
        val preferences = userPreferences.filterNotNull().first()
        val sounds = preferences.midiDevicesHere.keys.filter { deviceIds == null || it in deviceIds }.mapNotNull { preferences.soundOf(songFileName, it) }
        val notReached = sendAll(sounds).mapNotNull { (sound, sending) -> sending.problem?.let { sound to it } }
        if (count != openedCount || notReached.isEmpty()) return
        val areNew = notReached.map { (sound, _) -> reportedDeviceIds.add(sound.deviceId) }.any { it }
        if (!areNew && !isAsked) return
        println("MIDI: ${notReached.size} of ${sounds.size} devices not reached: ${notReached.joinToString { (_, problem) -> problem.name }}")
        messageSink.withdraw { it is Message.MidiDevicesNotReached }
        messageSink.sendMessage(
            Message.MidiDevicesNotReached(
                devices = notReached.map { (sound, problem) -> sound.deviceName to problem },
                isAccessRefused = _isAccessRefused.value,
                sendAgain = {
                    val countAsPressed = openedCount
                    scope.launch {
                        // The press of a button that says so, which a browser wants before it asks.
                        if (notReached.any { (_, problem) -> problem == MidiDeviceState.NOT_ALLOWED }) askForAccess()
                        // Turned to another song while the system was asking.
                        if (countAsPressed != openedCount) return@launch
                        sendSong(songFileName, deviceIds = notReached.mapTo(mutableSetOf()) { (sound, _) -> sound.deviceId }, isAsked = true)
                    }
                },
            ),
        )
    }

    private suspend fun sendAll(sounds: List<Sound>): List<Pair<Sound, MidiSending>> = sounds.map { sound ->
        scope.async {
            val sending = midi.send(sender = sound.deviceId, target = sound.target, steps = sound.steps)
            if (sending != MidiSending.Superseded) _lastSendings.update { it + (sound.deviceId to sending) }
            if (sending == MidiSending.Sent) reportedDeviceIds -= sound.deviceId
            sound to sending
        }
    }.awaitAll()

    private fun UserPreferences.soundOf(songFileName: String, deviceId: String) = midiNumbers[songFileName]?.get(deviceId)?.let { soundOf(deviceId, it) }

    /** Null where the device has no output here, or cannot be told [numbers]: one is missing, or is none of its own. */
    private fun UserPreferences.soundOf(deviceId: String, numbers: List<Int?>): Sound? {
        val device = midiDevices[deviceId] ?: return null
        val output = midiOutputs[deviceId] ?: return null
        val steps = device.soundSelection?.stepsFor(channel = device.channel, values = numbers) ?: return null
        return Sound(deviceId = deviceId, deviceName = device.name, target = output.target, steps = steps)
    }

    private val MidiOutput.picked get() = MidiDeviceOutput(name = name, uniqueId = uniqueId)

    private class Sound(val deviceId: String, val deviceName: String, val target: MidiTarget, val steps: List<MidiStep>)

    private data class NumberPlace(val songFileName: String, val deviceId: String)

    private companion object {
        val LISTING_INTERVAL = 1.seconds

        /** For an output the system has no name for. */
        const val UNNAMED = "MIDI"

        /** In place of a system's error, for one that has not answered. */
        const val NO_ANSWER = Int.MIN_VALUE
    }
}
