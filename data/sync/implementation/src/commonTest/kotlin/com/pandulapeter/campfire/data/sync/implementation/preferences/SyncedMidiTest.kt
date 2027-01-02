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
import com.pandulapeter.campfire.data.model.preferences.MidiDeviceOutput
import com.pandulapeter.campfire.data.sync.implementation.defaultUserPreferences
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

/** The MIDI devices and the songs' numbers in the folder's document: what two devices' edits, and other versions', come to. */
class SyncedMidiTest {

    private val korg = MidiDevice(name = "Pa1000", channel = 15, kindId = "korgPaSongBook")

    @Test
    fun `devices and numbers are written and read back`() {
        val preferences = SyncedPreferences(midiDevices = mapOf("k" to korg), midiNumbers = mapOf("a.cho" to mapOf("k" to listOf(511), "s" to listOf(17, null, 3))))
        val document = document(songs = """{"a.cho":{"midi":{"k":[511],"s":[17,null,3]}}}""", devices = """{"k":$KORG}""")
        assertEquals(document, SyncedPreferencesDocument.localDocument(base = null, preferences = preferences))
        assertEquals(preferences, SyncedPreferencesDocument.preferencesOf(document))
    }

    @Test
    fun `a document with no device gets no member for them`() =
        assertEquals(setOf("version", "songs"), SyncedPreferencesDocument.localDocument(base = null, preferences = SyncedPreferences()).keys)

    @Test
    fun `two edits of different fields of one device both hold`() = assertEquals(
        mapOf("k" to korg.copy(name = "Korg", channel = 3)),
        mergedDevices(base = korg, local = korg.copy(name = "Korg"), remote = korg.copy(channel = 3)),
    )

    @Test
    fun `a device removed on one side is gone whichever field the other edited`() {
        listOf(korg.copy(name = "Korg"), korg.copy(channel = 3), korg.copy(kindId = "program"), korg.copy(firstProgram = 1), korg.copy(firstBank = 1)).forEach { edited ->
            assertEquals(emptyMap(), mergedDevices(base = korg, local = null, remote = edited), "$edited")
            assertEquals(emptyMap(), mergedDevices(base = korg, local = edited, remote = null), "$edited")
        }
    }

    @Test
    fun `what is left of a removed device is no change for the next run`() {
        val merged = merge(base = devices(korg), local = devices(null), remote = devices(korg.copy(channel = 3)))
        assertEquals(merged, SyncedPreferencesDocument.localDocument(base = merged, preferences = SyncedPreferencesDocument.preferencesOf(merged)))
    }

    @Test
    fun `a device of a kind this version does not know keeps what it cannot read through an edit here`() {
        val base = document(devices = """{"l":{"name":"Lights","channel":1,"kind":"note","firstProgram":0,"firstBank":0,"velocity":90}}""")
        val held = SyncedPreferencesDocument.preferencesOf(base)
        assertEquals("note", held.midiDevices.getValue("l").kindId)
        assertEquals(
            document(devices = """{"l":{"name":"Par cans","channel":1,"kind":"note","firstProgram":0,"firstBank":0,"velocity":90}}"""),
            SyncedPreferencesDocument.localDocument(base, held.copy(midiDevices = held.midiDevices.mapValues { it.value.copy(name = "Par cans") })),
        )
    }

    @Test
    fun `a device whose values this version cannot read passes through unseen`() {
        val base = document(devices = """{"l":{"name":"Lights","channel":"all","kind":"note"}}""")
        assertEquals(emptyMap(), SyncedPreferencesDocument.preferencesOf(base).midiDevices)
        assertEquals(base, SyncedPreferencesDocument.localDocument(base, SyncedPreferences()))
        assertEquals(base, merge(base, base, base))
    }

    @Test
    fun `numbers for different devices of one song both hold and those for one are settled as a whole`() {
        val base = document(songs = """{"a.cho":{"midi":{"k":[1],"s":[1,1]}}}""")
        assertEquals(
            document(songs = """{"a.cho":{"midi":{"k":[2],"s":[1,7]}}}"""),
            merge(base, local = document(songs = """{"a.cho":{"midi":{"k":[2],"s":[1,1]}}}"""), remote = document(songs = """{"a.cho":{"midi":{"k":[1],"s":[1,7]}}}""")),
        )
        assertEquals(
            document(songs = """{"a.cho":{"midi":{"k":[1],"s":[5,1]}}}"""),
            merge(base, local = document(songs = """{"a.cho":{"midi":{"k":[1],"s":[5,1]}}}"""), remote = document(songs = """{"a.cho":{"midi":{"k":[1],"s":[1,7]}}}""")),
        )
    }

