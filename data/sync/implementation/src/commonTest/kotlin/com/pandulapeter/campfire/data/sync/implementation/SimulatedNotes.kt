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
import com.pandulapeter.campfire.data.model.notes.NewSongNote
import com.pandulapeter.campfire.data.model.notes.NotedSong
import com.pandulapeter.campfire.data.model.notes.SongNote
import com.pandulapeter.campfire.data.model.notes.SongNotes
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import com.pandulapeter.campfire.data.source.remote.api.hashing.localContentHash
import kotlin.random.Random

/**
 * What [SyncSimulation]'s users put on a few songs for themselves, through the app's own repository on each device
 * ([DeviceNotes]), at any time, a run of the device's own included: notes and pictures added and removed, a song's notes moved to
 * another as a rename moves them and back, the whole library deleted, and the app closed and opened, which tidies the
 * pictures. Drawn from [random] alone, so that a seed replays the rest the same without them. What it checks:
 * - a note added anywhere, and removed nowhere, is always on some device or in the folder, and the picture it shows too, and
 *   settled, both are on every device that knows the notes, in a document and not only in a copy beside one;
 * - one the folder held only in a copy beside a document, and never in a document, stays there as that copy is emptied;
 * - settled, a note removed anywhere is shown nowhere;
 * - settled, no picture is left that no document names.
 *
 * No such promise covers what was in a library deleted whole, or what went with a lost library folder before it was sent, and a
 * note moved with its song may be back under the old name from a device that had not heard, so its removal counts for the
 * document it was made in alone.
 */
