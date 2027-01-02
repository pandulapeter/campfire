/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.preferences

import com.pandulapeter.campfire.data.model.preferences.MidiDevice
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/**
 * The MIDI devices in [SyncedPreferencesDocument] and each song's numbers for them, as JSON and back.
 *
 * ```json
 * "midiDevices": { "k3f9": { "name": "Pa1000", "channel": 15, "kind": "korgPaSongBook", "firstProgram": 0, "firstBank": 0 } }
 * ```
 * ```json
 * "midi": { "k3f9": [511] }
 * ```
 *
 * A device is settled field by field, and every version writes its [NAME], [CHANNEL], and [KIND]: that is how one removed
 * on one side and edited on the other, of which only the edited fields are left, is told from one this version cannot
 * read. The first is dropped ([settledDevices]), the second passes through.
 *
 * A song's numbers for one device are a list settled as a whole, or two edits could mix one's program with the other's
 * bank. Whether they can be read is decided by their shape alone, device by device, never by what the device's kind
 * takes: numbers left out as out of range would be a removal made here once they are read.
 */
internal object SyncedMidi {

    private const val NAME = "name"
    private const val CHANNEL = "channel"
    private const val KIND = "kind"
    private const val FIRST_PROGRAM = "firstProgram"
    private const val FIRST_BANK = "firstBank"

    fun devicesOf(member: JsonElement?): Map<String, MidiDevice> =
        (member as? JsonObject).orEmpty().mapNotNull { (id, device) -> deviceOf(device)?.let { id to it } }.toMap()

    /** [base] with the devices this version reads replaced by [devices], each written over what [base] holds for it. */
    fun withDevices(base: JsonObject?, devices: Map<String, MidiDevice>): Map<String, JsonElement> =
        base.orEmpty().filterValues { deviceOf(it) == null } + devices.mapValues { (id, device) ->
            JsonObject(
                (base?.get(id) as? JsonObject).orEmpty() + mapOf(
                    NAME to JsonPrimitive(device.name),
                    CHANNEL to JsonPrimitive(device.channel),
                    KIND to JsonPrimitive(device.kindId),
                    FIRST_PROGRAM to JsonPrimitive(device.firstProgram),
                    FIRST_BANK to JsonPrimitive(device.firstBank),
                ),
            )
        }

    /** [devices] without what is left of those removed on one side while the other edited them. */
    fun settledDevices(devices: JsonObject) = JsonObject(
        devices.filterValues { it !is JsonObject || it.keys.containsAll(setOf(NAME, CHANNEL, KIND)) },
    )

    fun numbersOf(member: JsonElement?): Map<String, List<Int?>> =
        (member as? JsonObject).orEmpty().mapNotNull { (id, numbers) -> numbersIn(numbers)?.let { id to it } }.toMap()

    /** [base] with the numbers this version reads replaced by [numbers]. */
    fun withNumbers(base: JsonElement?, numbers: Map<String, List<Int?>>): Map<String, JsonElement> =
        (base as? JsonObject).orEmpty().filterValues { numbersIn(it) == null } + numbers.mapValues { (_, places) -> JsonArray(places.map(::JsonPrimitive)) }

    private fun deviceOf(element: JsonElement): MidiDevice? {
        val fields = element as? JsonObject ?: return null
        fun text(key: String) = (fields[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }
        // One that is not there is the first version's default, and one that is there has to be right.
        fun firstNumber(key: String) = if (key in fields) fields[key]?.number()?.takeIf { it in MidiDevice.FIRST_NUMBERS } else 0
        return MidiDevice(
            name = text(NAME) ?: return null,
            channel = fields[CHANNEL]?.number()?.takeIf { it in MidiDevice.CHANNELS } ?: return null,
            kindId = text(KIND) ?: return null,
            firstProgram = firstNumber(FIRST_PROGRAM) ?: return null,
            firstBank = firstNumber(FIRST_BANK) ?: return null,
        )
    }

    private fun numbersIn(element: JsonElement): List<Int?>? =
        (element as? JsonArray)?.takeIf { places -> places.isNotEmpty() && places.all { it == JsonNull || it.number() != null } }?.map { it.number() }

    private fun JsonElement.number() = (this as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull
}
