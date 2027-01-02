/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation

import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.sync.implementation.run.folded
import kotlin.random.Random

/**
 * What [SyncSimulation]'s users put where their device held nothing, or put back as it was: any earlier version under its
 * name, whoever deleted it (an import of the same file, a restore), a setlist's with another day, a file deleted and
 * made again with the same bytes, a text changed back to one an edit replaced or typed on two devices, a setlist given its day, and an import of several songs, announced
 * at once and written in parts or never. Drawn from [random] alone, so that a seed replays the same without them.
 */
internal class SimulatedPutBacks(private val random: Random) {

    /** What each device's user last saved another version over or put another file in place of, and those cut off since. */
    private val replaced = mutableMapOf<Device, PutBack.Replaced>()

    private val cutOff = mutableSetOf<Device>()

    /** What each device's imports announced and have not written yet. */
    private val announced = mutableMapOf<Device, List<Pair<SyncKey, String>>>()

    private val written = mutableListOf<Pair<SyncKey, String>>()

    /**
     * Every version a user saved under [key], which any device may put back later, and which the user of [device] may take
     * back for the one it was saved over ([replacedVersion]).
     */
    fun noteSaved(device: Device, key: SyncKey, version: String, replacedVersion: String?) {
        written += key to version
        if (replacedVersion != null && (replaced[device]?.key != key || random.nextBoolean())) replaced[device] = PutBack.Replaced(key, replacedVersion)
    }

    /** What the user of [device] does instead of anything else now, or null for nothing of the kind. */
    fun next(device: Device): PutBack? {
        // The replaced file is taken back right after a run that may have sent the one in its place, and heard no answer.
        if (cutOff.remove(device) && random.nextBoolean()) takenBack(device)?.let { return it }
        // An import goes on after whatever came between, a run included, or never does.
        announced.remove(device)?.takeIf { random.nextBoolean() }?.let { files -> import(device, files.filter { (key, _) -> device.isFree(key) }) }?.let { return it }
        if (random.nextInt(ODDS) != 0) return null
        val held = device.library.files.filterKeys { it.kind.countsAsLibrary }.toList().sortedBy { it.first.path }.randomOrNull(random)
        return when (random.nextInt(12)) {
            0 -> held?.let { (key, bytes) -> PutBack.Again(key, bytes.decodeToString()) }
            1 -> held?.let { (key, _) -> PutBack.FoundThere(key) }
            // A song deleted and another saved in its place, whose own deletion and the first one's restore may follow.
            2 -> held?.let { (key, bytes) -> PutBack.Replaced(key, bytes.decodeToString()).also { replaced[device] = it } }
            3 -> takenBack(device)
            4, 5 -> import(device, freeVersions(device).shuffled(random).distinctBy { it.first.folded() }.take(MAX_IMPORTED))
            // What another device's user typed too, or the same text come back to by typing.
            6 -> written.takeLast(RECENT).filter { (key, _) -> key in device.library.files }.randomOrNull(random)?.let { (key, version) -> PutBack.Version(key, version, isInPlace = true) }
            7 -> held?.takeIf { (key, bytes) -> key.kind == LibraryCollections.SETLISTS && !bytes.decodeToString().startsWith("date:") }
                ?.let { (key, bytes) -> PutBack.DayGiven(key, "date:2026-10-${10 + random.nextInt(20)};" + bytes.decodeToString()) }
            else -> freeVersions(device).randomOrNull(random)?.let { (key, version) -> PutBack.Version(key, version.withAnotherDay(key)) }
        }
    }

    /** [device]'s run ended short of its end. */
    fun noteCutOff(device: Device) {
        if (device in replaced) cutOff += device
    }

    private fun takenBack(device: Device) =
        replaced.remove(device)?.takeIf { it.key in device.library.files }?.let { PutBack.Version(it.key, it.version, isInPlace = random.nextBoolean()) }

    /** Whether a run about to start finds the account full, every upload of it refused. */
    fun isAccountFull() = random.nextInt(8) == 0

    /** Whether a process killed after a run ended between writing its index and removing the marks that index settled. */
    fun isKilledBeforeForgetting() = random.nextBoolean()

    /** The import of [files] on [device], stopping after some of them. */
    private fun import(device: Device, files: List<Pair<SyncKey, String>>): PutBack.Import? {
        if (files.isEmpty()) return null
        val count = random.nextInt(files.size + 1)
        if (count < files.size) announced[device] = files.drop(count)
        return PutBack.Import(announced = files.map { it.first }, written = files.take(count))
    }

    /** The last versions whose name [device] holds no file under. */
    private fun freeVersions(device: Device) = written.takeLast(RECENT).filter { (key, _) -> device.isFree(key) }

    private fun Device.isFree(key: SyncKey) = library.files.keys.none { it.kind == key.kind && LibraryFiles.isSameLibraryName(it.name, key.name) }

    private fun String.withAnotherDay(key: SyncKey) =
        if (key.kind == LibraryCollections.SETLISTS && random.nextBoolean()) "date:2026-10-${10 + random.nextInt(20)};" + withoutDay() else this

    sealed interface PutBack {
        /** An earlier [version], over nothing or in place of a file deleted first, or a file's text changed back to it ([isInPlace]). */
        class Version(val key: SyncKey, val version: String, val isInPlace: Boolean = false) : PutBack

        /** An undated setlist given a day as the app reads it, which makes it [version] by no doing of the user's. */
        class DayGiven(val key: SyncKey, val version: String) : PutBack

        /** The file holding [version] deleted, and a new one saved under its name. */
        class Replaced(val key: SyncKey, val version: String) : PutBack

        /** The file deleted and put back with the same bytes, [version], before any run. */
        class Again(val key: SyncKey, val version: String) : PutBack

        /** A restore that finds its text there already, a run having brought it back, and only marks the file. */
        class FoundThere(val key: SyncKey) : PutBack

        /** An import that announces the files it is about to write and gets as far as [written]. */
        class Import(val announced: List<SyncKey>, val written: List<Pair<SyncKey, String>>) : PutBack
    }

    companion object {
        private const val ODDS = 4
        private const val RECENT = 12
        private const val MAX_IMPORTED = 4
        private val DAY = Regex("date:[^;]*;")

        private fun String.withoutDay() = replace(DAY, "")

        /** Whether one of the versions [held] differs from [version] only in a setlist's day, of which a conflict keeps one. */
        fun mayGiveWay(version: String, held: Set<String>) = held.any { it != version && it.withoutDay() == version.withoutDay() }
    }
}
