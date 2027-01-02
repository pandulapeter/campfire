/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalTime::class)

package com.pandulapeter.campfire.data.sync.implementation

import com.pandulapeter.campfire.chordpro.edit.libraryFilesNamedBy
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import com.pandulapeter.campfire.data.source.remote.api.hashing.localContentHash
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.sync.SyncDeletionDirection
import com.pandulapeter.campfire.data.model.sync.SyncDeletionPolicy
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncNetworkException
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncRemoteStorageFullException
import com.pandulapeter.campfire.data.sync.implementation.SimulatedPutBacks.Companion.mayGiveWay
import com.pandulapeter.campfire.data.sync.implementation.run.DeletionGuard
import com.pandulapeter.campfire.data.sync.implementation.run.SyncEngine
import com.pandulapeter.campfire.testing.HardName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.yield
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * Two or three devices sharing one cloud folder, driven by [seed] through [steps] random things users and the network
 * do: songs and setlists created, edited, renamed, and deleted, under names that differ only by case or Unicode form
 * too; runs on any device, some of them stopped, failed, or raced part way by a save or by another device's run. Every
 * step checks what sync promises at all times, and the end lets every device sync until nothing moves and checks that
 * they all hold one library. The folder is [cloud]'s, whatever service that is ([SyncSimulationTest] runs each), every
 * device with providers of its own, a process killed starting another. Each device's file system
 * compares names as one of the platforms' does ([PLATFORMS]), so one library meets case-sensitive and case-insensitive,
 * composing and decomposing devices at once. Items are shared and stopped too, setlists naming songs of the pool, and
 * the shared links checked ([SimulatedSharing]);
 * a device may disconnect and connect again, meeting the folder with no index. A run's first listing may be partial or
 * stale, as a service's with a paging bug or an eventually consistent one may be, and a batch deletion may be seen in
 * pieces. Songs show pictures and attach files, a device's editor may hold unsaved text naming some, a writer outside
 * Campfire may put other bytes under a picture's name in the folder, and every device's clock is off in its own way
 * ([SkewedClock]), which nothing in sync may read. Where the seed has private notes ([SimulatedNotes]), one of the devices may
 * run an older version that knows none, until it is updated.
 * What it checks:
 * - no version a user saved or put back ([SimulatedPutBacks]), and nobody replaced or deleted since, is gone from every
 *   device and the folder: an edit beats a deletion, and a conflict keeps both versions, but for a setlist's day, of
 *   which it keeps one;
 * - no version replaced or deleted on every device and in the folder comes back, unless a user puts it back, over a
 *   folder whose listings are whole;
 * - no device and no folder holds one name in two spellings;
 * - no run, faulted, raced, or over several passes, deleted more on a side than the deletion guard lets through,
 *   counting what it deleted itself against the index it started from, unless an answer waived that side;
 * - every device, settled, holds what the folder does, names compared the way the service compares them, and another
 *   round of runs moves nothing;
 * - no picture a saved song names is gone from every device, the folder, and its history, while each device deletes the
 *   pictures its own songs do not name whenever it likes, as the app's pruning does; settled, every one is back and no
 *   picture is left that no song names;
 * - no device holds a picture or an attachment whose bytes are not what its name says, and none loses one its editor's
 *   unsaved text names while that text names it.
 *
 * What a user saved is a version no other save has, so that whether it survived is a question of its bytes alone.
 */