    @Test
    fun `a song each side took another device’s numbers off is left out`() = assertEquals(
        document(),
        merge(
            base = document(songs = """{"a.cho":{"midi":{"k":[1],"s":[2]}}}"""),
            local = document(songs = """{"a.cho":{"midi":{"k":[1]}}}"""),
            remote = document(songs = """{"a.cho":{"midi":{"s":[2]}}}"""),
        ),
    )

    @Test
    fun `numbers of a shape this version cannot read pass through beside those it can`() {
        val base = document(songs = """{"a.cho":{"midi":{"k":[1],"x":{"bytes":"F0"},"y":[],"z":["1"]}}}""")
        val held = SyncedPreferencesDocument.preferencesOf(base)
        assertEquals(mapOf("a.cho" to mapOf("k" to listOf<Int?>(1))), held.midiNumbers)
        assertEquals(base, SyncedPreferencesDocument.localDocument(base, held))
        assertEquals(
            document(songs = """{"a.cho":{"midi":{"x":{"bytes":"F0"},"y":[],"z":["1"]}}}"""),
            SyncedPreferencesDocument.localDocument(base, SyncedPreferences()),
        )
    }

    @Test
    fun `numbers far past what any kind takes are read all the same`() =
        assertEquals(mapOf("a.cho" to mapOf("k" to listOf<Int?>(99_999, -1))), SyncedPreferencesDocument.preferencesOf(document(songs = """{"a.cho":{"midi":{"k":[99999,-1]}}}""")).midiNumbers)

    @Test
    fun `an older version’s base removes nothing another device set`() {
        val folder = document(songs = """{"a.cho":{"capo":2,"midi":{"k":[511]}},"b.cho":{"midi":{"k":[2]}}}""", devices = """{"k":$KORG}""")
        val base = SyncedPreferencesDocument.withoutFieldsNotOwnedBy(folder, SyncedPreferencesDocument.OWNED_FIELDS - setOf("midi", "midiDevices"))
        assertEquals(document(songs = """{"a.cho":{"capo":2}}"""), base)
        val local = SyncedPreferencesDocument.localDocument(base, SyncedPreferences(capos = mapOf("a.cho" to 2)))
        assertEquals(folder, merge(base, local, folder))
    }

    @Test
    fun `what a run brings is applied device by device - with an edit made meanwhile and this installation’s outputs kept`() {
        val preferences = defaultUserPreferences().copy(
            midiDevices = mapOf("k" to korg.copy(channel = 9)),
            midiOutputs = mapOf("k" to MidiDeviceOutput("Out")),
            midiNumbers = mapOf("a.cho" to mapOf("k" to listOf(8))),
        )
        val since = SyncedPreferences(midiDevices = mapOf("k" to korg), midiNumbers = mapOf("a.cho" to mapOf("k" to listOf(7))))
        val applied = SyncedPreferences(
            midiDevices = mapOf("k" to korg.copy(channel = 1), "s" to MidiDevice("Stomp")),
            midiNumbers = mapOf("a.cho" to mapOf("k" to listOf(6), "s" to listOf(5))),
        ).applyTo(preferences, since)
        assertEquals(mapOf("k" to korg.copy(channel = 9), "s" to MidiDevice("Stomp")), applied.midiDevices)
        assertEquals(mapOf("a.cho" to mapOf("k" to listOf<Int?>(8), "s" to listOf<Int?>(5))), applied.midiNumbers)
        assertEquals(preferences.midiOutputs, applied.midiOutputs)
    }

    private fun mergedDevices(base: MidiDevice, local: MidiDevice?, remote: MidiDevice?) =
        SyncedPreferencesDocument.preferencesOf(merge(devices(base), devices(local), devices(remote))).midiDevices

    private fun devices(device: MidiDevice?) = SyncedPreferencesDocument.localDocument(
        base = document(devices = "{}"),
        preferences = SyncedPreferences(midiDevices = device?.let { mapOf("k" to it) }.orEmpty()),
    )

    private fun merge(base: JsonObject, local: JsonObject, remote: JsonObject) = SyncedPreferencesDocument.merge(base, local, remote)

    private fun document(songs: String = "{}", devices: String? = null): JsonObject =
        Json.parseToJsonElement("""{"version":1,"songs":$songs${devices?.let { ""","midiDevices":$it""" }.orEmpty()}}""").jsonObject

    private companion object {
        const val KORG = """{"name":"Pa1000","channel":15,"kind":"korgPaSongBook","firstProgram":0,"firstBank":0}"""
    }
}
