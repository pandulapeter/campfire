/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalWasmJsInterop::class)

package com.pandulapeter.campfire.midi.implementation

import com.pandulapeter.campfire.midi.api.model.MidiFailure
import com.pandulapeter.campfire.midi.api.model.MidiListing
import com.pandulapeter.campfire.midi.api.model.MidiMessage
import com.pandulapeter.campfire.midi.api.model.MidiOpening
import com.pandulapeter.campfire.midi.api.model.MidiOutput
import com.pandulapeter.campfire.midi.api.model.MidiSending
import com.pandulapeter.campfire.midi.api.model.MidiStep
import com.pandulapeter.campfire.midi.api.model.MidiTarget
import kotlinx.coroutines.test.runTest
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The browser's side is a stand-in shaped as the Web MIDI standard has it, since headless Chrome refuses every page that asks
 * and has no device: what it cannot show is how a real browser strays from the standard.
 */
class WebMidiPortsTest {

    @BeforeTest
    fun install() = installWebMidi()

    @AfterTest
    fun remove() = removeWebMidi()

    @Test
    fun `a browser without Web MIDI is not supported and has no outputs`() = runTest {
        hideWebMidi()
        val ports = WebMidiPorts()
        assertFalse(ports.isSupported)
        assertEquals(MidiListing.Found(emptyList()), ports.outputs())
        assertFalse(ports.requestAccess())
    }

    @Test
    fun `the user is asked only on request and a refusal can be taken back`() = runTest {
        val ports = WebMidiPorts()
        assertTrue(ports.isSupported)
        assertEquals(MidiListing.NotAllowed, ports.outputs())
        assertEquals(MidiOpening.Failed(MidiFailure.NotAllowed), ports.open(OUTPUT))
        assertEquals(0, requestCount())
        setWebMidi(isGranted = false, isAllowedWhenAsked = false)
        assertFalse(ports.requestAccess())
        assertEquals(MidiListing.NotAllowed, ports.outputs())
        setWebMidi(isGranted = false, isAllowedWhenAsked = true)
        assertTrue(ports.requestAccess())
        assertEquals(MidiListing.Found(listOf(OUTPUT)), ports.outputs())
        assertEquals(2, requestCount())
    }

    @Test
    fun `what was allowed on an earlier visit needs no request`() = runTest {
        setWebMidi(isGranted = true, isAllowedWhenAsked = true)
        val ports = WebMidiPorts()
        assertEquals(MidiListing.Found(listOf(OUTPUT)), ports.outputs())
        val port = assertIs<MidiOpening.Opened>(ports.open(OUTPUT)).port
        assertNull(port.send(MESSAGE))
        port.close()
        assertEquals("open C0 5 close", webMidiCalls())
    }

    @Test
    fun `a refusal of what was allowed is one and a system without MIDI is not`() = runTest {
        setWebMidi(isGranted = true, isAllowedWhenAsked = true)
        val ports = WebMidiPorts()
        setWebMidiRequestError("NotAllowedError")
        assertEquals(MidiListing.NotAllowed, ports.outputs())
        setWebMidiRequestError("InvalidStateError")
        assertIs<MidiListing.Unavailable>(ports.outputs())
        assertFalse(ports.requestAccess())
        setWebMidiRequestError("")
        assertEquals(MidiListing.Found(listOf(OUTPUT)), ports.outputs())
    }

    @Test
    fun `a device unplugged is no longer listed and its port is dead`() = runTest {
        setWebMidi(isGranted = true, isAllowedWhenAsked = true)
        val ports = WebMidiPorts()
        assertEquals(MidiListing.Found(listOf(OUTPUT)), ports.outputs())
        val port = assertIs<MidiOpening.Opened>(ports.open(OUTPUT)).port
        setWebMidiOutput(state = "disconnected", openingError = "")
        assertEquals(MidiFailure.Missing, port.send(MESSAGE))
        port.close()
        assertEquals(MidiListing.Found(emptyList()), ports.outputs())
        assertEquals(MidiOpening.Failed(MidiFailure.Missing), ports.open(OUTPUT))
    }