internal class SyncSimulation(
    private val seed: Int,
    private val steps: Int,
    private val cloud: TestCloud,
    private val logger: Logger = QUIET,
    isRestoring: Boolean = true,
    isPuttingBack: Boolean = true,
    isNoting: Boolean = false,
) {

    private val random = Random(seed)

    /** Draws the restores alone, so that a seed replays the same without them; null where none are made. */
    private val restoreRandom = if (isRestoring) Random(seed + RESTORE_SEED_OFFSET) else null

    private val putBacks = if (isPuttingBack) SimulatedPutBacks(Random(seed + PUT_BACK_SEED_OFFSET)) else null

    /** The last version each device's user deleted under a name, which the app can put back as it was. */
    private val restorable = mutableMapOf<Device, MutableMap<SyncKey, String>>()

    /** The devices whose user deleted, and those whose user replaced, each version, until a completed run of theirs carried it out. */
    private val deletedOn = mutableMapOf<String, MutableSet<Device>>()
    private val replacedOn = mutableMapOf<String, MutableSet<Device>>()

    /** The text of each setlist version made by giving it its day, which whatever ends the dated one went on from as well. */
    private val undatedOf = mutableMapOf<String, String>()

    /** The versions of [deletedOn] and [replacedOn] each device's run under way started with. */
    private val endedBeforeRun = mutableMapOf<Device, MutableList<String>>()
    private val confirmsAbsences = cloud.confirmsAbsences

    /** The true time, a minute later at every step; no device's clock tells it. */
    private var worldTime = TEST_NOW

    /**
     * How far the cloud's own time moves at every step: a few seconds in most seeds, a burst of use within the lag a
     * service's listings have, and a minute in some, whose runs outlive what a provider remembers of its own writes.
     */
    private val stepTime = if (random.nextInt(4) == 0) 1.minutes else 2.seconds
    private val clocks = CLOCK_OFFSETS.shuffled(random).map { SkewedClock(world = { worldTime }, offset = it) }
    private val notesRandom = Random(seed + NOTES_SEED_OFFSET)
    private val outdated = if (isNoting && notesRandom.nextInt(3) == 0) notesRandom.nextInt(3) else null
    private val devices = List(2 + random.nextInt(2)) {
        val collections = if (isNoting && it != outdated) COLLECTIONS_WITH_NOTES else LibraryCollections.all
        Device(naming = PLATFORMS.random(random), clock = clocks[it], logger = logger, collections = collections)
    }

    /** The files each device's editor named when its unsaved text last changed and the device held them. */
    private val drafts = mutableMapOf<Device, Set<SyncKey>>()
    private val log = mutableListOf<String>()
    private val sharing = SimulatedSharing(cloud, random)
    private val notes = if (isNoting) SimulatedNotes(notesRandom, devices, cloud) { device, text -> log += "${device.label} $text" } else null

    /** Every version a user saved that no user has replaced or deleted since: what sync must never lose. */
    private val saved = mutableSetOf<String>()

    /**
     * Every version there was, and those of them that were nowhere after the last step: each was replaced or deleted on every
     * device and in the folder, and only a user may put it back.
     */
    private val made = mutableSetOf<String>()
    private val gone = mutableSetOf<String>()

    /** Those of [saved] put back as their device's last run had left them, and where: no change of a user's. */
    private val undone = mutableMapOf<String, Pair<Device, SyncKey>>()
    private var versions = 0
    private var fault: Fault? = null
    private var faultCountdown = 0

    /**
     * How many writes the folder had taken when each device's last run ended, which no listing of its own goes behind,
     * unless its process ended since over a cloud whose provider [TestCloud.forgetsOwnWritesOnRestart] ([restarted]).
     */
    private val seenWrites = mutableMapOf<Device, Int>()
    private val restarted = mutableSetOf<Device>()

    /** Whether the running step's next batch deletion stops part way for another device's run, as Dropbox's may. */
    private var deletesInPieces = false

    /** Whether the folder refuses the running step's uploads. */
    private var isAccountFull = false
    private var running: Job? = null
    private var runningDevice: Device? = null
    private val lostLibraries = mutableSetOf<Device>()

    /** The devices whose runs are under way, one inside another's where a fault started it. */
    private val syncing = mutableSetOf<Device>()

    /** The devices a stop is under way on. */
    private val stopping = mutableSetOf<Device>()

    /**
     * The files no promise of sync's covers any more, until a save stores one again: those that went with a lost library
     * folder and were nowhere else, and those a writer outside Campfire overwrote in the folder, whose devices' copies
     * may go meanwhile (a falsified listing takes a song away, its picture is pruned), with the folder's history of
     * overwritten versions, which the app never asks back, not modelled.
     */
    private val lostOutsideSync = mutableSetOf<String>()

    /** The device whose run makes the requests now: the one a step runs, or another whose run a fault started meanwhile. */
    private var actor: Device? = null

    /** The songs and setlists each device's run under way deleted, here and in the folder, by their folded names. */
    private val deletedByRun = mutableMapOf<Device, RunDeletions>()

    /** Whether a fault ended the running device's process inside a request, which ends its run as a kill does. */
    private var killedInRequest = false

    init {
        cloud.onRequest = { request ->
            onRequest(request)
            // Lets the run's other transfers go first now and then, so that they finish in another order.
            if (request.key != null && random.nextInt(3) == 0) yield()
        }
        cloud.onUpload = { key ->
            if (isAccountFull && actor === runningDevice) {
                // Some answers take longer, so that a refusal finds other uploads under way.
                if (random.nextBoolean()) delay(1)
                throw SyncRemoteStorageFullException("Full")
            }
            dueFault(canRunElsewhere = false)?.let { strike(it, key) }
        }
        cloud.onDelete = {
            dueFault(canRunElsewhere = false)?.let { strike(it, key = null) }
            // A batch seen in pieces, as Dropbox's is, never inside a run a fault started meanwhile.
            if (deletesInPieces && actor === runningDevice) {
                deletesInPieces = false
                cloud.deletionPause = FakeSyncProvider.DeletionPause(after = { 1 + random.nextInt(it - 1) }) {
                    log += "  the folder's deletion pauses part way"
                    runElsewhere()
                }
            }
        }
        cloud.onDeleted = { key -> if (key.kind.isDocument) actor?.let { deletedByRun[it]?.remote?.add(key.folded()) } }
        devices.forEach { device ->
            device.library.onDeleted = { key -> if (key.kind.isDocument) deletedByRun[device]?.local?.add(key.folded()) }
            device.library.onWritten = { key -> forgetTakenOver(device, key) }
        }
        // The run's last step, bringing the shared copies and the list up to date, fails and is stopped like the rest.
        cloud.onUploadDocument = { dueFault(canRunElsewhere = false)?.let { strike(it, key = null) } }
        cloud.onUploadSharedFile = {
            dueFault(canRunElsewhere = false)?.let { strike(it, key = null) }
            // A stop on another device while this run's step uploads a copy it read the list for before the stop.
            if (actor?.isSettlingSharedCopies == true && random.nextInt(4) == 0) stopElsewhere()
        }
        cloud.onSharedFileWritten = { shareId -> sharing.onCopyWritten(shareId, actor) }
        cloud.onEditTaken = { bytes -> saved -= bytes.decodeToString() }
        cloud.onDeleteSharedFile = { dueFault(canRunElsewhere = false)?.let { strike(it, key = null) } }
    }

    suspend fun run(scope: TestScope) {
        try {
            repeat(steps) {
                worldTime += 1.minutes
                cloud.elapse(stepTime)
                val device = devices.random(random)
                val roll = random.nextInt(100)
                when {
                    roll == 0 -> loseLibrary(device)
                    roll == 1 -> reconnect(device, "disconnects and connects again")
                    roll == 2 -> damageFolderFile()
                    roll == 3 -> purgeTrash()
                    roll < 8 && device.library.naming == FileSystemNaming.IPHONE_LISTING_DECOMPOSED -> {
                        device.library.updateNaming(FileSystemNaming.IPHONE)
                        log += "${device.label} is updated to list its names composed"
                    }
                    roll < 50 -> userStep(device)
                    else -> syncStep(scope, device)
                }
                awaitBackground()
                checkAlways()
            }
            log += "-- every device syncs until nothing moves"
            checkSettled(failed = settle(scope))
            if (random.nextBoolean()) stopEverythingSettled()
        } catch (throwable: Throwable) {
            throw AssertionError("Seed $seed: ${throwable.message}\n${describeWorld()}", throwable)
        }
    }

    private val Device.label get() = "ABC"[devices.indexOf(this)].toString()

    /** Changes [device]'s library the way the app does: never two files whose names differ only by case or form. */
    private suspend fun userStep(device: Device, isInsideItsRequest: Boolean = false) {
        if (device in lostLibraries) return
        if (restoreRandom?.nextInt(8) == 0 && restore(device)) return
        if (notes != null && !device.hasNotes && device !in syncing && notesRandom.nextInt(20) == 0) return update(device)
        if (notes?.step(device, isRunning = device in syncing) { device.library.files.keys.filter { it.kind.countsAsLibrary }.forEach { delete(device, it) } } == true) return
        putBacks?.next(device)?.let { return putBack(device, it) }
        val files = device.library.files
        // Pictures are added and deleted only with the songs naming them: a save stores them, [prune] deletes them.
        val existing = files.keys.filter { it.kind.countsAsLibrary }.sortedBy { it.path }
        // Never a sharing action from inside the device's own shared-copy step, which a save during the run may come
        // from: the app's actions wait for that step, which here would wait for them. Nor, over a provider that is not
        // reentrant, from inside a request of the device's own.
        val canShare = !device.isSettlingSharedCopies && device !in stopping && (cloud.isReentrant || !isInsideItsRequest)
        when {
            canShare && existing.isNotEmpty() && random.nextInt(8) == 0 -> existing.random(random).let { key ->
                log += "${device.label} shares ${key.name}: ${sharing.share(device, key)}"
            }

            canShare && random.nextInt(14) == 0 -> stop(device)

            random.nextInt(12) == 0 -> editDraft(device)
            random.nextInt(6) == 0 -> prune(device)
            existing.isEmpty() || random.nextInt(10) < 5 -> {
                save(device, existing.takeIf { random.nextBoolean() }?.randomOrNull(random) ?: newName(device))
            }
            random.nextInt(10) == 0 -> existing.filter { random.nextInt(3) > 0 }.forEach { delete(device, it) }
            random.nextInt(3) == 0 -> delete(device, existing.random(random))
            else -> rename(device, existing.random(random))
        }
    }

    /**
     * The library folder gone from under the app, which a run cannot tell from every file deleted on purpose: the guard
     * asks before any of it reaches the folder, and the answer that keeps the folder's files is given. Nobody saves on
     * the device until a run has brought them back, since a new file would make it a library deleted all but one file.
     */
    private fun loseLibrary(device: Device) {
        notes?.onLibraryLost(device)
        // Gone with the folder may be any version the device held: one it had not sent yet, or one it had sent and
        // then moved to a name it had not sent, whose old name another device has deleted since.
        device.library.files.values.forEach { saved -= it.decodeToString() }
        // And any file the device alone held, which a song held elsewhere may name: one whose upload failed, say.
        val view = cloud.view()
        val elsewhere = devices.filter { it !== device }.flatMap { it.library.files.toList() } + view.files.map { (key, file) -> key to file.bytes } + view.deleted
        lostOutsideSync += device.library.files.filter { (key, _) ->
            key.kind == LibraryCollections.FILES && elsewhere.none { (other, bytes) -> other == key && isIntact(key, bytes) }
        }.keys.map { it.name }
        device.library.files.clear()
        // The editor's text still names its files, but they went with the folder, which no promise of sync's covers.
        drafts -= device
        lostLibraries += device
        log += "${device.label} loses its library folder"
    }

    /** Stop sharing for one share, or now and then Stop sharing everything, and a disconnect while a stop is still noted. */
    private suspend fun stop(device: Device) {
        stopping += device
        log += "${device.label} " + try {
            if (random.nextInt(6) == 0) sharing.stopEverything(device) else sharing.stop(device)
        } finally {
            stopping -= device
        }
        if (sharing.hasPendingStops(device) && random.nextBoolean()) {
            reconnect(device, "disconnects with a stop still noted, and connects again")
        }
    }

    /** [device]'s app updated to a version with the private notes, which has to take in what the others put there meanwhile. */
    private fun update(device: Device) {
        device.update()
        if (cloud.forgetsOwnWritesOnRestart) restarted += device
        log += "${device.label} is updated to a version with private notes"
    }

    /**
     * Disconnecting [device] and connecting the same account again, which forgets the index, the mirror, and the journal,
     * a stop still noted there included, whose entry then stays in the list (an accepted edge, which the Disconnect
     * confirmation names).
     */
    private suspend fun reconnect(device: Device, described: String) {
        // What it put back is no longer told from what another device deleted just before, see [store].
        if (confirmsAbsences) saved -= device.library.files.filterKeys(device.library.createdFiles::isMarked).values.map { it.decodeToString() }.toSet()
        device.reconnect()
        if (cloud.forgetsOwnWritesOnRestart) restarted += device
        log += "${device.label} $described"
    }

    /**
     * A stop on a device other than the one whose step is uploading a copy, which waits for it, and not stopping already, nor
     * one whose own run waits for this one, where the cloud [TestCloud.sendsOneAtATime].
     */
    private suspend fun stopElsewhere() {
        val other = devices.filter { it !== actor && it !in stopping && !it.isSettlingSharedCopies && !(cloud.sendsOneAtATime && it in syncing) }
            .randomOrNull(random) ?: return
        log += "  meanwhile:"
        stop(other)
    }

    /**
     * A name from the pool, or the file already holding it under another spelling, which a save then edits. A new file
     * may take another spelling than the folder's, also while the device's own run is going.
     */
    private fun newName(device: Device): SyncKey {
        val key = if (random.nextInt(4) == 0) {
            SyncKey(kind = LibraryCollections.SETLISTS, name = SETLIST_NAMES.random(random))
        } else {
            SyncKey(kind = LibraryCollections.SONGS, name = SONG_NAMES.random(random))
        }
        return device.library.files.keys.firstOrNull { it.isSameFileAs(key) } ?: key
    }

    private fun save(device: Device, key: SyncKey) {
        // A song shows a picture or attaches a file now and then, which the device then holds, as the app stores one
        // before the song naming it.
        val shown = if (key.kind == LibraryCollections.SONGS && random.nextBoolean()) PICTURES.shuffled(random).take(1 + random.nextInt(2)) else emptyList()
        val attached = if (key.kind == LibraryCollections.SONGS && random.nextInt(3) == 0) listOf(ATTACHMENTS.random(random)) else emptyList()
        (shown + attached).forEach { file ->
            if (file.key !in device.library.files) device.library.put(file.key, file.bytes)
            lostOutsideSync -= file.key.name
        }
        // A setlist names songs of the pool, in any spelling, which its shared copy then holds where the library does.
        val songs = if (key.kind == LibraryCollections.SETLISTS) SONG_NAMES.shuffled(random).take(random.nextInt(4)) else emptyList()
        val version = "v${++versions} by ${device.label}" + shown.joinToString("") { "\n{image: src=${it.key.name}}" } +
            attached.joinToString("") { "\n{meta: attachment ${it.key.name} Rehearsal take.pdf}" } + songs.joinToString("") { "\n$it" }
        val replacedVersion = device.library.put(key, version.encodeToByteArray())?.decodeToString()?.also { end(replacedOn, device, it) }
        // A save during the device's own run may come before the run lists the library, which then lists something.
        deletedByRun[device]?.listsAnything = true
        saved += version
        made += version
        putBacks?.noteSaved(device, key, version, replacedVersion)
        log += "${device.label} saves ${key.name} = $version"
    }

    /**
     * What the app's pruning does after a finished read: every picture and attachment none of this device's songs names,
     * nor its editor's unsaved text, is deleted.
     */
    private fun prune(device: Device) {
        val named = device.namedPictures() + device.heldPictures
        val unnamed = device.library.files.keys.filter { it.kind == LibraryCollections.FILES && it.name !in named }
        unnamed.forEach { device.library.files.remove(it) }
        if (unnamed.isNotEmpty()) log += "${device.label} prunes ${unnamed.joinToString { it.name }}"
    }

    /**
     * The editor's unsaved text on [device] changes: it names some of the files the device holds, whatever its songs name
     * (a line kept while the song lost it, or a file added and not saved yet), or the text is saved or discarded.
     */
    private fun editDraft(device: Device) {
        val files = device.library.files.keys.filter { it.kind == LibraryCollections.FILES }
        if (files.isEmpty() || random.nextInt(3) == 0) {
            discardDraft(device)
        } else {
            val named = files.filter { random.nextBoolean() }.ifEmpty { listOf(files.random(random)) }.toSet()
            device.heldPictures = named.mapTo(mutableSetOf()) { it.name }
            drafts[device] = named
            log += "${device.label}'s editor names ${named.joinToString { it.name }}"
        }
    }

    private fun discardDraft(device: Device) {
        if (device.heldPictures.isEmpty()) return
        device.heldPictures = emptySet()
        drafts -= device
        log += "${device.label}'s editor names nothing"
    }

    /**
     * Something outside Campfire writes other bytes under the name of a file in the folder, sometimes as many as the file
     * had, so that its size gives nothing away.
     */
    private fun damageFolderFile() {
        // Never the one intact copy that is sure to stay: what only the folder held, a writer outside Campfire destroys
        // for good, and a device keeps its copy only while one of its songs, or its editor, names it.
        val view = cloud.view()
        val kept = devices.flatMap { device -> device.library.files.filterKeys { it.name in device.namedPictures() + device.heldPictures }.toList() } + view.deleted
        val (key, file) = view.files.filter { (key, _) ->
            key.kind == LibraryCollections.FILES && kept.any { (other, bytes) -> other == key && isIntact(key, bytes) }
        }.randomOrNull(random) ?: return
        val bytes = file.bytes
        val damaged = if (random.nextBoolean()) bytes.reversedArray() + 0 else bytes.reversedArray()
        if (damaged.contentEquals(bytes)) return
        cloud.writeElsewhere(key, damaged)
        lostOutsideSync += key.name
        log += "the folder's ${key.name} is overwritten outside Campfire"
    }

    /**
     * The service deleting its trash for good, as Drive does with what has been there for 30 days, which the simulation's
     * hour stands in for: any time, a run's requests included. What only the trash held a promise of sync's covered
     * through the folder's history, a picture no device holds, is gone with it, as it is after 30 days.
     */
    private fun purgeTrash(during: Boolean = false) {
        val view = cloud.view()
        if (view.deleted.isEmpty()) return
        val held = (devices.flatMap { it.library.files.toList() } + view.files.map { (key, file) -> key to file.bytes })
            .filter { (key, bytes) -> isIntact(key, bytes) || key.kind.isDocument }.mapTo(mutableSetOf()) { it.first }
        val notePictures = notes?.picturesOnlyInTrash().orEmpty()
        if (!cloud.purgeTrash()) return
        notes?.lose(notePictures)
        lostOutsideSync += view.deleted.map { it.first }.filter { it.kind == LibraryCollections.FILES && it !in held }.map { it.name }
        log += (if (during) "  meanwhile " else "") + "the folder's trash is emptied"
    }

    private fun Device.namedPictures() = library.files.filterKeys { it.kind == LibraryCollections.SONGS }.values.flatMapTo(mutableSetOf()) { namedIn(it.decodeToString()) }

    private suspend fun delete(device: Device, key: SyncKey) {
        noteLeavingDuringRun(device)
        device.library.remove(key)?.decodeToString()?.let { version ->
            end(deletedOn, device, version)
            restorable.getOrPut(device) { mutableMapOf() }[key] = version
        }
        // A deletion during the device's own run is of a file the run may have brought down, after a pass that listed
        // nothing: the next pass lists the rest, and may delete this one from the folder as the user asked.
        deletedByRun[device]?.listsAnything = true
        log += "${device.label} deletes ${key.name}"
        sharing.noteDeletion(device, key)
    }

    private fun end(on: MutableMap<String, MutableSet<Device>>, device: Device, version: String) {
        saved -= version
        // With it go the versions whose day had already given way to its own in the folder.
        val inFolder = cloud.view().files.mapTo(mutableSetOf()) { (_, file) -> file.bytes.decodeToString() }
        // While its device's run goes, which may have sent it, whatever the folder holds.
        if (version in inFolder || device in syncing) {
            saved -= saved.filterTo(mutableSetOf()) { (it !in inFolder || device in syncing) && mayGiveWay(it, setOf(version)) }
        }
        listOfNotNull(version, undatedOf[version]).forEach { ended ->
            on.getOrPut(ended) { mutableSetOf() } += device
            // Done during the run too, whose end may not carry out this one.
            endedBeforeRun[device]?.remove(ended)
        }
    }

    /**
     * A file going from [device] during its own run may be one the run was to send in place of another version, which then
     * stays in the folder for the next run: this one carried out none of them for sure.
     */
    private fun noteLeavingDuringRun(device: Device) {
        endedBeforeRun[device]?.clear()
    }

    /** What a completed run of [device]'s made of the versions its user had replaced or deleted before it: they are gone from the folder too. */
    private fun forgetEndedBeforeRun(device: Device) {
        endedBeforeRun.remove(device).orEmpty().forEach { version ->
            deletedOn[version]?.remove(device)
            replacedOn[version]?.remove(device)
        }
    }

    /** Undo, or a restore from the recently deleted: the bytes a user deleted here back under their name. False where nothing can be put back. */
    private fun restore(device: Device): Boolean {
        val waiting = restorable[device]?.filterKeys { key -> device.library.files.keys.none { it.isSameFileAs(key) } }.orEmpty()
        val (key, version) = waiting.toList().randomOrNull(restoreRandom!!) ?: return false
        restorable.getValue(device) -= key
        store(device, key, version)
        log += "${device.label} restores ${key.name} = $version"
        return true
    }

    /**
     * [version] put under [key] again, with the pictures it names, which the app keeps for as long as the deletion can be
     * undone. What another device's user did to that very version, and no run has carried out yet, holds as it would had
     * nothing been deleted here: an edit of it, and a deletion of it, which that device can undo. Nor is it
     * promised on a device not connected yet, over a folder whose listings lag: nothing is marked there, so a deletion
     * another device made just before this one joined takes its copy too, as it takes every other, and only that device can
     * undo it. It is promised otherwise, but one as this device's last run left it only until another device's user puts
     * something else under its name ([forgetTakenOver]).
     */
    private fun store(device: Device, key: SyncKey, version: String) {
        val named = namedIn(version)
        (PICTURES + ATTACHMENTS).filter { it.key.name in named }.forEach { file ->
            if (file.key !in device.library.files) device.library.put(file.key, file.bytes)
            lostOutsideSync -= file.key.name
        }
        device.library.put(key, version.encodeToByteArray())
        gone -= version
        deletedByRun[device]?.listsAnything = true
        notePutUnder(device, key, version)
        fun isDueElsewhere(on: Map<String, Set<Device>>) = on[version].orEmpty().any { it !== device }
        val isJoiningLate = confirmsAbsences && !device.library.createdFiles.isRecording
        if (!isJoiningLate && !isDueElsewhere(replacedOn) && !isDueElsewhere(deletedOn)) saved += version
    }

    /** [version] is under [key] on [device] by its user's doing, which changes nothing where the last run left it there. */
    private fun notePutUnder(device: Device, key: SyncKey, version: String) {
        if (device.isAsLastRunLeft(key, version.encodeToByteArray())) undone[version] = device to key else undone -= version
    }

    /**
     * What is [undone] on [device] is a change to the run that takes up the one just cut off, which cannot tell it from the
     * user taking back what that one sent: it is kept beside another device's version then.
     */
    private fun noteUndoneKept(device: Device) {
        undone.filter { (version, place) ->
            place.first === device && device.library.files[place.second]?.decodeToString() == version && !device.isAsLastRunLeft(place.second, version.encodeToByteArray())
        }.keys.forEach { version ->
            undone -= version
        }
    }

    private suspend fun putBack(device: Device, putBack: SimulatedPutBacks.PutBack) {
        when (putBack) {
            is SimulatedPutBacks.PutBack.Version -> {
                val key = putBack.key
                val held = device.library.files.keys.firstOrNull { it.isSameFileAs(key) }
                if (putBack.isInPlace) end(replacedOn, device, device.library.files.getValue(key).decodeToString()) else held?.let { delete(device, it) }
                store(device, key, putBack.version)
                // Text changed back in place to what the index has is no change to a run, unless one had set out to send what is
                // taken back: another version in the folder is then taken over it.
                if (putBack.isInPlace && (putBack.version in undone || device.isAsIndexed(key, putBack.version.encodeToByteArray()))) saved -= putBack.version
                log += "${device.label} puts back ${key.name} = ${putBack.version}"
            }

            is SimulatedPutBacks.PutBack.Replaced -> {
                delete(device, putBack.key)
                save(device, putBack.key)
            }

            is SimulatedPutBacks.PutBack.Again -> {
                delete(device, putBack.key)
                store(device, putBack.key, putBack.version)
                // A run under way takes it for the file it listed, which may give way to another device's edit.
                if (device in syncing) saved -= putBack.version
                log += "${device.label} puts it back at once"
            }

            is SimulatedPutBacks.PutBack.DayGiven -> {
                val undated = device.library.put(putBack.key, putBack.version.encodeToByteArray())!!.decodeToString()
                gone -= putBack.version
                undatedOf[putBack.version] = undated
                // Its day alone is no change: another device's edit of a setlist the last run left takes its place.
                if (saved.remove(undated) && !device.isAsIndexed(putBack.key, putBack.version.encodeToByteArray())) saved += putBack.version
                log += "${device.label} reads ${putBack.key.name}, now ${putBack.version}"
            }

            is SimulatedPutBacks.PutBack.FoundThere -> {
                device.library.createdFiles.mark(putBack.key)
                log += "${device.label} restores ${putBack.key.name}, which is there already"
            }

            is SimulatedPutBacks.PutBack.Import -> {
                device.library.createdFiles.announce(putBack.announced)
                log += "${device.label} imports ${putBack.announced.joinToString { it.name }}, as far as:"
                putBack.written.forEach { (key, version) ->
                    store(device, key, version)
                    log += "  ${key.name} = $version"
                }
            }
        }
    }

    private suspend fun rename(device: Device, key: SyncKey) {
        val names = if (key.kind == LibraryCollections.SONGS) SONG_NAMES else SETLIST_NAMES
        val target = SyncKey(kind = key.kind, name = names.random(random))
        val files = device.library.files
        if (target == key || files.keys.any { it != key && it.isSameFileAs(target) }) return
        noteLeavingDuringRun(device)
        val bytes = files.remove(key)!!
        device.library.put(target, bytes)
        notePutUnder(device, target, bytes.decodeToString())
        log += "${device.label} renames ${key.name} to ${target.name}"
        sharing.noteRename(device, from = key, to = target)
    }

    private suspend fun syncStep(scope: TestScope, device: Device) {
        if (random.nextInt(2) == 0) {
            fault = Fault.entries.random(random)
            faultCountdown = 1 + random.nextInt(5)
        }
        deletesInPieces = random.nextInt(3) == 0
        // Only where the provider confirms absences, as one whose listings may be old or leave files out must. Dropbox pages
        // its listing to the end and was never measured doing either, and without the check a file left out is deleted here,
        // which loses a picture only this device held, and a song put back is taken for the deleted one still listed.
        val listingFault = if (!confirmsAbsences) null else when (random.nextInt(LISTING_FAULT_ODDS)) {
            0 -> FakeSyncProvider.ListingFault.Partial { random.nextInt(3) == 0 } to ", the first listing partial"
            // Counted in edits: one is two writes where versions are files, which a cloud that repeats names keeps.
            1 -> ((1 + random.nextInt(4)) * if (cloud.repeatsNames) 2 else 1).let {
                val notBefore = if (device in restarted) 0 else seenWrites[device] ?: 0
                FakeSyncProvider.ListingFault.Stale(writesAgo = it, notBefore = notBefore) to ", the first listing $it writes behind"
            }
            else -> null
        }
        cloud.listingFault = listingFault?.first
        restarted -= device
        isAccountFull = putBacks?.isAccountFull() == true
        val described = (if (isAccountFull) ", its account full" else "") + fault?.let { ", $it at request $faultCountdown" }.orEmpty() +
            (if (deletesInPieces) ", deleting in pieces" else "") + listingFault?.second.orEmpty()
        val result = runOn(scope, device, SyncDeletionPolicy.ASK, described)
        deletesInPieces = false
        isAccountFull = false
        cloud.listingFault = null
        val question = (result as? Attempt.Ended)?.result as? SyncEngine.Result.DeletionsNeedConfirmation ?: return
        if (random.nextBoolean()) {
            val answer = answers(device, question.direction).random(random)
            runOn(scope, device, answer)
        }
    }

    /** A run on [device] in a job of its own, which is what a fault stops. */
    private suspend fun runOn(scope: TestScope, device: Device, policy: SyncDeletionPolicy, described: String = ""): Attempt {
        log += "${device.label} syncs, $policy$described"
        var attempt: Attempt = Attempt.Stopped
        var violation: AssertionError? = null
        startCounting(device, policy)
        var isKilledAtEnd = false
        val job = scope.launch {
            attempt = try {
                Attempt.Ended(
                    device.attempt(cloud, policy) {
                        isKilledAtEnd = !killedInRequest && fault == Fault.KILLED && random.nextBoolean()
                        !isKilledAtEnd
                    },
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                violation = crashOf(exception)
                Attempt.Failed(exception.message.orEmpty())
            } catch (_: ProcessKilled) {
                Attempt.Killed
            } catch (error: AssertionError) {
                // A check that failed inside the run, which the run's job would otherwise take past this simulation.
                violation = error
                Attempt.Stopped
            }
        }
        running = job
        runningDevice = device
        job.join()
        syncing -= device
        violation?.let { throw it }
        running = null
        runningDevice = null
        actor = null
        cloud.restoreNetwork()
        if (killedInRequest) {
            killedInRequest = false
            log += "  ${device.label}'s process ends inside a request"
            attempt = Attempt.Killed
        }
        if (isKilledAtEnd) {
            log += "  ${device.label}'s run completed, killed before writing its index"
            attempt = Attempt.Killed
        }
        if (attempt == Attempt.Killed) {
            device.killed(random, isKilledBeforeForgetting = putBacks?.isKilledBeforeForgetting() == true)
            if (cloud.forgetsOwnWritesOnRestart) restarted += device
        }
        sharing.onRunEnded(device, isClean = attempt.isClean(device))
        fault = null
        device.library.onRead = {}
        device.library.onWrite = {}
        device.library.onDelete = {}
        log += "  ${device.label}'s run ${attempt.described()}"
        clocks[devices.indexOf(device)].afterRun()
        seenWrites[device] = cloud.writes
        checkGuard(device)
        if (!attempt.isCompleted) putBacks?.noteCutOff(device)
        noteUndoneKept(device)
        if (attempt.isCompleted) {
            lostLibraries -= device
            if (attempt.hasNoFailures) forgetEndedBeforeRun(device)
        }
        return attempt
    }

    /** A request that can suspend. */
    private suspend fun onRequest(request: CloudRequest) {
        if (random.nextInt(PURGE_ODDS_PER_REQUEST) == 0) purgeTrash(during = true)
        actor?.takeIf { it.hasNotes && notes?.isRefreshing() == true }?.notes?.refresh()
        // An answer lost alone matters where the request changed the folder, and the resend meets that change.
        if (fault == Fault.ANSWER_LOST && request.isWrite == false) return
        val due = dueFault(canRunElsewhere = true) ?: return
        if (due != Fault.ANOTHER_DEVICE_SYNCS) return strike(due, request.key, request)
        runElsewhere()
    }

    /** A user step and a run on another device while a request of the running device's waits. */
    private suspend fun runElsewhere() {
        // Never a device whose run is under way, this one's or one that started this one: a device runs one sync at a
        // time. Nor one in the middle of a stop, whose listing this may be: its run's step would wait for the stop, which
        // here waits for the run.
        val other = devices.filter { it !in syncing && it !in stopping }.randomOrNull(random) ?: return
        userStep(other)
        // The names a share takes on the way, since two of these may come within one step: a rename, then a deletion.
        sharing.observe()
        log += "  meanwhile ${other.label} syncs"
        val outer = actor
        startCounting(other, SyncDeletionPolicy.ASK)
        val attempt = try {
            other.attempt(cloud, SyncDeletionPolicy.ASK).let(Attempt::Ended)
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            crashOf(exception)?.let { throw it }
            Attempt.Failed(exception.message.orEmpty())
        } finally {
            actor = outer
            syncing -= other
        }
        log += "  meanwhile ${other.label}'s run ${attempt.described()}"
        sharing.onRunEnded(other, isClean = attempt.isClean(other))
        seenWrites[other] = cloud.writes
        checkGuard(other)
        noteUndoneKept(other)
        if (attempt.isCompleted) {
            lostLibraries -= other
            if (attempt.hasNoFailures) forgetEndedBeforeRun(other)
        }
    }

    /**
     * Counts what [device]'s run, about to start under [policy], deletes from here on. Songs and setlists only, as the
     * guard counts them: pictures follow the songs that name them.
     */
    private fun startCounting(device: Device, policy: SyncDeletionPolicy) {
        endedBeforeRun[device] = (deletedOn.entries + replacedOn.entries).filter { device in it.value }.mapTo(mutableListOf()) { it.key }
        deletedByRun[device] = RunDeletions(
            listsAnything = device.library.files.keys.any { it.kind.countsAsLibrary },
            policy = policy,
        )
        actor = device
        syncing += device
        sharing.onRunStarted(device, mayListStale = cloud.listingFault != null)
    }

    /** The pending [fault] if this request is the one it waits for; a request that cannot suspend never runs another device. */
    private fun dueFault(canRunElsewhere: Boolean): Fault? {
        val pending = fault ?: return null
        if (pending == Fault.ANOTHER_DEVICE_SYNCS && !canRunElsewhere) return null
        if (--faultCountdown > 0) return null
        fault = null
        return pending
    }

    /**
     * What [fault] does to the run, whose request is about the file [key] where it is about one. Inside one of a service's
     * own HTTP requests ([request]), whose failures the provider retries, the network fails it by the cloud's means: it
     * lands and its answer is lost with the device offline from then, or lost alone, the network staying up for the
     * provider's resend (a create answering that its id is taken, an update applied twice), or the service refuses it;
     * and the process ending
     * stops the run there, once the request landed.
     */
    private suspend fun strike(fault: Fault, key: SyncKey?, request: CloudRequest? = null) {
        if (fault != Fault.SAVE_DURING_RUN && fault != Fault.ANOTHER_DEVICE_SYNCS) sharing.onFault()
        when (fault) {
            Fault.OFFLINE -> request?.dropConnection?.invoke() ?: throw SyncNetworkException("Offline")
            Fault.ANSWER_LOST -> request?.loseAnswer?.invoke() ?: throw SyncNetworkException("Answer lost")
            Fault.REFUSED -> request?.refuse?.invoke() ?: throw Exception("Refused")
            Fault.STOPPED -> running?.cancel()
            Fault.KILLED -> if (random.nextBoolean()) {
                if (request?.dropConnection == null) throw ProcessKilled()
                killedInRequest = true
                runningDevice!!.notes.die()
                running?.cancel()
            } else {
                runningDevice!!.library.let { library ->
                    library.onWrite = { throw ProcessKilled() }
                    library.onDelete = { throw ProcessKilled() }
                }
            }

            Fault.SAVE_DURING_RUN -> {
                // The file the request is about, as often as not, since that is where a save meets the run's own change.
                val device = runningDevice!!.takeIf { it !in lostLibraries } ?: return
                // Never a picture: nothing in the app writes over one.
                val local = key?.takeIf { it.kind.countsAsLibrary }?.let { device.library.files.keys.firstOrNull { file -> file.isSameFileAs(it) } }
                if (local != null && random.nextBoolean()) save(device, local) else userStep(device, isInsideItsRequest = true)
            }
            Fault.READ_FAILS -> runningDevice!!.library.let { library ->
                library.onRead = {
                    library.onRead = {}
                    throw LibraryStorageException("Unreadable")
                }
            }

            Fault.WRITE_FAILS -> runningDevice!!.library.let { library ->
                library.onWrite = {
                    library.onWrite = {}
                    throw LibraryStorageException("Disk full")
                }
            }

            Fault.ANOTHER_DEVICE_SYNCS -> Unit
        }
    }

    /** The answers a user may give, the first being the one that carries out what they did. */
    private fun answers(device: Device, direction: SyncDeletionDirection) = when {
        direction == SyncDeletionDirection.LOCAL -> listOf(SyncDeletionPolicy.DELETE_LOCALLY, SyncDeletionPolicy.KEEP_AND_UPLOAD)
        device in lostLibraries -> listOf(SyncDeletionPolicy.KEEP_AND_DOWNLOAD)
        else -> listOf(SyncDeletionPolicy.DELETE_REMOTELY, SyncDeletionPolicy.KEEP_AND_DOWNLOAD)
    }

    /**
     * [device]'s run, however it ended, deleted no more on a side its answer did not waive than the guard lets through,
     * all its passes together, the private notes judged as a whole of their own: more than half of the songs and setlists its index knew at any point (at least
     * [DeletionGuard.MIN_DELETIONS_TO_ASK]) or all of them asks, as does more than half of either collection alone (at
     * least as many), and so does any remote deletion from a device whose library listed nothing. A file a first pass brought down counts as one the run knew, so a second pass deleting it
     * again counts as well. The index a plan is made from is never larger than the one the device reported, so a count
     * that is too many against that one was too many for the plans as well.
     */
    private fun checkGuard(device: Device) {
        val run = deletedByRun.remove(device) ?: return
        val (library, beside) = device.documentIndexKeysOfLastAttempt.partition { it.kind.countsAsLibrary }
        checkGuard(device, run, library.mapTo(mutableSetOf()) { it.folded() }, isLibrary = true)
        checkGuard(device, run, beside.mapTo(mutableSetOf()) { it.folded() }, isLibrary = false)
    }

    private fun checkGuard(device: Device, run: RunDeletions, index: Set<String>, isLibrary: Boolean) {
        val indexSize = index.size
        val deletedLocally = run.local.filter { it in index }
        val deletedRemotely = run.remote.filter { it in index }
        // A folded key starts with its collection's id.
        fun String.collection() = substringBefore('/')
        val indexSizeByCollection = index.groupingBy { it.collection() }.eachCount()
        fun Int.isTooMany(total: Int) = this >= DeletionGuard.MIN_DELETIONS_TO_ASK && this * 2 > total
        fun List<String>.isTooMany() = isNotEmpty() && (size == indexSize || size.isTooMany(indexSize)) ||
            groupingBy { it.collection() }.eachCount().any { (kind, count) -> count.isTooMany(indexSizeByCollection.getValue(kind)) }
        if (!run.policy.waivesLocalGuard) {
            check(!deletedLocally.isTooMany()) { "${device.label}: ${deletedLocally.size} of $indexSize files deleted locally without asking" }
        }
        if (!run.policy.waivesRemoteGuard) {
            check(!deletedRemotely.isTooMany()) { "${device.label}: ${deletedRemotely.size} of $indexSize files deleted remotely without asking" }
            check(!isLibrary || run.listsAnything || indexSize == 0 || deletedRemotely.isEmpty()) {
                "${device.label}: an empty library deleted from the folder without asking"
            }
        }
    }

    /**
     * The versions that gave way as they must: of the days users gave one setlist a conflict keeps one.
     */
    private fun forgetYielded(held: Set<String>) {
        saved -= (saved - held).filterTo(mutableSetOf()) { mayGiveWay(it, held) }
    }

    /** What is only [undone] is taken over by what another device's user put under its name, as a file nobody touched is. */
    private fun forgetTakenOver(device: Device, written: SyncKey) {
        val takenOver = undone.filterValues { (place, key) -> place === device && key.isSameFileAs(written) }.keys.toSet()
        saved -= takenOver
        undone -= takenOver
    }

    /**
     * What holds between any two steps: no saved version is gone from everywhere, none gone from everywhere is back by itself,
     * and no name is held twice.
     */
    private fun checkAlways() {
        val view = cloud.view()
        val everywhere = devices.flatMap { it.library.files.values } + view.files.map { it.second.bytes }
        val held = everywhere.mapTo(mutableSetOf()) { it.decodeToString() }
        forgetYielded(held)
        check(held.containsAll(saved)) { "Saved versions lost from every device and the folder: ${saved - held}" }
        val back = gone.intersect(held)
        // A listing older than the folder brings one back, as Drive's may: until the next run, but for good, beside a user's
        // own change under its name, or on a device that connects again meanwhile. So not checked once settled either.
        check(confirmsAbsences || back.isEmpty()) { "Versions replaced or deleted everywhere came back: $back" }
        gone += made - held
        // The folder's history counts: a picture whose only song is a conflict copy a run left on one device, unsent,
        // may be deleted everywhere else meanwhile, and that device's next completed run asks it back from there.
        // Only an intact copy counts: a damaged one in the folder is no picture of anybody's.
        val heldPictures = (devices.flatMap { it.library.files.toList() } + view.files.map { (key, file) -> key to file.bytes } + view.deleted)
            .filter { (key, bytes) -> key.kind == LibraryCollections.FILES && isIntact(key, bytes) }.mapTo(mutableSetOf()) { it.first.name }
        val namedBySaved = saved.flatMapTo(mutableSetOf()) { namedIn(it) } - lostOutsideSync
        notes?.checkAlways()
        check(heldPictures.containsAll(namedBySaved)) { "Pictures saved songs name lost from every device, the folder, and its history: ${namedBySaved - heldPictures}" }
        devices.forEach { device ->
            val damaged = device.library.files.filter { (key, bytes) -> key.kind == LibraryCollections.FILES && !isIntact(key, bytes) }.keys
            check(damaged.isEmpty()) { "${device.label} holds files whose bytes are not what their names say: ${damaged.map { it.name }}" }
            val lost = drafts[device].orEmpty().filter { it !in device.library.files }
            check(lost.isEmpty()) { "${device.label} lost files its editor's unsaved text names: ${lost.map { it.name }}" }
        }
        // A cloud that repeats names while devices write holds each once only settled, which [checkSettled] checks.
        val folder = if (cloud.repeatsNames) emptyList() else listOf("cloud" to view.files.map { it.first })
        (devices.map { it.label to it.library.files.keys } + folder).forEach { (label, keys) ->
            val twice = keys.groupBy { it.folded() }.filterValues { it.size > 1 }
            check(twice.isEmpty()) { "$label holds one name in several spellings: ${twice.values}" }
        }
        sharing.observe()
    }

    /**
     * Lets what the sharing actions started without waiting finish between steps. Over a provider that suspends on its
     * requests (Google Drive's) that work outlives the action's turn, and a step's checks would see it half done. Never
     * from inside a run's hook, where it could wait on what the run itself holds while the run waits on the hook.
     */
    private suspend fun awaitBackground() = devices.forEach { it.awaitBackground() }

    /**
     * Rounds of a run on every device until one moves nothing. A question about deletions is answered by deleting: every
     * deletion here is one a user made. A library that settles does so in a few rounds; one that does not is a bug. What
     * each device's run of the last round named as failed is returned.
     */
    private suspend fun settle(scope: TestScope): Map<Device, Set<String>> {
        repeat(MAXIMUM_SETTLING_ROUNDS) {
            val before = worldState()
            notes?.reopenAll()
            // A round a minute after the last, each run a step after the one before it: no service's listing lags behind
            // the previous round, as the measured lags are seconds.
            cloud.elapse(1.minutes)
            val failed = devices.associateWith { device ->
                cloud.elapse(stepTime)
                discardDraft(device)
                prune(device)
                var attempt = runOn(scope, device, SyncDeletionPolicy.ASK)
                val question = (attempt as? Attempt.Ended)?.result as? SyncEngine.Result.DeletionsNeedConfirmation
                if (question != null) {
                    attempt = runOn(scope, device, answers(device, question.direction).first())
                }
                awaitBackground()
                checkAlways()
                ((attempt as? Attempt.Ended)?.result as? SyncEngine.Result.Completed)?.summary?.failed.orEmpty().toSet()
            }
            if (worldState() == before) return failed
        }
        error("Still changing after $MAXIMUM_SETTLING_ROUNDS rounds of runs on every device")
    }

    /**
     * Every device and the folder hold one library, names compared the way the service compares them, with every saved
     * version in it and nothing marked as unsent.
     */
    private suspend fun checkSettled(failed: Map<Device, Set<String>>) {
        // A damaged copy that no device holds intact stays in the folder, which no device can replace, nor deletes, since
        // a song on another device may name it: a failure of the runs of every device whose songs name it, and of no
        // other run, nothing else failing once settled. No device holds it, so the library is compared without it.
        val view = cloud.view()
        val twice = view.files.groupBy { it.first.folded() }.filterValues { it.size > 1 }
        check(twice.isEmpty()) { "The folder settled holding one name several times: ${twice.keys}" }
        val intact = view.files.filter { (key, file) -> key.kind != LibraryCollections.FILES || isIntact(key, file.bytes) }
        val damaged = view.files.filter { it !in intact }.mapTo(mutableSetOf()) { it.first.name }
        val folder = intact.associate { (key, file) -> key.folded() to file.bytes.decodeToString() }
        devices.forEach { device ->
            val library = device.library.files.entries.associate { (key, bytes) -> key.folded() to bytes.decodeToString() }
            val known = device.collections.mapTo(mutableSetOf()) { it.id }
            check(library == folder.filterKeys { it.substringBefore('/') in known }) { "${device.label} settled on another library than the folder's" }
            val marks = device.marksLeft()
            check(marks.isEmpty()) { "${device.label} settled with files marked as its user's still: $marks" }
            val reported = damaged.intersect(device.namedPictures())
            check(failed[device] == reported) { "${device.label} settled reporting ${failed[device]} as failed, not the damaged copies its songs name, $reported" }
        }
        val held = folder.values.toSet()
        forgetYielded(held)
        check(held.containsAll(saved)) { "Saved versions lost: ${saved - held}" }
        val named = intact.filter { it.first.kind == LibraryCollections.SONGS }.flatMapTo(mutableSetOf()) { namedIn(it.second.bytes.decodeToString()) }
        val pictures = intact.filter { it.first.kind == LibraryCollections.FILES }.mapTo(mutableSetOf()) { it.first.name }
        check(pictures.all { it in named }) { "Settled with pictures no song names: ${pictures - named}" }
        // A song may name a picture that is nowhere, where the only device holding it lost its library folder after the
        // song went up: what sync promises is every picture of a version nobody replaced, deleted, or lost.
        val namedBySaved = saved.flatMapTo(mutableSetOf()) { namedIn(it) } - lostOutsideSync
        check(pictures.containsAll(namedBySaved)) { "Settled without pictures saved songs name: ${namedBySaved - pictures}" }
        sharing.checkSettled()
        notes?.checkSettled()
        cloud.settledProblems().let { problems -> check(problems.isEmpty()) { "The folder settled breaking its service's rules: $problems" } }
    }

    /** Stop sharing everything on a settled library, with nothing failing: no copy and no share is left, leftovers included. */
    private suspend fun stopEverythingSettled() {
        val device = devices.random(random)
        log += "${device.label} " + sharing.stopEverything(device)
        awaitBackground()
        val view = cloud.view()
        check(view.sharedFiles.isEmpty()) { "Stop sharing everything left the copies ${view.sharedFiles.keys}" }
        check(view.registry().links.isEmpty()) { "Stop sharing everything left the shares ${view.registry().links.map { it.shareId }}" }
    }

    /**
     * Every library, the folder, the shares, and every index, since a picture a device prunes and its run brings down
     * again leaves the files as they were but its index knowing it, which the next round then deletes.
     */
    private fun worldState() = devices.map { it.library.files.entries.associate { (key, bytes) -> key.path to bytes.decodeToString() } } +
        devices.map { it.indexState } +
        listOf(cloud.view().files.map { (key, file) -> key.path + "=" + file.bytes.decodeToString() + "@" + file.revision }.sorted()) +
        listOf(sharing.state().associateWith { "" })

    private fun describeWorld() = buildString {
        appendLine("Steps:")
        log.forEach { appendLine("  $it") }
        devices.forEach { device ->
            appendLine("${device.label} (${device.library.naming}): ${device.library.files.entries.joinToString { (key, bytes) -> "${key.name}=${bytes.decodeToString()}" }}")
        }
        appendLine("Cloud: ${cloud.view().files.joinToString { (key, file) -> "${key.name}=${file.bytes.decodeToString()}" }}")
        appendLine("Saved: ${saved.sorted()}")
        append(sharing.describe())
    }

    private fun SyncKey.isSameFileAs(other: SyncKey) = kind == other.kind && LibraryFiles.isSameLibraryName(name, other.name)

    private fun SyncKey.folded() = "${kind.id}/${LibraryFiles.identityKey(name)}"

    private sealed interface Attempt {
        data class Ended(val result: SyncEngine.Result) : Attempt
        data class Failed(val message: String) : Attempt
        data object Stopped : Attempt
        data object Killed : Attempt

        val isCompleted get() = (this as? Ended)?.result is SyncEngine.Result.Completed

        val hasNoFailures get() = ((this as? Ended)?.result as? SyncEngine.Result.Completed)?.summary?.failed?.isEmpty() == true
    }

    /** Whether a run got through its shared-copy step's final edit and everything after it. */
    private fun Attempt.isClean(device: Device) = (this as? Attempt.Ended)?.result is SyncEngine.Result.Completed && device.areSharedCopiesSettled

    private fun Attempt.described() = when (this) {
        is Attempt.Ended -> when (val result = result) {
            is SyncEngine.Result.Completed -> result.summary.run {
                "completed (down $downloaded, up $uploaded, deleted here $deletedLocally, there $deletedRemotely, " +
                    "conflicts $conflicts, failed $failed)"
            }

            is SyncEngine.Result.DeletionsNeedConfirmation -> "asks before deleting ${result.count} of ${result.total} ${result.direction}"
        }

        is Attempt.Failed -> "failed: $message"
        Attempt.Stopped -> "stopped"
        Attempt.Killed -> "killed"
    }

    /**
     * What may happen to a run part way, at the request a step picks: the failures of the storage strike its next call.
     * [KILLED] strikes at the request or at the next local write or deletion, or, for a run that gets to its end first,
     * after it, before the index it ended with is written.
     */
    private enum class Fault { OFFLINE, ANSWER_LOST, REFUSED, STOPPED, KILLED, READ_FAILS, WRITE_FAILS, SAVE_DURING_RUN, ANOTHER_DEVICE_SYNCS }

    /**
     * The process gone, which nothing in the app gets to answer: an [Error], which no file's failure is caught as, so
     * that it ends the run where it struck, and a write it strikes before never lands.
     */
    private class ProcessKilled : Error("Killed")

    private class NamedFile(val key: SyncKey, val bytes: ByteArray)

    /**
     * A device's clock, [offset] away from the true time [world]; one whose offset is negative and grows after every run
     * steps backwards between runs, as a clock set by hand or by a network that disagrees does.
     */
    private class SkewedClock(private val world: () -> Instant, private var offset: Duration) : Clock {

        private val stepsBack = offset < Duration.ZERO && offset > -(1.days)

        override fun now() = world() + offset

        fun afterRun() {
            if (stepsBack) offset -= 1.hours
        }
    }

    /** What one run deleted so far, by folded name, and whether its library listed anything, and its answer. */
    private class RunDeletions(var listsAnything: Boolean, val policy: SyncDeletionPolicy) {
        val local = mutableSetOf<String>()
        val remote = mutableSetOf<String>()
    }

    private companion object {
        const val MAXIMUM_SETTLING_ROUNDS = 6
        const val RESTORE_SEED_OFFSET = 1_000_003
        const val PUT_BACK_SEED_OFFSET = 2_000_003
        const val NOTES_SEED_OFFSET = 3_000_017

        /**
         * What sync logs on the way, dropped by default: thousands of runs log megabytes, which the suite's report keeps
         * and the slower targets print slowly. A failure prints its seed, which replays it with a logger of one's own.
         */
        val QUIET = Logger {}

        /** One step in this many lists partially, and one more stale: rare enough that most runs stay ordinary. */
        const val LISTING_FAULT_ODDS = 16

        /** One request in this many is met by the trash emptied just before it, besides a step in a hundred. */
        const val PURGE_ODDS_PER_REQUEST = 400

        // Escaped, so that no editor or formatter folds the composed and the decomposed spelling into one.
        val SONG_NAMES = listOf(
            "song_1.cho", *listOf(HardName.CYRILLIC, HardName.HINDI, HardName.CASE_CHANGES_LENGTH, HardName.EMOJI_JOINED, HardName.LONG_WORD).map { it.text + ".cho" }.toTypedArray(), "song_1 (2).cho",
            "hallelujah.cho", "Hallelujah.cho", "HALLELUJAH.cho", "café.cho", "café.cho", "Café.cho", "CAFE\u0301.cho",
            // As long as a file system takes, so that its copies are numbered within that.
            "a".repeat(251) + ".cho",
        )
        /**
         * The file systems a library lives on, a Mac's twice: as APFS keeps the name it was given, and as an HFS+ volume
         * keeps every name decomposed; and an iPhone's twice, one of them updated on the way. A write through another spelling may leave the file under either spelling.
         */
        val PLATFORMS = listOf(
            FileSystemNaming.EXACT,
            FileSystemNaming.WINDOWS,
            FileSystemNaming.WINDOWS.copy(takesWrittenSpelling = true),
            FileSystemNaming.IPHONE,
            FileSystemNaming.IPHONE_LISTING_DECOMPOSED,
            FileSystemNaming.MAC,
            FileSystemNaming.MAC.copy(takesWrittenSpelling = true),
            FileSystemNaming.MAC.copy(storesDecomposed = true),
        )
        val PICTURES = (1..4).map { number -> namedFile("picture $number", ".png") }
        val ATTACHMENTS = (1..2).map { number -> namedFile("attachment $number", ".pdf") }

        /** A day behind, a day ahead, and one stepping back an hour after every run of its device. */
        val CLOCK_OFFSETS = listOf(-(1.days), 1.days, -(1.hours))

        fun namedFile(text: String, extension: String) = text.encodeToByteArray().let { bytes ->
            NamedFile(SyncKey(kind = LibraryCollections.FILES, name = localContentHash(bytes).take(16) + extension), bytes)
        }

        fun namedIn(text: String) = libraryFilesNamedBy(text)

        fun isIntact(key: SyncKey, bytes: ByteArray) = LibraryFiles.isLibraryFileNamedFor(key.name, localContentHash(bytes))

        val SETLIST_NAMES = listOf("gig.setlist.json", "Gig.setlist.json", "gig (2).setlist.json", "rehearsal.setlist.json")
    }
}

/** The failure of the test where [exception] ended a run and is a crash of its code rather than what the world can answer it (no network, a refusal, a full disk). */
internal fun crashOf(exception: Exception) = (exception as? RuntimeException)?.let { AssertionError("A run crashed: $it", it) }
