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

import com.pandulapeter.campfire.midi.api.model.MidiListing
import com.pandulapeter.campfire.data.model.preferences.MidiDevice
import com.pandulapeter.campfire.data.model.preferences.MidiDeviceOutput
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.midi.api.model.MidiTarget
import com.pandulapeter.campfire.midi.api.selection.SoundSelection

/** How the numbers typed for this device become messages, null for a kind only a newer version knows. */
internal val MidiDevice.soundSelection: SoundSelection?
    get() = when (kind) {
        MidiDevice.Kind.PROGRAM -> SoundSelection.Program(firstProgram = firstProgram)
        MidiDevice.Kind.BANK_AND_PROGRAM -> SoundSelection.Program(
            firstProgram = firstProgram,
            bank = SoundSelection.Bank(isCoarse = true, other = 0, firstBank = firstBank),
        )
        MidiDevice.Kind.KORG_PA_SONG_BOOK -> SoundSelection.Parameter.KORG_PA_SONG_BOOK
        null -> null
    }

/** What each number typed for this device may be, in the order they are typed; none for a kind only a newer version knows. */
val MidiDevice.numberRanges: List<IntRange> get() = soundSelection?.ranges.orEmpty()

internal val MidiDeviceOutput.target get() = MidiTarget(name = name, uniqueId = uniqueId)

/**
 * The devices that have an output on this installation, by ID: the only ones a song shows or sends anything for, the others
 * being those of somebody else the library is shared with, or switched off.
 */
val UserPreferences.midiDevicesHere: Map<String, MidiDevice> get() = midiDevices.filterKeys { it in midiOutputs }

/** How many songs have a number for the device [deviceId], which a change of how it reads them would change the sound of. */
fun UserPreferences.midiSongCount(deviceId: String) = midiNumbers.values.count { numbers -> numbers[deviceId]?.any { it != null } == true }

/**
 * These preferences with [typed] as the numbers of the song [songFileName] for the device [deviceId]. What an earlier kind or
 * a later version keeps past the places typed is left as it is, and a song left with no number at all has no entry.
 */
internal fun UserPreferences.withMidiNumbers(songFileName: String, deviceId: String, typed: List<Int?>): UserPreferences {
    val ofSong = midiNumbers[songFileName].orEmpty()
    val numbers = typed + ofSong[deviceId].orEmpty().drop(typed.size)
    val changed = if (numbers.all { it == null }) ofSong - deviceId else ofSong + (deviceId to numbers)
    return copy(midiNumbers = if (changed.isEmpty()) midiNumbers - songFileName else midiNumbers + (songFileName to changed))
}

/** Whether these numbers, as typed, are all there and ones [device] has. */
fun List<Int?>.areWholeSoundOf(device: MidiDevice) =
    device.numberRanges.let { ranges -> ranges.isNotEmpty() && ranges.withIndex().all { (index, range) -> getOrNull(index)?.let { it in range } == true } }

/** The one output of [listing] this is, null where it is not there or several could be it. */
fun MidiDeviceOutput.listedFor(listing: MidiListing?) = (listing as? MidiListing.Found)?.let { target.findIn(it.outputs).singleOrNull() }

/** This device picking its sound as [changed] does, under the name it has by now, which a sync may have changed meanwhile. */
fun MidiDevice.setUpAs(changed: MidiDevice) =
    copy(kindId = changed.kindId, channel = changed.channel, firstProgram = changed.firstProgram, firstBank = changed.firstBank)