    @Test
    fun `each of two outputs of one name can be picked`() = runTest {
        setWebMidi(isGranted = true, isAllowedWhenAsked = true)
        addWebMidiOutput()
        val midi = MidiImpl(WebMidiPorts())
        assertEquals(MidiListing.Found(listOf(OUTPUT, MidiOutput(name = "Synth 2", handle = 1))), midi.outputs())
        assertEquals(MidiSending.Sent, midi.send(sender = "synth", target = MidiTarget("Synth 2"), steps = listOf(MidiStep(MESSAGE))))
        assertEquals("second C0 5", webMidiCalls())
        assertEquals(MidiSending.Sent, midi.send(sender = "synth", target = MidiTarget("Synth"), steps = listOf(MidiStep(MESSAGE))))
        // Its closing may follow by now or not.
        assertEquals("second C0 5 open C0 5", webMidiCalls().removeSuffix(" close"))
    }

    @Test
    fun `an output another program holds is in use`() = runTest {
        setWebMidi(isGranted = true, isAllowedWhenAsked = true)
        val ports = WebMidiPorts()
        ports.outputs()
        setWebMidiOutput(state = "connected", openingError = "InvalidAccessError")
        assertEquals(MidiOpening.Failed(MidiFailure.InUse), ports.open(OUTPUT))
    }

    private companion object {
        private val MESSAGE = MidiMessage.programChange(channel = 0, program = 5)
        private val OUTPUT = MidiOutput(name = "Synth", handle = 0)
    }
}

private fun installWebMidi(): Unit = js(
    """{
        var fake = window.__fakeMidi = { isGranted: false, isAllowed: true, requests: 0, requestError: '', calls: [], openingError: '' };
        fake.output = {
            id: 'a1', name: 'Synth', state: 'connected',
            open: function () {
                if (fake.openingError) return Promise.reject(new DOMException('', fake.openingError));
                fake.calls.push('open');
                return Promise.resolve(fake.output);
            },
            send: function (bytes) { Array.from(bytes).forEach(function (byte) { fake.calls.push(byte.toString(16).toUpperCase()); }); },
            close: function () { fake.calls.push('close'); return Promise.resolve(fake.output); },
        };
        fake.outputs = [fake.output];
        Object.defineProperty(navigator, 'requestMIDIAccess', { configurable: true, value: function () {
            fake.requests++;
            if (fake.requestError) return Promise.reject(new DOMException('', fake.requestError));
            if (!fake.isGranted && !fake.isAllowed) return Promise.reject(new DOMException('', 'NotAllowedError'));
            return Promise.resolve({ outputs: new Map(fake.outputs.map(function (output) { return [output.id, output]; })) });
        } });
        Object.defineProperty(navigator, 'permissions', { configurable: true, value: {
            query: function () { return Promise.resolve({ state: fake.isGranted ? 'granted' : 'prompt' }); },
        } });
    }"""
)

/** Takes the stand-ins off the page's own navigator, whose prototype still has the browser's. */
private fun removeWebMidi(): Unit = js(
    """{
        delete navigator.requestMIDIAccess;
        delete navigator.permissions;
        delete window.__fakeMidi;
    }"""
)

private fun hideWebMidi(): Unit = js("Object.defineProperty(navigator, 'requestMIDIAccess', { configurable: true, value: undefined })")

private fun setWebMidi(isGranted: Boolean, isAllowedWhenAsked: Boolean): Unit = js(
    """{
        window.__fakeMidi.isGranted = isGranted;
        window.__fakeMidi.isAllowed = isAllowedWhenAsked;
    }"""
)

private fun setWebMidiOutput(state: String, openingError: String): Unit = js(
    """{
        window.__fakeMidi.output.state = state;
        window.__fakeMidi.openingError = openingError;
    }"""
)

private fun setWebMidiRequestError(error: String): Unit = js("{ window.__fakeMidi.requestError = error; }")

/** Another output of the first one's name, which only notes that it was opened and closes in silence. */
private fun addWebMidiOutput(): Unit = js(
    """{
        var fake = window.__fakeMidi;
        fake.outputs.push(Object.assign({}, fake.output, {
            id: 'a2',
            open: function () { fake.calls.push('second'); return Promise.resolve(); },
            close: function () { return Promise.resolve(); },
        }));
    }"""
)

private fun requestCount(): Int = js("window.__fakeMidi.requests")

private fun webMidiCalls(): String = js("window.__fakeMidi.calls.join(' ')")