internal class SimulatedNotes(
    private val random: Random,
    private val devices: List<Device>,
    private val cloud: TestCloud,
    private val log: (Device, String) -> Unit,
) {

    /** The notes every device must end with, those that must be shown nowhere, and those that were moved, by id. */
    private val expected = mutableSetOf<String>()
    private val removed = mutableSetOf<String>()
    private val moved = mutableSetOf<String>()

    /**
     * The notes the folder held in a copy beside a document and never in a document, and those a document there did hold: another
     * device's conflict may put its own version over that one, and the rest there again by its next run.
     */
    private val inCopies = mutableSetOf<String>()
    private val inDocuments = mutableSetOf<String>()

    /** The place of every note among all that were ever made, which their random ids do not tell, and the picture it shows. */
    private val order = mutableMapOf<String, Int>()
    private val pictureOf = mutableMapOf<String, String>()

    /** The pictures that were on nothing but a library folder lost since, or in the folder's trash as that was emptied. */
    private val lostPictures = mutableSetOf<String>()

    /** How many of ten things a user does are about their notes, more in some seeds than what they do with songs. */
    private val share = listOf(3, 6, 9).random(random)

    /** What [device]'s user does with their notes now instead of anything else; false for nothing of the kind. */
    suspend fun step(device: Device, isRunning: Boolean, deleteSongs: suspend () -> Unit): Boolean {
        if (!device.hasNotes || random.nextInt(10) >= share) return false
        try {
            when (random.nextInt(20)) {
                in 0..8 -> add(device)
                in 9..13 -> remove(device)
                in 14..16 -> move(device)
                17, 18 -> if (isRunning) add(device) else reopen(device)
                else -> if (random.nextInt(3) == 0) deleteLibrary(device, deleteSongs) else add(device)
            }
        } catch (exception: LibraryStorageException) {
            log(device, "could not: ${exception.message}")
        }
        return true
    }

    private suspend fun add(device: Device) {
        val song = SONGS.random(random)
        val picture = PICTURES.random(random).takeIf { random.nextInt(3) == 0 }
        val before = device.documents().flatMapTo(mutableSetOf()) { it.ids }
        try {
            if (picture != null) {
                device.notes.repository.addPicture(noted(song), TEXT, line = 0, bytes = picture, width = null)
                lostPictures -= nameOf(picture)
            } else {
                device.notes.repository.changeNotes(noted(song), TEXT, added = listOf(NewSongNote(line = null, content = SongNote.Content.Text("note"))), removedIds = emptySet())
            }
        } finally {
            device.documents().flatMap { it.items }.filter { it.id !in before && it.id !in order }.forEach { item ->
                order[item.id] = order.size
                expected += item.id
                (item.content as? SongNote.Content.Picture)?.let { pictureOf[item.id] = it.fileName }
                log(device, "puts ${item.described()} on $song")
            }
        }
    }

    private suspend fun remove(device: Device) {
        val song = SONGS.random(random)
        val name = SongNotes.fileNameFor(song)
        // What is on screen, which a run may have changed in the file since.
        val shown = device.notes.repository.loadNotesIfNeeded()?.firstOrNull { it.fileName == name }?.items.orEmpty()
        val item = shown.sortedBy { order.getValue(it.id) }.randomOrNull(random) ?: return
        val before = device.document(name)?.ids.orEmpty()
        try {
            device.notes.repository.changeNotes(noted(song), TEXT, added = emptyList(), removedIds = setOf(item.id))
        } finally {
            if (item.id in before && item.id !in device.document(name)?.ids.orEmpty()) {
                expected -= item.id
                if (item.id !in moved) removed += item.id
                log(device, "takes ${item.described()} off $song")
            }
        }
    }

    private suspend fun move(device: Device) {
        val (from, to) = SONGS.shuffled(random).take(2)
        val notes = device.document(SongNotes.fileNameFor(from)) ?: return
        moved += notes.ids + notes.removed
        removed -= moved
        log(device, "moves the notes of $from to $to")
        device.notes.move(from, to)
    }

    private suspend fun reopen(device: Device) {
        log(device, "closes the app and opens it again")
        device.reopenNotes()
        device.notes.repository.loadNotesIfNeeded()
    }

    private suspend fun deleteLibrary(device: Device, deleteSongs: suspend () -> Unit) {
        log(device, "deletes the whole library")
        deleteSongs()
        device.documents().forEach { document ->
            expected -= document.ids
            removed -= document.removed.toSet()
        }
        device.library.files.keys.filter { it.kind == LibraryCollections.NOTES || it.kind == LibraryCollections.NOTE_PICTURES }.forEach(device.library::remove)
        device.notes.repository.rescan()
    }

    /** Before [device] loses its library folder: what the folder in the cloud does not hold of its notes goes with it. */
    fun onLibraryLost(device: Device) {
        val folder = cloud.view().notes()
        val ids = folder.flatMapTo(mutableSetOf()) { it.ids }
        val sentRemovals = folder.flatMapTo(mutableSetOf()) { it.removed }
        device.documents().forEach { document ->
            expected -= document.ids - ids
            removed -= document.removed.toSet() - sentRemovals
        }
        lostPictures += device.pictures() - devices.filter { it !== device }.flatMap { it.pictures() }.toSet() - cloud.view().pictures(isHistoryCounted = true)
    }

    /** The pictures only the folder's trash holds, which are gone once it is emptied ([lose]). */
    fun picturesOnlyInTrash(): Set<String> = cloud.view().pictures(isHistoryCounted = true) - cloud.view().pictures(isHistoryCounted = false) - devices.flatMap { it.pictures() }.toSet()

    fun lose(pictures: Set<String>) {
        lostPictures += pictures
    }

    /** Whether a live refresh of a run comes at the request it makes now. */
    fun isRefreshing() = random.nextInt(4) == 0

    fun checkAlways() {
        val view = cloud.view()
        val inFolder = view.notes().flatMapTo(mutableSetOf()) { it.ids }
        val (copies, documents) = view.notes().partition { it.fileName != it.documentFileName }
        val taken = inCopies.intersect(expected - moved) - inFolder
        check(taken.isEmpty()) { "Notes of a copy emptied in the folder before its document there took them: ${describe(taken)}" }
        inDocuments += documents.flatMap { it.ids }
        inCopies += copies.flatMap { it.ids }
        inCopies -= inDocuments
        val held = devices.flatMapTo(inFolder) { device -> device.documents().flatMap { it.ids } }
        check(held.containsAll(expected)) { "Notes lost from every device and the folder: ${describe(expected - held)}" }
        val pictures = devices.flatMapTo(mutableSetOf()) { it.pictures() } + view.pictures(isHistoryCounted = true)
        val lost = expectedPictures() - pictures
        check(lost.isEmpty()) { "Pictures of notes lost from every device, the folder, and its history: $lost" }
    }

    /** The app opened once more on every device, so that the pictures a killed process left behind are tidied. */
    suspend fun reopenAll() = devices.filter { it.hasNotes }.forEach {
        it.reopenNotes()
        it.notes.repository.loadNotesIfNeeded()
    }

    fun checkSettled() {
        devices.filter { it.hasNotes }.forEach { device ->
            val label = "ABC"[devices.indexOf(device)]
            val shown = device.documents().filter { it.fileName == it.documentFileName }.flatMapTo(mutableSetOf()) { it.ids }
            check(shown.containsAll(expected)) { "$label settled not showing the notes ${describe(expected - shown)}" }
            val back = removed.intersect(shown)
            check(back.isEmpty()) { "$label settled showing the removed notes ${describe(back)}" }
            val lacking = expectedPictures() - device.pictures()
            check(lacking.isEmpty()) { "$label settled without the pictures $lacking" }
            val named = device.documents().flatMapTo(mutableSetOf()) { it.pictureFileNames }
            val unnamed = device.pictures() - named
            check(unnamed.isEmpty() || device.documents().isEmpty()) { "$label settled with pictures no note shows: $unnamed" }
        }
    }

    private fun expectedPictures() = expected.mapNotNullTo(mutableSetOf()) { pictureOf[it] } - lostPictures

    private fun describe(ids: Set<String>) = ids.map { "#${order[it]} ($it)" }

    private fun SongNote.described() = "note #${order[id]}" + pictureOf[id]?.let { " showing ${it.take(8)}" }.orEmpty()

    private val SongNotes.ids get() = items.mapTo(mutableSetOf()) { it.id }

    private fun Device.documents() = library.files.filterKeys { it.kind == LibraryCollections.NOTES }.map { (key, bytes) -> decodeNotes(key.name, bytes) }

    private fun Device.document(name: String) = documents().firstOrNull { it.fileName == name }

    private fun Device.pictures() = library.files.keys.filter { it.kind == LibraryCollections.NOTE_PICTURES }.mapTo(mutableSetOf()) { it.name }

    private fun CloudView.notes() = files.filter { (key, _) -> key.kind == LibraryCollections.NOTES }.map { (key, file) -> decodeNotes(key.name, file.bytes) }

    private fun CloudView.pictures(isHistoryCounted: Boolean) = (files.map { it.first } + if (isHistoryCounted) deleted.map { it.first } else emptyList())
        .filter { it.kind == LibraryCollections.NOTE_PICTURES }.mapTo(mutableSetOf()) { it.name }

    internal companion object {
        private const val TEXT = "[G]Some words\n"

        /** Few, so that several devices write to the notes of one. */
        private val SONGS = listOf("song_1.cho", "hallelujah.cho", "café.cho")
        val PICTURES = (1..3).map { png(width = 40, height = 30 + it) }

        fun nameOf(picture: ByteArray) = localContentHash(picture) + ".png"

        fun noted(song: String) = NotedSong(fileName = song, title = song, artist = "")

        private fun png(width: Int, height: Int): ByteArray {
            fun u32(value: Int) = byteArrayOf((value ushr 24).toByte(), (value ushr 16).toByte(), (value ushr 8).toByte(), value.toByte())
            return byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A) + u32(13) + "IHDR".encodeToByteArray() +
                u32(width) + u32(height) + byteArrayOf(8, 2, 0, 0, 0) + u32(0) + u32(0) + "IEND".encodeToByteArray() + u32(0)
        }
    }
}
