/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.midi.implementation

import com.pandulapeter.campfire.midi.testing.device.BankedSynth
import com.pandulapeter.campfire.midi.testing.device.HxStompXl
import com.pandulapeter.campfire.midi.testing.device.KorgPa
import com.pandulapeter.campfire.midi.testing.device.SimulatedDevice
import javax.sound.midi.MidiMessage
import javax.sound.midi.MidiSystem
import javax.sound.midi.Receiver
import kotlin.time.TimeSource

/**
 * Stands a simulated device behind an output of the system, for the real app to list and send to, and prints what it gets
 * and the sound it is on: `./gradlew :libs:midi:implementation:simulateMidiDevice --args="korg"`, until it is stopped.
 *
 * On macOS and Linux the output is a virtual one made here, called what the second argument says. On Windows, which has none, it is
 * the far end of a loopMIDI cable of that name, read through Java, so that our own native code is not checked by itself.
 */
fun main(arguments: Array<String>) {
    val (device, sound) = when (val kind = arguments.firstOrNull() ?: "korg") {
        "korg" -> KorgPa().let { it to { "SongBook entry ${it.songBookEntry}" } }
        "stomp" -> HxStompXl().let { it to { "preset ${it.display}" } }
        "synth" -> BankedSynth().let { it to { "${it.sound}" } }
        else -> error("\"$kind\" is not korg, stomp, or synth.")
    }
    val name = arguments.getOrNull(1) ?: "Campfire simulated device"
    if (System.getProperty("os.name").startsWith("Windows")) {
        listenThroughJava(name) { device.take(it, sound) }
    } else {
        val status = VirtualDestination.create(name)
        check(status == 0) { "The virtual output could not be made: $status" }
        println("READY $name")
        generateSequence { VirtualDestination.read().takeIf { it >= 0 } }.midiMessages().forEach { device.take(it, sound) }
    }
}

private fun SimulatedDevice.take(bytes: List<Int>, sound: () -> String) {
    val unexpected = unexpected.size
    val ignored = ignored.size
    receive(bytes, TimeSource.Monotonic.markNow())
    val answer = when {
        this.unexpected.size > unexpected -> "not in the model"
        this.ignored.size > ignored -> "ignored"
        else -> sound()
    }
    println("${bytes.joinToString(" ") { "%02X".format(it) }} | $answer")
}

private fun listenThroughJava(name: String, onMessage: (List<Int>) -> Unit) {
    val input = MidiSystem.getMidiDeviceInfo().map(MidiSystem::getMidiDevice).firstOrNull { it.deviceInfo.name == name && it.maxTransmitters != 0 }
        ?: error("There is no input called \"$name\": make a cable of that name in loopMIDI.")
    input.open()
    input.transmitter.receiver = object : Receiver {
        override fun send(message: MidiMessage, timeStamp: Long) = onMessage(message.message.take(message.length).map { it.toInt() and 0xFF })

        override fun close() = Unit
    }
    println("READY $name")
    Thread.currentThread().join()
}

/** The bytes cut into whole channel messages, which is all the devices know. */
private fun Sequence<Int>.midiMessages() = sequence {
    val message = mutableListOf<Int>()
    forEach { byte ->
        if (byte >= 0x80) message.clear()
        message += byte
        if (message.size == if (message.first() in 0xC0..0xDF) 2 else 3) {
            yield(message.toList())
            message.clear()
        }
    }
}
