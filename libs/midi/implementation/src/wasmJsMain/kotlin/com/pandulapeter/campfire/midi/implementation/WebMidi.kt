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

import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny
import kotlin.js.JsArray
import kotlin.js.JsBoolean
import kotlin.js.JsNumber
import kotlin.js.JsString
import kotlin.js.Promise

/** The browser's `MIDIAccess`. */
internal external interface WebMidiAccess : JsAny

/** What came of asking for a [WebMidiAccess]: one, or else the [error]'s name. */
internal external interface WebMidiAnswer : JsAny {
    val access: WebMidiAccess?
    val error: String
}

/** The browser's `MIDIOutput`. */
internal external interface WebMidiOutput : JsAny {
    val id: String
    val name: String?
}

/** Asked by whether the function is there, never by the browser's name: Safari has none, nor has a page that is not secure. */
internal fun hasWebMidi(): Boolean = js("typeof navigator.requestMIDIAccess === 'function'")

/** Whether the user has allowed it already. A browser that cannot say counts as one that would ask. */
internal fun isWebMidiGranted(): Promise<JsBoolean> = js(
    """(navigator.permissions
        ? navigator.permissions.query({ name: 'midi' }).then(function (status) { return status.state === 'granted'; }, function () { return false; })
        : Promise.resolve(false))"""
)

/** Asks the user unless they have answered before. */
internal fun requestWebMidiAccess(): Promise<WebMidiAnswer> = js(
    """navigator.requestMIDIAccess().then(
        function (access) { return { access: access, error: '' }; },
        function (error) { return { access: null, error: (error && error.name) || 'Error' }; }
    )"""
)

internal fun connectedOutputsOf(access: WebMidiAccess): JsArray<WebMidiOutput> =
    js("Array.from(access.outputs.values()).filter(function (output) { return output.state === 'connected'; })")

/** Resolves to the error's name, or to an empty text. */
internal fun openOutput(output: WebMidiOutput): Promise<JsString> =
    js("output.open().then(function () { return ''; }, function (error) { return (error && error.name) || 'Error'; })")

/** The error's name, or an empty text. The state is asked first, since a browser may take a message for a device that is gone. */
internal fun sendTo(output: WebMidiOutput, bytes: JsArray<JsNumber>): JsString = js(
    """{
        if (output.state !== 'connected') return 'InvalidStateError';
        try {
            output.send(bytes);
            return '';
        } catch (error) {
            return (error && error.name) || 'Error';
        }
    }"""
)

/** Resolves once the output is let go, whatever came of it. */
internal fun closeOutput(output: WebMidiOutput): Promise<JsString> =
    js("output.close().then(function () { return ''; }, function () { return ''; })")
