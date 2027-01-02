/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.library

import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields.Field
import com.pandulapeter.campfire.chordpro.edit.libraryFilesNamedBy
import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.model.importing.ImportBookkeeping
import com.pandulapeter.campfire.data.model.importing.ImportChoices
import com.pandulapeter.campfire.data.model.importing.ImportConflictResolution
import com.pandulapeter.campfire.data.model.importing.ImportEntryKey
import com.pandulapeter.campfire.data.model.importing.ImportPlan
import com.pandulapeter.campfire.data.model.importing.ImportResult
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.preferences.SongOverrides
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.EditorDraft
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.song.SongContent
import com.pandulapeter.campfire.data.model.song.songTextHash
import com.pandulapeter.campfire.data.repository.api.SongRepository
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import com.pandulapeter.campfire.data.source.local.implementation.InMemoryFileStorage
import com.pandulapeter.campfire.data.source.local.implementation.library.GeneratedLibrary.Companion.versionOf
import com.pandulapeter.campfire.data.source.local.implementation.mapper.toDocument
import com.pandulapeter.campfire.data.source.local.implementation.mapper.toModel
import com.pandulapeter.campfire.data.source.local.implementation.model.SetlistDocumentFormat
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StorageDirectory
import com.pandulapeter.campfire.domain.api.deletion.ForgetDeletedUseCase
import com.pandulapeter.campfire.domain.api.importing.ApplyImportUseCase
import com.pandulapeter.campfire.domain.api.importing.DeleteImportStagingUseCase
import com.pandulapeter.campfire.domain.api.importing.PrepareImportUseCase
import com.pandulapeter.campfire.domain.api.library.LoadScreenDataUseCase
import com.pandulapeter.campfire.domain.api.preferences.UpdateUserPreferencesUseCase
import com.pandulapeter.campfire.domain.api.setlists.CreateSetlistUseCase
import com.pandulapeter.campfire.domain.api.setlists.DeleteSetlistUseCase
import com.pandulapeter.campfire.domain.api.setlists.EditSetlistUseCase
import com.pandulapeter.campfire.domain.api.setlists.RestoreSetlistUseCase
import com.pandulapeter.campfire.domain.api.setlists.UpdateSetlistUseCase
import com.pandulapeter.campfire.domain.api.songs.CreateSongFromTextUseCase
import com.pandulapeter.campfire.domain.api.songs.DeleteSongUseCase
import com.pandulapeter.campfire.domain.api.songs.DuplicateSongUseCase
import com.pandulapeter.campfire.domain.api.songs.EditSongsUseCase
import com.pandulapeter.campfire.domain.api.songs.RenameSongFileUseCase
import com.pandulapeter.campfire.domain.api.songs.RestoreSongUseCase
import com.pandulapeter.campfire.domain.api.songs.SaveEditedSongUseCase
import com.pandulapeter.campfire.domain.api.songs.SaveSongContentUseCase
import com.pandulapeter.campfire.domain.api.styles.DeleteStyleUseCase
import com.pandulapeter.campfire.domain.api.styles.RenameStyleUseCase
import com.pandulapeter.campfire.data.repository.api.StyleRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate
import java.util.zip.ZipInputStream
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * One device used at random from [seed] through the app's own use cases, repositories, and local sources, over a storage
 * in memory: songs, setlists, and styles made, edited, renamed, deleted, brought back, and imported, the app restarted in
 * between, and now and then a write failing, a full device, or the process ending in the middle of an operation.
 *
 * [expected] is what the user was promised, worked out beside the app from what each operation says it does. After every
 * one, the files are exactly that, what the app lists is what its files hold, and every picture a song names is there.
 * An operation cut short may leave what [Operation] allows it to, and nothing else: no other song or setlist touched, no
 * song gone that cannot be brought back, no reference to a song that is not there, and nothing changed at all where the
 * operation said that it failed.
 */
internal class LibrarySimulation(private val seed: Int) {

    private val random = Random(seed)
    private val generated = GeneratedLibrary(random)
    private val disk = InMemoryFileStorage(foldsNames = random.nextBoolean())
    private lateinit var device: SimulatedDevice
    private lateinit var expected: LibraryContents

    /** Who each file is, whatever it is called by now: a song or setlist brought back is the one that was deleted. */
    private val songIds = mutableMapOf<String, Int>()
    private val setlistIds = mutableMapOf<String, Int>()
    private var lastId = 0
    private val deletions = mutableListOf<Deletion>()
    private val letGo = mutableListOf<Deletion>()

    /** The deletions cut off before their file went, which is then both in the library and waiting to be restored. */
    private val twins = mutableSetOf<String>()

    /**
     * The setlists, by their ids, that a song came back into which was the last one there, whatever they held by then: it is
     * at their end wherever it stood, and those that came back later stand beside it.
     */
    private val reordered = mutableSetOf<Int>()
    private val trail = mutableListOf<String>()
    private var hasUnsavedPreferences = false
    private var areRecordsWritten = true

    /** An entry as a deletion found it, without the breaks before it, which are not the song's, and the song it named, null where the library had none of the name. */
    private data class NamedEntry(val entry: Setlist.Entry, val songId: Int?)

    private sealed interface Deletion {
        val handle: RecentlyDeleted
    }

    /** [places] by the setlist's id, null where an operation cut short left unclear who is who. */
    private class SongDeletion(
        override val handle: RecentlyDeleted.Song,
        var songId: Int?,
        val text: String,
        val overrides: SongOverrides,
        var places: Map<Int, List<NamedEntry>>?,
        /** The setlists that a song deleted beside this one came back to, where it may stand next to that one now. */
        val gained: MutableSet<Int> = mutableSetOf(),
    ) : Deletion

    private class SetlistDeletion(
        override val handle: RecentlyDeleted.Setlist,
        var setlistId: Int?,
        val setlist: Setlist,
        var entries: List<NamedEntry>?,
    ) : Deletion

    /** What an operation answered: whether it says all of it was done, and what the library then holds. */
    private class Answer(val isWhole: Boolean = true, val contents: suspend (actual: LibraryContents) -> LibraryContents)

    /**
     * One operation and what it may leave behind where it is cut short, beside everything as it was: [songs] and [styles]
     * by name the texts a file may hold instead, null for gone; [newSong], [setlist], and [newSetlist] what else may be
     * there; [song], the one whose references may follow it.
     */
    private class Operation(
        val name: String,
        val songs: Map<String, (String?) -> Boolean> = emptyMap(),
        val newSong: (String) -> Boolean = { false },
        val setlists: Map<String, (Setlist?) -> Boolean> = emptyMap(),
        val newSetlist: (Setlist) -> Boolean = { false },
        val styles: Map<String, (String?) -> Boolean> = emptyMap(),
        val newStyle: (String) -> Boolean = { false },
        val song: String? = null,
        val deletedSong: String? = null,
        val deletedSetlist: String? = null,
        val doesChangeIdentities: Boolean = false,
        val canThrowHalfway: Boolean = false,
        val run: suspend () -> Answer,
    )

    suspend fun run(steps: Int) {
        try {
            seedLibrary()
            open()
            expected = device.contentsOnDisk()
            nameEverything()
            repeat(steps) { step() }
            finish()
        } catch (throwable: Throwable) {
            throw AssertionError("Seed $seed, after:\n${trail.joinToString("\n") { "  $it" }}\n${throwable.message ?: throwable}", throwable)
        } finally {
            if (::device.isInitialized) device.close()
        }
    }

    private inline fun <reified T : Any> use() = device.koin.get<T>()

    /** Files from before the app named them, and two that are nobody's to touch: a damaged setlist, and a later version's. */
    private suspend fun seedLibrary() {
        disk.writeText(StorageDirectory.SONGS, "Wonderwall.cho", generated.songText(title = "Wonderwall"))
        disk.writeText(StorageDirectory.SONGS, "my song.cho", generated.songText(title = "River", artist = "Ann"))
        val setlist = generated.setlist(emptyList()).copy(
            title = "By hand",
            entries = listOf(generated.entry("wonderwall.cho"), generated.entry("my song.cho"), generated.entry("lost.cho")),
        )
        disk.writeText(StorageDirectory.SETLISTS, "By Hand.setlist.json", SetlistDocumentFormat.encode(setlist.toDocument()))
        UNTOUCHED.forEach { (name, text) -> disk.writeText(StorageDirectory.SETLISTS, name, text) }
    }

    private suspend fun open() {
        device = SimulatedDevice(disk).start()
    }

    private suspend fun step() {
        // The clock tells two deletions apart, which no user makes within a millisecond.
        delay(2)
        when (random.nextInt(20)) {
            0 -> restart()
            1 -> {
                trail += "rescan"
                use<LoadScreenDataUseCase>()(isRescan = true)
            }
            2 -> deleteAndRestoreEverything()
            3 -> if (random.nextBoolean()) deleteAndRestoreInOneSetlist() else takeTheNameOfADeletedSong()
            else -> perform(operation(), fault = if (random.nextInt(4) == 0) Fault.entries.random(random) else null)
        }
        check()
    }

    private suspend fun restart() {
        trail += "restart"
        device.storage.kill()
        device.close()
        open()
        afterRestart()
    }

    private suspend fun afterRestart() {
        // Only this process could bring those back, and only it knew the preferences it could not write.
        val lost = deletions.filter { !it.handle.isKept }
        deletions -= lost.toSet()
        // A place in a setlist gone with them is one in whichever has its name now.
        forgetPlacesIn(lost.filterIsInstance<SetlistDeletion>().map { it.setlistId })
        // One whose record could not be deleted when it was brought back is offered again.
        val listed = device.recentlyDeleted.entries.value.orEmpty().map { it.id }
        letGo.filter { it.handle.id in listed }.forEach { deletion ->
            deletion.becomeOneMore()
            deletions += deletion
        }
        letGo.clear()
        if (hasUnsavedPreferences) expected = expected.copy(overrides = device.contentsOnDisk().overrides)
        hasUnsavedPreferences = false
        areRecordsWritten = true
    }

    private suspend fun check() {
        assertContents(expected.copy(overrides = emptyMap()), device.contentsOnDisk().copy(overrides = emptyMap()))
        assertEquals(expected.overrides, device.overridesShown(), "What the songs are played by")
        hasUnsavedPreferences = hasUnsavedPreferences && device.contentsOnDisk().overrides != expected.overrides
        if (!hasUnsavedPreferences) assertEquals(expected.overrides, device.contentsOnDisk().overrides, "What the songs are played by after a restart")
        device.checkListsAgreeWithDisk(areRecordsWritten)
        assertEquals(
            deletions.filter { it.handle.isKept }.map { it.handle.id }.toSet(),
            device.recentlyDeleted.entries.value.orEmpty().map { it.id }.toSet(),
            "The recent deletions",
        )
        UNTOUCHED.forEach { (name, text) -> assertEquals(text, device.storage.readText(StorageDirectory.SETLISTS, name), name) }
        listOf(expected.songs, expected.setlists, expected.styles).forEach { files ->
            assertEquals(files.size, files.keys.map(LibraryFiles::identityKey).distinct().size, "Two files differ only in case: ${files.keys}")
        }
        val files = device.storage.listNames(StorageDirectory.FILES).toSet()
        expected.songs.forEach { (name, text) -> assertEquals(emptySet(), libraryFilesNamedBy(text) - files, "The pictures of $name that are gone") }
    }

    private fun assertContents(expected: LibraryContents, actual: LibraryContents) {
        assertEquals(expected.songs.toSortedMap(), actual.songs.toSortedMap(), "The songs")
        assertEquals(expected.setlists.toSortedMap(), actual.setlists.toSortedMap(), "The setlists")
        assertEquals(expected.styles.toSortedMap(), actual.styles.toSortedMap(), "The styles")
        assertEquals(expected.overrides, actual.overrides, "What the songs are played by")
    }

    /** What an operation that cannot do what it was asked says with a null, which only a fault may bring about. */
    private class NoAnswer(message: String) : IllegalStateException(message)

    private fun <T : Any> answered(answer: T?, message: () -> String): T = answer ?: throw NoAnswer(message())

    private suspend fun perform(operation: Operation, fault: Fault?) {
        val before = expected
        if (fault != null) device.storage.arm(fault, writesBefore = random.nextInt(MAX_WRITES_BEFORE_FAULT))
        trail += operation.name
        val outcome = runCatching { operation.run() }
        val hasTripped = device.storage.hasTripped
        device.storage.heal()
        if (!hasTripped) {
            expected = outcome.getOrThrow().contents(device.contentsOnDisk())
            nameEverything()
            return
        }
        trail += "  cut short by $fault: ${outcome.exceptionOrNull() ?: "answered"}"
        // Only what the fault can come to: anything else is the app crashing on it, or an answer that is wrong whatever failed.
        outcome.exceptionOrNull()?.let { failure ->
            if (generateSequence(failure) { it.cause }.none { it is LibraryStorageException || it is ProcessDeath || it is NoAnswer }) throw failure
        }
        val answer = outcome.getOrNull()
        if (fault == Fault.DEATH) {
            device.close()
            open()
            afterRestart()
        }
        val actual = device.contentsOnDisk().copy(overrides = if (fault == Fault.DEATH) device.contentsOnDisk().overrides else device.overridesShown())
        hasUnsavedPreferences = fault != Fault.DEATH
        areRecordsWritten = areRecordsWritten && fault == Fault.DEATH
        when {
            // Whatever it could not do does not show in the library, or it would have said so.
            answer != null && answer.isWhole -> assertContents(answer.contents(actual).copy(overrides = emptyMap()), actual.copy(overrides = emptyMap()))
            fault != Fault.DEATH && answer == null && !operation.canThrowHalfway ->
                assertContents(before.copy(overrides = emptyMap()), actual.copy(overrides = emptyMap()))
            else -> checkCutShort(operation, before, actual)
        }
        adopt(operation, before, actual)
    }

    private fun checkCutShort(operation: Operation, before: LibraryContents, actual: LibraryContents) {
        checkFiles("song", before.songs, actual.songs, operation.songs, operation.newSong)
        checkFiles("style", before.styles, actual.styles, operation.styles, operation.newStyle)
        val follows = operation.song?.let { name -> actual.songs.filterValues { it == before.songs[name] }.keys + name }
        fun isFollower(entry: Setlist.Entry) = follows != null && follows.any { LibraryFiles.isSameLibraryName(it, entry.songFileName) }
        // The song under two spellings of its name is one entry under its new one.
        fun Setlist.withoutFollower() = entries.firstOrNull(::isFollower).let { first ->
            copy(entries = entries.map { if (it === first) it.copy(songFileName = "") else it }).without(::isFollower)
        }
        before.setlists.forEach { (name, setlist) ->
            val now = actual.setlists[name]
            val isAllowed = now == setlist || operation.setlists[name]?.invoke(now) == true ||
                (now != null && follows != null && (now.withoutFollower() == setlist.withoutFollower() || (operation.deletedSong != null && now == setlist.withoutSong(operation.song))))
            assertTrue(isAllowed, "The setlist $name was $setlist and is $now")
        }
        (actual.setlists - before.setlists.keys).values.forEach { assertTrue(operation.newSetlist(it), "A setlist nobody made: $it") }
        val setlistsNow = actual.setlists.values
        val namesBefore = before.songs.keys.mapTo(mutableSetOf(), LibraryFiles::identityKey)
        val namesNow = actual.songs.keys.mapTo(mutableSetOf(), LibraryFiles::identityKey)
        setlistsNow.flatMap { it.entries }.map { it.songFileName }.filter { LibraryFiles.identityKey(it) in namesBefore - namesNow }.forEach {
            // Only the song deleted, whose deletion brings it back to where the setlist still names it.
            assertTrue(operation.deletedSong != null && LibraryFiles.isSameLibraryName(it, operation.deletedSong), "A setlist names $it, which is gone")
        }
        // Listed, or with no room for a record still known to the message that offers Undo.
        val entries = device.recentlyDeleted.entries.value.orEmpty() + deletions.map { it.handle }
        operation.deletedSong?.takeIf { it !in actual.songs }?.let { name ->
            assertTrue(entries.any { it is RecentlyDeleted.Song && it.song.fileName == name && it.song.text == before.songs[name] }, "$name is gone for good")
        }
        operation.deletedSetlist?.takeIf { it !in actual.setlists }?.let { name ->
            assertTrue(entries.any { it is RecentlyDeleted.Setlist && it.setlist.copy(size = 0) == before.setlists[name] }, "$name is gone for good")
        }
        operation.songs.filterValues { it(null) }.keys.filter { it != operation.deletedSong && it !in actual.songs }.forEach { name ->
            assertTrue(before.songs[name] in actual.songs.values, "$name is gone")
        }
        operation.setlists.keys.filter { it != operation.deletedSetlist && it !in actual.setlists }.forEach { name ->
            assertTrue((actual.setlists - before.setlists.keys).isNotEmpty(), "$name is gone")
        }
    }

    private fun checkFiles(what: String, before: Map<String, String>, actual: Map<String, String>, allowed: Map<String, (String?) -> Boolean>, isNewAllowed: (String) -> Boolean) {
        before.forEach { (name, text) -> assertTrue(actual[name] == text || allowed[name]?.invoke(actual[name]) == true, "The $what $name was\n$text\nand is\n${actual[name]}") }
        (actual - before.keys).forEach { (name, text) -> assertTrue(isNewAllowed(text), "A $what nobody made: $name\n$text") }
    }

    /** What an operation cut short left is the library from here on, and what it left unclear is no longer asked about. */
    private fun adopt(operation: Operation, before: LibraryContents, actual: LibraryContents) {
        val entries = device.recentlyDeleted.entries.value.orEmpty()
        val listed = entries.associateBy { it.id }
        if (operation.doesChangeIdentities) {
            deletions.forEach { it.forgetWhoIsWho() }
            operation.setlists.keys.forEach(setlistIds::remove)
            operation.songs.keys.forEach(songIds::remove)
        }
        val (still, restored) = deletions.partition { !it.handle.isKept || it.handle.id in listed }
        deletions.retainAll(still)
        letGo += restored
        val known = deletions.map { it.handle.id }
        entries.filter { it.id !in known }.forEach { entry ->
            deletions += when (entry) {
                is RecentlyDeleted.Song -> songDeletion(entry, before, checkNotNull(operation.deletedSong) { "A deletion nobody made: $entry" })
                is RecentlyDeleted.Setlist -> setlistDeletion(entry, before, checkNotNull(operation.deletedSetlist) { "A deletion nobody made: $entry" })
            }
        }
        deletions.filter { it.handle.id !in known }.forEach { cutShort ->
            val isStillThere = if (cutShort is SongDeletion) operation.deletedSong in actual.songs else operation.deletedSetlist in actual.setlists
            if (isStillThere) twins += cutShort.also { it.becomeOneMore() }.handle.id
        }
        expected = actual
        nameEverything()
    }

    /**
     * A deletion naming a deleted song by [renamed] can no longer tell it from the library's, which was called [name] until
     * now and has that name from here on: both are entries of that one name.
     */
    private fun forgetWhoIsWho(name: String, renamed: String) {
        fun isNameOfDeleted(name: String) = deletions.any { it is SongDeletion && LibraryFiles.isSameLibraryName((latest(it) as RecentlyDeleted.Song).song.fileName, name) }
        if (songIds[renamed] != null && !isNameOfDeleted(name) && !LibraryFiles.isSameLibraryName(name, renamed)) return followRename(renamed)
        forgetWhoIsWho(listOfNotNull(renamed, name.takeIf { isNameOfDeleted(renamed) }))
    }

    /**
     * A deletion that names a deleted song by the name [renamed] another song took names one of the two from then on, played
     * as it was: a song's own deletion that song, and any other the one that has the name now.
     */
    private fun followRename(renamed: String) {
        val id = songIds.getValue(renamed)
        fun List<NamedEntry>.following(ownId: Int?): List<NamedEntry>? {
            val namesakes = filter { it.songId != id && LibraryFiles.isSameLibraryName(it.entry.songFileName, renamed) }
            if (namesakes.any { it.songId == null || it.songId in songIds.values }) return null
            val isOwn = namesakes.any { it.songId == ownId }
            if (isOwn && namesakes.size > 1) return null
            return if (isOwn) filterNot { it.songId == id } else map { if (it.songId == id) it.copy(entry = it.entry.copy(songFileName = renamed)) else it }.let { if (any { it.songId == id }) it - namesakes.toSet() else it }
        }
        deletions.forEach { deletion ->
            when (deletion) {
                is SongDeletion -> deletion.places = deletion.places?.mapValues { (_, place) -> place.following(ownId = deletion.songId) ?: return@forEach deletion.forgetWhoIsWho() }
                is SetlistDeletion -> deletion.entries = deletion.entries?.following(ownId = null)
            }
        }
    }

    private fun forgetWhoIsWho(names: List<String>) = deletions.forEach { deletion ->
        fun List<NamedEntry>.isUnclear() = any { was -> names.any { LibraryFiles.isSameLibraryName(was.entry.songFileName, it) } }
        when (deletion) {
            is SongDeletion -> if (deletion.places?.values?.any { it.isUnclear() } == true) deletion.places = null
            is SetlistDeletion -> if (deletion.entries?.isUnclear() == true) deletion.entries = null
        }
    }

    /** What this brings back is one more song or setlist from here on, beside the very one that is in the library already. */
    private fun Deletion.becomeOneMore() {
        forgetWhoIsWho()
        if (this is SongDeletion) songId = null else if (this is SetlistDeletion) setlistId = null
    }

    private fun forgetPlacesIn(setlists: Collection<Int?>) =
        deletions.forEach { deletion -> if (deletion is SongDeletion && deletion.places?.keys.orEmpty().any { it in setlists }) deletion.places = null }

    private fun Deletion.forgetWhoIsWho() {
        if (this is SongDeletion) places = null else if (this is SetlistDeletion) entries = null
    }

    /** Forgets who the files that are gone were, and gives every new one an id. */
    private fun nameEverything() {
        // What names one of two that are one and the same may come back beside either.
        if (deletions.any { it.handle.id in twins }) deletions.forEach { it.forgetWhoIsWho() }
        songIds.keys.retainAll(expected.songs.keys)
        setlistIds.keys.retainAll(expected.setlists.keys)
        (expected.songs.keys - songIds.keys).forEach { songIds[it] = ++lastId }
        (expected.setlists.keys - setlistIds.keys).forEach { setlistIds[it] = ++lastId }
    }

    private fun songIdOf(name: String) = songIds.entries.firstOrNull { LibraryFiles.isSameLibraryName(it.key, name) }?.value

    private fun Setlist.named() = entries.map { NamedEntry(it.copy(breaks = emptyList()), songIdOf(it.songFileName)) }

    private fun songDeletion(handle: RecentlyDeleted.Song, before: LibraryContents, name: String) = SongDeletion(
        handle = handle,
        songId = songIds[name],
        text = before.songs.getValue(name),
        overrides = before.overrides[name] ?: SongOverrides(),
        places = before.setlists.filterValues { setlist -> setlist.entries.any { LibraryFiles.isSameLibraryName(it.songFileName, name) } }
            .entries.associate { (setlistName, setlist) -> setlistIds.getValue(setlistName) to setlist.named() },
    )

    private fun setlistDeletion(handle: RecentlyDeleted.Setlist, before: LibraryContents, name: String) =
        SetlistDeletion(handle = handle, setlistId = setlistIds[name], setlist = before.setlists.getValue(name), entries = before.setlists.getValue(name).named())

    // The operations.

    private suspend fun operation(): Operation = when (random.nextInt(17)) {
        0, 1 -> createSong()
        2 -> saveSong()
        3 -> editSongs()
        4 -> duplicateSong()
        5, 6 -> renameSong()
        7 -> deleteSong()
        8 -> restore()
        9 -> forget()
        10 -> createSetlist()
        11 -> editSetlist()
        12, 13 -> updateSetlist()
        14 -> deleteSetlist()
        15 -> if (random.nextBoolean()) changeStyle() else changeOverrides()
        else -> import()
    } ?: createSong()

    /** [name] given to a new file: free under any case, or the file it would have replaced is lost. */
    private fun requireFree(name: String, taken: Collection<String>) =
        assertTrue(taken.none { LibraryFiles.isSameLibraryName(it, name) }, "$name was taken, among $taken")

    private fun createSong(text: String = generated.songText()) = Operation(name = "create a song\n${text.prependIndent("      ")}", newSong = { it == text }) {
        val name = use<CreateSongFromTextUseCase>()(text).fileName
        Answer {
            requireFree(name, expected.songs.keys)
            expected.copy(songs = expected.songs + (name to text))
        }
    }

    private suspend fun saveSong(): Operation? {
        val name = expected.songs.keys.randomOrNull(random) ?: return null
        val held = expected.songs.getValue(name)
        val text = generated.edited(held)
        val isStale = random.nextInt(4) == 0
        val opened = if (isStale) generated.edited(held) else held
        val content = SongContent(fileName = name, text = text)
        return if (random.nextBoolean()) {
            saveSong(content, opened)
        } else {
            Operation(
                name = "save $name in the editor${if (isStale) " changed meanwhile" else ""}",
                songs = mapOf(name to { it == text }),
                newSong = { isStale && it == held },
            ) {
                val copyName = use<SaveEditedSongUseCase>()(content = content, startingTextHash = songTextHash(opened))
                Answer {
                    assertEquals(isStale, copyName != null, "Whether the other version of $name was kept")
                    copyName?.let { requireFree(it, expected.songs.keys) }
                    expected.copy(songs = expected.songs + (name to text) + listOfNotNull(copyName?.let { it to held }))
                }
            }
        }
    }

    private fun saveSong(content: SongContent, opened: String): Operation {
        val name = content.fileName
        val isStale = opened != expected.songs[name]
        return Operation(name = "save $name${if (isStale) " changed meanwhile" else ""}", songs = mapOf(name to { it == content.text })) {
            assertEquals(!isStale, use<SaveSongContentUseCase>()(content = content, expectedText = opened), "Whether $name was saved")
            Answer { if (isStale) expected else expected.copy(songs = expected.songs + (name to content.text)) }
        }
    }

    private suspend fun editSongs(): Operation? {
        val names = expected.songs.keys.filter { random.nextBoolean() }.ifEmpty { return null }
        val edited = names.associateWith { generated.edited(expected.songs.getValue(it)) }
        val before = expected
        val editedByText = edited.entries.associate { (name, text) -> expected.songs.getValue(name) to text }
        return Operation(name = "edit $names together", songs = edited.mapValues { (name, _) -> { it == editedByText[before.songs[name]] } }) {
            val result = use<EditSongsUseCase>()(names) { editedByText.getValue(it) }
            Answer(isWhole = result.failedFileNames.isEmpty()) {
                expected.copy(songs = expected.songs + names.associateWith { editedByText.getValue(expected.songs.getValue(it)) })
            }
        }
    }

    private suspend fun duplicateSong(): Operation? {
        val name = expected.songs.keys.randomOrNull(random) ?: return null
        val text = expected.songs.getValue(name)
        val title = generated.title()
        fun isCopy(copy: String) = copy.lines().filterNot { it.startsWith("{title") } == text.lines().filterNot { it.startsWith("{title") } && "{title: $title}" in copy
        return Operation(name = "duplicate $name as $title", newSong = ::isCopy) {
            val copy = answered(use<DuplicateSongUseCase>()(name, mapOf(Field.TITLE to title))) { "$name was not duplicated" }.fileName
            Answer { actual ->
                requireFree(copy, expected.songs.keys)
                val copied = actual.songs[copy].orEmpty()
                assertTrue(isCopy(copied), "The copy of $name is\n$copied")
                expected.copy(songs = expected.songs + (copy to copied))
            }
        }
    }

    private suspend fun renameSong(): Operation? {
        val song = use<SongRepository>().songs.first().data.orEmpty().sortedBy { it.fileName }.filter { it.canUpdateFileName }.randomOrNull(random) ?: return null
        return renameSong(song)
    }

    private fun renameSong(song: Song): Operation {
        val name = song.fileName
        val text = expected.songs.getValue(name)
        return Operation(
            name = "rename $name",
            songs = mapOf(name to { it == null }),
            newSong = { it == text },
            song = name,
            doesChangeIdentities = true,
            canThrowHalfway = true,
        ) {
            val rename = answered(use<RenameSongFileUseCase>()(song)) { "$name was not renamed" }
            val renamed = rename.fileName
            Answer(isWhole = rename.haveReferencesFollowed) {
                requireFree(renamed, expected.songs.keys - name)
                songIds.remove(name)?.let { songIds[renamed] = it }
                forgetWhoIsWho(name = name, renamed = renamed)
                expected.copy(
                    songs = expected.songs - name + (renamed to text),
                    setlists = expected.setlists.mapValues { (_, setlist) ->
                        setlist.copy(entries = setlist.entries.map { if (LibraryFiles.isSameLibraryName(it.songFileName, name)) it.copy(songFileName = renamed) else it })
                            .withoutRepeats { it.songFileName }
                    },
                    overrides = expected.overrides.withoutSong(name, movedTo = renamed),
                )
            }
        }
    }

    /** What stays for [movedTo] is what the song was played by, over anything a deletion cut short left for that name. */
    private fun Map<String, SongOverrides>.withoutSong(name: String, movedTo: String? = null): Map<String, SongOverrides> {
        val moved = this[name]?.takeIf { movedTo != null } ?: return this - name
        val left = this[movedTo!!] ?: SongOverrides()
        val overrides = SongOverrides(
            transposition = moved.transposition ?: left.transposition,
            tempo = moved.tempo ?: left.tempo,
            capo = moved.capo ?: left.capo,
        )
        return this - name + (movedTo to overrides)
    }

    private suspend fun deleteSong(): Operation? = expected.songs.keys.randomOrNull(random)?.let { deleteSong(it) }

    private fun deleteSong(name: String): Operation {
        val before = expected
        return Operation(name = "delete $name", songs = mapOf(name to { it == null }), song = name, deletedSong = name) {
            val deletion = use<DeleteSongUseCase>()(name) { listOf(EditorDraft(fileName = name, text = "Typed in $name")) }
            deletions += songDeletion(answered(deletion.deleted) { "Nothing brings $name back" }, before, name)
            Answer(isWhole = deletion.haveReferencesBeenRemoved) {
                expected.copy(
                    songs = expected.songs - name,
                    setlists = expected.setlists.mapValues { (_, setlist) ->
                        setlist.withoutSong(name)
                    },
                    overrides = expected.overrides.withoutSong(name),
                )
            }
        }
    }

    private suspend fun deleteSetlist(): Operation? {
        return deleteSetlist(expected.setlists.keys.randomOrNull(random) ?: return null)
    }

    private fun deleteSetlist(name: String): Operation {
        val before = expected
        return Operation(name = "delete $name", setlists = mapOf(name to { it == null }), deletedSetlist = name) {
            deletions += setlistDeletion(answered(use<DeleteSetlistUseCase>()(name)) { "Nothing brings $name back" }, before, name)
            Answer { expected.copy(setlists = expected.setlists - name) }
        }
    }

    private suspend fun forget(): Operation? {
        if (deletions.isEmpty() || random.nextBoolean()) return null
        val forgotten = if (random.nextInt(4) == 0) deletions.toList() else listOf(deletions.random(random))
        return Operation(name = "forget ${forgotten.map { it.handle.title }}", doesChangeIdentities = true, canThrowHalfway = true) {
            use<ForgetDeletedUseCase>()(id = if (forgotten.size == deletions.size) null else forgotten.single().handle.id)
            deletions.removeAll(forgotten)
            Answer { expected }
        }
    }

    private suspend fun restore(): Operation? = when (val deletion = deletions.randomOrNull(random)) {
        null -> null
        is SongDeletion -> restoreSong(deletion)
        is SetlistDeletion -> restoreSetlist(deletion)
    }

    /** The deletion as the app holds it now, or as it was handed out where no list shows it. */
    private fun latest(deletion: Deletion) = device.recentlyDeleted.entries.value.orEmpty().firstOrNull { it.id == deletion.handle.id } ?: deletion.handle

    private fun restoreSong(deletion: SongDeletion): Operation {
        val record = latest(deletion) as RecentlyDeleted.Song
        val name = record.song.fileName
        fun isGain(before: Setlist, now: Setlist?) = now != null && now.entries.size == before.entries.size + 1 &&
            now.entries.any { gained -> now.without { it === gained } == before }
        return Operation(
            name = "bring back $name",
            newSong = { it == deletion.text },
            setlists = expected.setlists.mapValues { (_, before) -> { now -> isGain(before, now) } },
            song = name,
            doesChangeIdentities = true,
            canThrowHalfway = true,
        ) {
            val unsaved = mutableListOf<EditorDraft>()
            val isWhole = use<RestoreSongUseCase>()(record) { unsaved += it }
            val entries = device.recentlyDeleted.entries.value.orEmpty().associateBy { it.id }
            // Said to be whole or not, the song is there: only its places and settings may be missing.
            Answer(isWhole = isWhole) { actual ->
                val restored = (actual.songs - expected.songs.keys).keys.singleOrNull() ?: name
                assertEquals(deletion.text, actual.songs[restored], "What came back as $restored")
                assertEquals(record.song.unsavedTexts.single().copy(fileName = restored), unsaved.singleOrNull(), "What was typed in $restored and never saved")
                requireFree(restored, expected.songs.keys - setOfNotNull(name.takeIf { expected.songs[it] == deletion.text }))
                deletion.songId?.let { id -> songIds.entries.removeAll { it.value == id }.also { songIds[restored] = id } }
                val places = deletion.places
                val emptySetlists = expected.setlists.filterValues { it.entries.isEmpty() }.keys.mapNotNull { setlistIds[it] }
                reordered += (places?.filterValues { it.size == 1 }?.keys ?: setlistIds.values) - emptySetlists.toSet()
                expected.setlists.forEach { (setlistName, before) ->
                    val now = checkNotNull(actual.setlists[setlistName]) { "$setlistName is gone" }
                    val place = places?.get(setlistIds.getValue(setlistName))
                    // Deleted since with none of the songs it had then, its own setlist takes no song, and one that has its
                    // name now may.
                    val isPassedOver = deletions.any { other ->
                        val record = entries[other.handle.id]
                        other is SetlistDeletion && other.setlistId in places.orEmpty() && record is RecentlyDeleted.Setlist &&
                            LibraryFiles.isSameLibraryName(record.setlist.fileName, setlistName) &&
                            record.setlist.entries.none { LibraryFiles.isSameLibraryName(it.songFileName, restored) }
                    }
                    checkPlace(setlistName, before, now, place, restored, isKnown = places != null && !(place == null && isPassedOver), isWhole = isWhole)
                }
                deletions.filterIsInstance<SetlistDeletion>().forEach { deleted ->
                    val now = (entries[deleted.handle.id] as RecentlyDeleted.Setlist?)?.setlist?.copy(size = 0)
                    // One with no record is in no list, so whether it took the song is seen only once it is back, as it is
                    // where nobody knows what the song was in.
                    // So is one that names another song by the name this one was deleted under, which now has a name of its own.
                    val isNamesake = restored != name && deleted.entries.orEmpty().any { it.songId != deletion.songId && LibraryFiles.isSameLibraryName(it.entry.songFileName, name) }
                    if (now == null || places == null || isNamesake) {
                        deleted.entries = null
                        return@forEach
                    }
                    val known = deleted.entries ?: return@forEach
                    val gained = now.entries.singleOrNull { it.songFileName == restored && known.none { was -> was.songId != null && was.songId == deletion.songId } }
                    fun wasEntry(entry: Setlist.Entry) = known.firstOrNull { it.entry == entry } ?: known.singleOrNull { it.entry.sameSettingsAs(entry) }
                    if (gained != null) deleted.entries = now.entries.map { NamedEntry(it, if (it == gained) deletion.songId else wasEntry(it)?.songId) }
                }
                deletions -= deletion
                letGo += deletion
                // Songs moved between the two deletions leave each with an order of its own, and no place that is right by both.
                deletions.filterIsInstance<SongDeletion>().forEach { other ->
                    val areMoved = other.places.orEmpty().any { (id, entries) -> places?.get(id)?.let { isOrderedAs(it, entries) } == false }
                    // One that takes the name another waits under is told from that one in its place no longer.
                    val isNamesake = restored != name && other.places.orEmpty().values.any { place ->
                        place.any { it.songId != deletion.songId && LibraryFiles.isSameLibraryName(it.entry.songFileName, restored) }
                    }
                    if (areMoved || isNamesake) other.places = null
                    other.gained += places?.keys ?: setlistIds.values
                }
                // One that was gone when another was deleted is known again by the name it came back under.
                fun List<NamedEntry>.withTheSong() = map {
                    if (it.songId == null && LibraryFiles.isSameLibraryName(it.entry.songFileName, restored)) it.copy(songId = songIds[restored]) else it
                }
                deletions.forEach { other ->
                    if (other is SongDeletion) other.places = other.places?.mapValues { it.value.withTheSong() }
                    if (other is SetlistDeletion) other.entries = other.entries?.withTheSong()
                }
                val held = expected.overrides[restored] ?: SongOverrides()
                val overrides = SongOverrides(
                    transposition = held.transposition ?: deletion.overrides.transposition,
                    tempo = held.tempo ?: deletion.overrides.tempo,
                    capo = held.capo ?: deletion.overrides.capo,
                )
                LibraryContents(
                    songs = expected.songs + (restored to deletion.text),
                    setlists = actual.setlists,
                    styles = expected.styles,
                    overrides = if (overrides == SongOverrides()) expected.overrides else expected.overrides + (restored to overrides),
                )
            }
        }
    }

    /** A song the library never had stands in the order by its name. */
    private fun idOf(was: NamedEntry): Any = was.songId ?: LibraryFiles.identityKey(was.entry.songFileName)

    private fun isOrderedAs(first: List<NamedEntry>, second: List<NamedEntry>): Boolean {
        val (one, other) = listOf(first, second).map { entries -> entries.map(::idOf) }
        return one.filter { it in other } == other.filter { it in one }
    }

    private fun Setlist.Entry.sameSettingsAs(other: Setlist.Entry) =
        copy(songFileName = "", breaks = emptyList()) == other.copy(songFileName = "", breaks = emptyList())

    /** The setlist once the song [name] is out of it, the breaks before it left where they stood: before the next song, or at the end. */
    private fun Setlist.withoutSong(name: String) = without { LibraryFiles.isSameLibraryName(it.songFileName, name) }

    private fun Setlist.without(isOut: (Setlist.Entry) -> Boolean): Setlist {
        var left = emptyList<Setlist.Break>()
        val kept = entries.mapNotNull { entry ->
            val breaks = left + entry.breaks
            val isKept = !isOut(entry)
            left = if (isKept) emptyList() else breaks
            if (isKept) entry.copy(breaks = breaks) else null
        }
        return copy(entries = kept, closingBreaks = left + closingBreaks)
    }

    /** The setlist with the first entry of each [key] alone, which is what two names of one song come to. */
    private fun Setlist.withoutRepeats(key: (Setlist.Entry) -> String): Setlist {
        val seen = mutableSetOf<String>()
        return without { !seen.add(key(it)) }
    }

    private val Setlist.breaks get() = entries.flatMap { it.breaks } + closingBreaks

    /** Fails where a setlist that held the song did not get it back where it stood, or one that never did got it. */
    private fun checkPlace(setlistName: String, before: Setlist, now: Setlist, place: List<NamedEntry>?, restored: String, isKnown: Boolean, isWhole: Boolean) {
        fun Setlist.Entry.isTheSong() = LibraryFiles.isSameLibraryName(songFileName, restored)
        assertEquals(before.withoutSong(restored), now.withoutSong(restored), "$setlistName beside the song brought back")
        if (before.entries.any { it.isTheSong() }) return assertEquals(before, now, "$setlistName, which held the song already")
        val gained = now.entries.firstOrNull { it.isTheSong() }
        if (!isKnown) return
        if (place == null) {
            // An import may have brought back the very setlist that also waits to be restored: the two are one to the song.
            fun isIt(setlist: Setlist, isKept: Boolean) = if (isKept) setlist.copy(size = 0) == now else setlist.copy(size = 0, entries = now.entries) == now
            val isWaitingToo = deletions.any { it is SetlistDeletion && isIt((latest(it) as RecentlyDeleted.Setlist).setlist, it.handle.isKept) }
            return assertTrue(gained == null || isWaitingToo, "$setlistName never held the song brought back, and has $gained")
        }
        val song = place.first { was -> place.none { it !== was && it.songId == was.songId && was.songId != null } && was.songId != null && songIds[restored] == was.songId }
        fun idOf(entry: Setlist.Entry) = idOf(NamedEntry(entry, songIdOf(entry.songFileName)))
        val songId: Any? = song.songId
        val stillThere = place.filter { was -> was !== song && before.entries.any { idOf(it) == idOf(was) } }
        if (gained == null) {
            assertTrue(!isWhole, "$setlistName lacks the song brought back, and nothing said so")
            // Another setlist by now, it has none of the songs this one stood among; one that stood alone has nothing to tell it by.
            val stoodAlone = place.all { LibraryFiles.isSameLibraryName(it.entry.songFileName, song.entry.songFileName) }
            assertTrue(!stoodAlone && before.entries.isNotEmpty() && stillThere.isEmpty(), "$setlistName lacks the song brought back beside ${stillThere.map { it.entry.songFileName }}")
            return
        }
        assertTrue(gained.sameSettingsAs(song.entry), "$setlistName plays the song brought back as $gained, not as ${song.entry}")
        // An entry may name a song that is gone by a name it had since, or one the library lacked then and has by now, and
        // then who stands where is not known.
        if (place.any { it !== song && (if (it.songId == null) songIdOf(it.entry.songFileName) != null else it.songId !in songIds.values) }) return
        // Where its neighbors still stand in the order they stood in, it stands between them as it did.
        val order = now.entries.map { idOf(it) }.filter { id -> id == songId || stillThere.any { idOf(it) == id } }
        val was = place.map { idOf(it) }.filter { it in order }
        if (order - songId == was - songId && setlistIds[setlistName] !in reordered) assertEquals(was, order, "Where the song brought back stands in $setlistName")
    }

    private fun Setlist.withoutSongs() = copy(fileName = "", entries = emptyList(), closingBreaks = breaks)

    private fun restoreSetlist(deletion: SetlistDeletion): Operation {
        val record = latest(deletion) as RecentlyDeleted.Setlist
        val title = record.setlist.fileName
        fun isIt(setlist: Setlist) = setlist.withoutSongs() == deletion.setlist.withoutSongs()
        return Operation(name = "bring back $title", newSetlist = ::isIt, doesChangeIdentities = true, canThrowHalfway = true) {
            use<RestoreSetlistUseCase>()(record)
            Answer { actual ->
                val restored = (actual.setlists - expected.setlists.keys).keys.singleOrNull() ?: title
                val now = checkNotNull(actual.setlists[restored]) { "$title did not come back" }
                if (restored in expected.setlists) assertEquals(expected.setlists[restored], now) else requireFree(restored, expected.setlists.keys)
                assertTrue(isIt(now), "$title was ${deletion.setlist} and came back as $now")
                deletion.entries?.let { entries ->
                    assertEquals(entries.size, now.entries.size, "The songs of $title that came back: ${now.entries}, of $entries")
                    entries.zip(now.entries).forEach { (was, entry) ->
                        assertTrue(entry.sameSettingsAs(was.entry), "$title plays $entry, not ${was.entry}")
                        val name = songIds.entries.firstOrNull { it.value == was.songId }?.key
                        if (name != null) assertTrue(LibraryFiles.isSameLibraryName(name, entry.songFileName), "$title names $entry for the song now called $name")
                    }
                }
                deletion.setlistId?.let { id -> setlistIds.entries.removeAll { it.value == id }.also { setlistIds[restored] = id } }
                deletions -= deletion
                letGo += deletion
                expected.copy(setlists = expected.setlists + (restored to now))
            }
        }
    }

    /** Whatever is deleted in one go and brought back in any order is the library it was. */
    private suspend fun deleteAndRestoreEverything() {
        val before = expected
        val earlier = deletions.toSet()
        repeat(1 + random.nextInt(4)) {
            delay(2)
            (if (random.nextInt(3) == 0) deleteSetlist() else deleteSong())?.let { perform(it, fault = null) }
        }
        (deletions - earlier).shuffled(random).forEach { deletion ->
            delay(2)
            perform(if (deletion is SongDeletion) restoreSong(deletion) else restoreSetlist(deletion as SetlistDeletion), fault = null)
        }
        assertContents(before.withFoldedEntries(), expected.withFoldedEntries())
    }

    /** Songs of one setlist, some of them namesakes, deleted and brought back while others take their names and their places. */
    private suspend fun deleteAndRestoreInOneSetlist() {
        val setlist = expected.setlists.keys.randomOrNull(random) ?: return
        suspend fun play(songs: Collection<String>) = perform(updateSetlist(setlist, expected.setlists.getValue(setlist).copy(entries = songs.distinct().map(generated::entry))), fault = null)
        val title = generated.title()
        repeat(1 + random.nextInt(2)) { perform(createSong(generated.songText(title = title, artist = "Ann")), fault = null) }
        play(expected.songs.keys.shuffled(random).take(random.nextInt(2)) + songIds.entries.sortedBy { it.value }.takeLast(1 + random.nextInt(2)).map { it.key }.shuffled(random))
        val earlier = deletions.toSet()
        expected.setlists.getValue(setlist).entries.map { it.songFileName }.distinct().shuffled(random).drop(random.nextInt(2)).forEach { name ->
            delay(2)
            perform(deleteSong(name), fault = null)
        }
        if (random.nextBoolean()) perform(createSong(generated.songText(title = title, artist = "Ann")), fault = null)
        if (random.nextBoolean()) expected.songs.keys.randomOrNull(random)?.let { play(listOf(it)) }
        (deletions - earlier).shuffled(random).filterIsInstance<SongDeletion>().forEach { deletion ->
            delay(2)
            perform(restoreSong(deletion), fault = null)
        }
    }

    /** A song renamed to the name of one deleted from a setlist that played both, which may wait to be restored itself. */
    private suspend fun takeTheNameOfADeletedSong() {
        val setlist = expected.setlists.keys.randomOrNull(random) ?: return
        val title = generated.title()
        fun newest() = songIds.maxBy { it.value }.key
        perform(createSong(generated.songText(title = title, artist = "Ann")), fault = null)
        val deleted = newest()
        perform(createSong(generated.songText(title = "Another", artist = "Ann")), fault = null)
        val renamed = newest()
        val songs = (listOf(deleted, renamed) + expected.songs.keys.shuffled(random).take(random.nextInt(2))).distinct().shuffled(random)
        perform(updateSetlist(setlist, expected.setlists.getValue(setlist).copy(entries = songs.map(generated::entry))), fault = null)
        val text = expected.songs.getValue(renamed)
        perform(saveSong(SongContent(fileName = renamed, text = text.replace("{title: Another}", "{title: $title}")), opened = text), fault = null)
        val earlier = deletions.toSet()
        val deletesSetlist = random.nextBoolean()
        if (deletesSetlist) perform(deleteSetlist(setlist), fault = null)
        delay(2)
        perform(deleteSong(deleted), fault = null)
        use<SongRepository>().songs.first().data.orEmpty().single { it.fileName == renamed }.let { if (it.canUpdateFileName) perform(renameSong(it), fault = null) }
        (deletions - earlier).shuffled(random).forEach { deletion ->
            delay(2)
            perform(if (deletion is SongDeletion) restoreSong(deletion) else restoreSetlist(deletion as SetlistDeletion), fault = null)
        }
    }

    /**
     * One spelling for every entry, since a song comes back into a setlist under the name of its file, and one order for a
     * setlist that is [reordered], whose breaks are then compared by themselves.
     */
    private fun LibraryContents.withFoldedEntries() = copy(
        setlists = setlists.mapValues { (name, setlist) ->
            val entries = setlist.entries.map { it.copy(songFileName = LibraryFiles.identityKey(it.songFileName)) }
            if (setlistIds[name] in reordered) {
                setlist.copy(entries = entries.map { it.copy(breaks = emptyList()) }.sortedBy { it.songFileName }, closingBreaks = setlist.breaks)
            } else {
                setlist.copy(entries = entries)
            }
        },
    )

    private suspend fun createSetlist(): Operation {
        val entries = expected.songs.keys.shuffled(random).take(random.nextInt(4)).map(generated::entry)
        val setlist = generated.setlist(emptyList()).copy(isArchived = false, entries = entries)
        return Operation(name = "create the setlist ${setlist.title}", newSetlist = { it.copy(fileName = "") == setlist }) {
            val name = use<CreateSetlistUseCase>()(
                title = setlist.title,
                description = setlist.description,
                date = setlist.date,
                isCountdownShown = setlist.isCountdownShown,
                entries = setlist.entries,
                closingBreaks = setlist.closingBreaks,
            ).fileName
            Answer {
                requireFree(name, expected.setlists.keys + UNTOUCHED.keys)
                expected.copy(setlists = expected.setlists + (name to setlist.copy(fileName = name)))
            }
        }
    }

    private suspend fun editSetlist(): Operation? {
        val name = expected.setlists.keys.randomOrNull(random) ?: return null
        val setlist = expected.setlists.getValue(name)
        val form = generated.setlist(emptyList()).let { if (random.nextInt(3) == 0) it.copy(title = setlist.title) else it }
        val edited = setlist.copy(title = form.title, description = form.description, date = form.date, isCountdownShown = form.isCountdownShown)
        return Operation(
            name = "edit $name into ${edited.title}",
            setlists = mapOf(name to { it == null || it == edited }),
            newSetlist = { it.copy(fileName = name) == edited },
            doesChangeIdentities = true,
            canThrowHalfway = true,
        ) {
            val renamed = answered(use<EditSetlistUseCase>()(name, edited.title, edited.description, edited.date, edited.isCountdownShown)) { "$name was not edited" }.fileName
            Answer {
                requireFree(renamed, expected.setlists.keys - name + UNTOUCHED.keys)
                setlistIds.remove(name)?.let { setlistIds[renamed] = it }
                expected.copy(setlists = expected.setlists - name + (renamed to edited.copy(fileName = renamed)))
            }
        }
    }

    private suspend fun updateSetlist(): Operation? {
        val name = expected.setlists.keys.randomOrNull(random) ?: return null
        val added = expected.songs.keys.shuffled(random).take(random.nextInt(4)).map(generated::entry)
        val setlist = expected.setlists.getValue(name)
        val updated = when (random.nextInt(5)) {
            0 -> setlist.copy(entries = setlist.entries.shuffled(random))
            2 -> setlist.copy(closingBreaks = generated.breaks())
            1 -> setlist.copy(entries = setlist.entries.drop(1), isArchived = !setlist.isArchived)
            else -> setlist.copy(entries = (setlist.entries + added).distinctBy { LibraryFiles.identityKey(it.songFileName) })
        }
        return updateSetlist(name, updated)
    }

    private fun updateSetlist(name: String, updated: Setlist) = Operation(name = "change the songs of $name to ${updated.entries}", setlists = mapOf(name to { it == updated })) {
        assertEquals(updated, use<UpdateSetlistUseCase>()(name) { updated.copy(size = it.size) }?.copy(size = 0), "What was written to $name")
        Answer {
            reordered -= setlistIds.getValue(name)
            deletions.forEach { if (it is SongDeletion && setlistIds[name] in it.gained) it.places = null }
            expected.copy(setlists = expected.setlists + (name to updated))
        }
    }

    private suspend fun changeOverrides(): Operation? {
        val name = expected.songs.keys.randomOrNull(random) ?: return null
        val overrides = generated.overrides()
        return Operation(name = "play $name by $overrides") {
            use<UpdateUserPreferencesUseCase>()(update = { preferences ->
                preferences.copy(
                    transpositions = preferences.transpositions - name + listOfNotNull(overrides.transposition?.let { name to it }),
                    tempos = preferences.tempos - name + listOfNotNull(overrides.tempo?.let { name to it }),
                    capos = preferences.capos - name + listOfNotNull(overrides.capo?.let { name to it }),
                )
            })
            Answer { expected.copy(overrides = if (overrides == SongOverrides()) expected.overrides - name else expected.overrides + (name to overrides)) }
        }
    }

    private suspend fun changeStyle(): Operation {
        val text = generated.styleText()
        val name = expected.styles.keys.randomOrNull(random)
        if (name == null || random.nextInt(3) == 0) {
            return Operation(name = "save a style", newStyle = { it == text }) {
                val created = use<StyleRepository>().createStyle(text).fileName
                Answer {
                    requireFree(created, expected.styles.keys)
                    expected.copy(styles = expected.styles + (created to text))
                }
            }
        }
        if (random.nextBoolean()) {
            return Operation(name = "delete the style $name", styles = mapOf(name to { it == null })) {
                use<DeleteStyleUseCase>()(name)
                Answer { expected.copy(styles = expected.styles - name) }
            }
        }
        val held = expected.styles.getValue(name)
        val newName = generated.styleName()
        val renamedText = held.replace(Regex("label=\"[^\"]*\""), "label=\"$newName\"")
        return Operation(
            name = "rename the style $name to $newName",
            styles = mapOf(name to { it == null || it == renamedText }),
            newStyle = { it == renamedText },
            canThrowHalfway = true,
        ) {
            val renamed = answered(use<RenameStyleUseCase>()(name, newName)) { "$name was not renamed" }.fileName
            Answer {
                requireFree(renamed, expected.styles.keys - name)
                expected.copy(styles = expected.styles - name + (renamed to renamedText))
            }
        }
    }

    // The import.

    /** Where a song that arrived under [name] in the archive picked as [origin] is, null where the review left it out. */
    private data class Arrival(val origin: Int?, val name: String)

    private var backup: PickedFile? = null

    private suspend fun import(): Operation {
        val earlier = backup
        val picked = when {
            earlier == null || random.nextInt(6) == 0 -> listOf(backUp().also { backup = it })
            random.nextInt(3) == 0 -> listOf(earlier)
            else -> generated.picked(libraryTexts = expected.songs.values, libraryNames = expected.songs.keys, libraryStyles = expected.styles)
        }
        return import(picked, isChoosing = true)
    }

    /** The library as its backup holds it, which is every file of it, unchanged. */
    private suspend fun backUp(): PickedFile {
        val files = ZipInputStream(device.exportLibrary().inputStream()).use { zip -> generateSequence { zip.nextEntry }.associate { it.name to zip.readBytes() } }
        val songs = files.filterKeys(LibraryFiles::isSongFileName).entries.associate { (name, bytes) -> name.substringAfterLast('/') to bytes.decodeToString() }
        assertEquals(expected.songs.toSortedMap(), songs.toSortedMap(), "The songs of a backup")
        return PickedFile(name = "backup.zip", entries = files, isArchive = true)
    }

    private fun import(picked: List<PickedFile>, isChoosing: Boolean): Operation {
        val files = picked.flatMapIndexed { index, file ->
            file.entries.map { (name, bytes) -> Arrival(index.takeIf { file.isArchive }, name.substringAfterLast('/')) to bytes }
        }.toMap()
        val songs = files.filterKeys { LibraryFiles.isSongFileName(it.name) }.mapValues { it.value.decodeToString() }
        val setlists = files.filterKeys { LibraryFiles.isSetlistFileName(it.name) }
            .mapValues { it.value.decodeToString() }
            .filterValues { it !in UNTOUCHED.values }
            .mapValues { SetlistDocumentFormat.decode(it.value).toModel(fileName = "", size = 0, undatedDay = NO_DAY) }
        val versions = songs.values.map(::versionOf)
        val isReplacing = random.nextBoolean()
        val leavesOut = isChoosing && random.nextBoolean()
        val tags = if (isChoosing && random.nextInt(4) == 0) listOf("Sent") else emptyList()
        val choice = random.nextInt()
        fun isSent(setlist: Setlist) = setlists.values.any { it.isTheSameButItsSongsAs(setlist) }
        return Operation(
            name = "import ${picked.map { it.name }}: ${songs.map { (arrival, text) -> "${arrival.name} (${versionOf(text)})" }}, " +
                setlists.map { (arrival, setlist) -> "${arrival.name} (${setlist.title}: ${setlist.entries.map { it.songFileName }})" } +
                (if (isReplacing) ", replacing" else "") + if (leavesOut) ", leaving some out" else "",
            songs = if (isReplacing) expected.songs.mapValues { { now -> versionOf(now) in versions } } else emptyMap(),
            newSong = { versionOf(it) in versions },
            setlists = if (isReplacing) expected.setlists.mapValues { { now -> now != null && isSent(now) } } else emptyMap(),
            newSetlist = ::isSent,
            styles = if (isReplacing) expected.styles.mapValues { { now -> files.values.any { it.decodeToString() == now } } } else emptyMap(),
            newStyle = { style -> files.values.any { it.decodeToString() == style } },
        ) {
            val received = picked.map { if (it.isArchive) device.staged(it.name, it.zipped()) else ImportedFile(name = it.name, bytes = it.entries.values.single()) }
            val pictures = device.storage.listNames(StorageDirectory.FILES).toSet()
            val plan = use<PrepareImportUseCase>()(received)
            assertContents(expected.copy(overrides = emptyMap()), device.contentsOnDisk().copy(overrides = emptyMap()))
            assertTrue((device.storage.listNames(StorageDirectory.FILES) - pictures).isEmpty(), "A picture was written before Import")
            val arrived = plan.songs.map { Arrival(it.origin, it.sourceFileName.orEmpty()) }
            assertEquals(songs.keys, arrived.toSet(), "The songs of the review, which leaves out ${plan.skippedFiles}")
            assertEquals(setlists.keys, plan.setlists.map { Arrival(it.origin, it.sourceFileName) }.toSet(), "The setlists of the review")
            val choices = choicesFor(plan, Random(choice), leavesOut = leavesOut, isReplacing = isReplacing, tags = tags)
            val result = use<ApplyImportUseCase>()(plan = plan, choices = choices, bookkeeping = ImportBookkeeping())
            use<DeleteImportStagingUseCase>()(received.mapNotNull { it.staged })
            Answer(isWhole = result.failure == null) { actual ->
                // A song given tags is not the one in the archive any more: imported again, it is asked about.
                imported(plan, choices, result, songs, setlists, actual).also { if (choices.leftOut.isEmpty() && tags.isEmpty()) checkIsKnown(picked) }
            }
        }
    }

    private fun Setlist.isTheSameButItsSongsAs(other: Setlist) =
        title == other.title && description == other.description && isArchived == other.isArchived && (date == NO_DAY || date == other.date)

    private fun choicesFor(plan: ImportPlan, random: Random, leavesOut: Boolean, isReplacing: Boolean, tags: List<String>): ImportChoices {
        // What the library holds already is no question of the review's.
        fun keys(kind: ImportEntryKey.Kind, statuses: List<ImportPlan.Status>) =
            statuses.indices.filter { statuses[it] != ImportPlan.Status.IDENTICAL }.map { ImportEntryKey(kind, it) }
        val keys = keys(ImportEntryKey.Kind.SONG, plan.songs.map { it.status }) + keys(ImportEntryKey.Kind.SETLIST, plan.setlists.map { it.status }) +
            keys(ImportEntryKey.Kind.STYLE, plan.styles.map { it.status })
        return ImportChoices(
            leftOut = if (leavesOut) keys.filterTo(mutableSetOf()) { random.nextInt(4) == 0 } else emptySet(),
            conflictResolution = if (isReplacing) ImportConflictResolution.REPLACE else ImportConflictResolution.KEEP_BOTH,
            tags = tags,
        )
    }

    /** What the library holds once the review of [plan] was answered by [choices]: the import's word is taken for the names alone. */
    private fun imported(
        plan: ImportPlan,
        choices: ImportChoices,
        result: ImportResult,
        sentSongs: Map<Arrival, String>,
        sentSetlists: Map<Arrival, Setlist>,
        actual: LibraryContents,
    ): LibraryContents {
        val isReplacing = choices.conflictResolution == ImportConflictResolution.REPLACE
        val songs = expected.songs.toMutableMap()
        val written = result.importedSongFileNames.iterator()
        val landed = mutableMapOf<Arrival, String?>()
        val replaced = mutableSetOf<String>()
        val brought = plan.songs.filter { it.status == ImportPlan.Status.IDENTICAL && it.repeatedEntryIndex == null }.map { it.fileName }
        plan.songs.forEachIndexed { index, entry ->
            val arrival = Arrival(entry.origin, entry.sourceFileName.orEmpty())
            val version = versionOf(sentSongs.getValue(arrival))
            assertEquals(version, versionOf(entry.text), "The text ${entry.sourceFileName} is reviewed with")
            val repeated = entry.repeatedEntryIndex?.let { plan.songs[it] }
            when {
                entry.status == ImportPlan.Status.IDENTICAL && repeated == null -> {
                    assertEquals(version, versionOf(expected.songs[entry.fileName]), "What the library holds as ${entry.fileName}, which ${entry.sourceFileName} is said to be")
                    landed[arrival] = entry.fileName
                }

                repeated != null -> {
                    assertEquals(version, versionOf(repeated.text), "The song ${entry.sourceFileName} is said to repeat")
                    landed[arrival] = landed[Arrival(repeated.origin, repeated.sourceFileName.orEmpty())]
                }

                !choices.isChosen(ImportEntryKey(ImportEntryKey.Kind.SONG, index)) -> landed[arrival] = null

                else -> {
                    val name = written.next()
                    val asked = entry.replacesFileName ?: entry.fileName
                    if (entry.status == ImportPlan.Status.CONFLICTING && isReplacing) {
                        assertEquals(asked, name, "The file ${entry.sourceFileName} was to replace")
                        assertTrue(asked in expected.songs && asked !in brought && replaced.add(asked), "$asked was replaced, which nobody asked for")
                    } else {
                        requireFree(name, songs.keys)
                    }
                    val text = actual.songs[name].orEmpty()
                    fun String.untagged() = lines().filterNot { it == SENT_TAG }
                    assertEquals(entry.text.untagged(), text.untagged(), "What ${entry.sourceFileName} was written as")
                    assertEquals(if (choices.tags.isEmpty() && SENT_TAG !in entry.text) 0 else 1, text.lines().count { it == SENT_TAG }, "The tags of $name")
                    songs[name] = text
                    landed[arrival] = name
                }
            }
        }
        assertTrue(!written.hasNext(), "Songs were imported that nobody chose: ${result.importedSongFileNames}")
        return LibraryContents(
            songs = songs,
            setlists = importedSetlists(plan, choices, result, sentSongs, sentSetlists, landed, actual),
            styles = importedStyles(plan, choices, result, actual),
            overrides = expected.overrides,
        )
    }

    private fun importedSetlists(
        plan: ImportPlan,
        choices: ImportChoices,
        result: ImportResult,
        sentSongs: Map<Arrival, String>,
        sentSetlists: Map<Arrival, Setlist>,
        landed: Map<Arrival, String?>,
        actual: LibraryContents,
    ): Map<String, Setlist> {
        val chosen = plan.setlists.filterIndexed { index, _ -> choices.isChosen(ImportEntryKey(ImportEntryKey.Kind.SETLIST, index)) }
        fun isHeldAs(entry: ImportPlan.SetlistEntry, now: Setlist): Boolean {
            val sent = sentSetlists.getValue(Arrival(entry.origin, entry.sourceFileName))
            if (!sent.isTheSameButItsSongsAs(now)) return false
            // By what each entry plays, since that is what the setlist was sent for; a song left out is no matter.
            // Two entries whose songs are one in the library become one.
            fun landedAs(name: String) = landed[Arrival(entry.origin, name)]
            val isOneLeftOut = sent.entries.any { landed.containsKey(Arrival(entry.origin, it.songFileName)) && landedAs(it.songFileName) == null }
            val played = sent.withoutRepeats { LibraryFiles.identityKey(landedAs(it.songFileName) ?: it.songFileName) }.entries.filter { landedAs(it.songFileName) != null }
                .map { it.copy(songFileName = versionOf(sentSongs.getValue(Arrival(entry.origin, it.songFileName))).orEmpty()) }
            val plays = now.entries.map { it.copy(songFileName = versionOf(actual.songs[it.songFileName]).orEmpty()) }.iterator()
            // A song left out is still named, and the library's song of the name may be another one of the setlist's.
            return played.all { wanted -> plays.asSequence().any { if (isOneLeftOut) it.songFileName == wanted.songFileName else it == wanted } } && now.entries.size <= sent.entries.size
        }
        fun sentAs(entry: ImportPlan.SetlistEntry) = sentSetlists.getValue(Arrival(entry.origin, entry.sourceFileName))
        val leftOut = plan.setlists.filter { it.status != ImportPlan.Status.IDENTICAL } - chosen.toSet()
        plan.setlists.forEachIndexed { index, entry ->
            // One said to repeat another of the import is left out with it.
            if (entry.status == ImportPlan.Status.IDENTICAL && leftOut.any { sentAs(entry).isTheSameButItsSongsAs(sentAs(it)) && sentAs(entry).entries == sentAs(it).entries }) return@forEachIndexed
            if (choices.isChosen(ImportEntryKey(ImportEntryKey.Kind.SETLIST, index)) || entry.status == ImportPlan.Status.IDENTICAL) {
                val sent = sentSetlists[Arrival(entry.origin, entry.sourceFileName)]
                val held = actual.setlists.values
                assertTrue(
                    held.any { isHeldAs(entry, it) },
                    "The setlist ${entry.sourceFileName} did not arrive: $sent\namong ${held.joinToString("\n")}\nwith the songs at $landed",
                )
            }
        }
        val isReplacing = choices.conflictResolution == ImportConflictResolution.REPLACE
        val replaceable = chosen.filter { isReplacing && it.status == ImportPlan.Status.CONFLICTING }.map { it.replacesFileName ?: it.fileName }
        val written = result.importedSetlistFileNames
        assertEquals(written.distinct(), written, "The setlists written")
        written.forEach { name ->
            if (name in expected.setlists) {
                assertTrue(name in replaceable, "$name was replaced, which nobody asked for")
                // Whether the setlist that replaced it is the one a song was in, only the songs of the two can say.
                forgetPlacesIn(listOf(setlistIds[name]))
            } else {
                requireFree(name, expected.setlists.keys + UNTOUCHED.keys)
            }
            assertTrue(chosen.any { isHeldAs(it, actual.setlists.getValue(name)) }, "The setlist $name was sent by nobody: ${actual.setlists[name]}")
        }
        return expected.setlists + written.associateWith { actual.setlists.getValue(it) }
    }

    private fun importedStyles(plan: ImportPlan, choices: ImportChoices, result: ImportResult, actual: LibraryContents): Map<String, String> {
        val chosen = plan.styles.filterIndexed { index, _ -> choices.isChosen(ImportEntryKey(ImportEntryKey.Kind.STYLE, index)) }
        chosen.forEach { assertTrue(it.style.text in actual.styles.values, "The style ${it.sourceFileName} did not arrive") }
        val isReplacing = choices.conflictResolution == ImportConflictResolution.REPLACE
        result.importedStyleFileNames.forEach { name ->
            val isAskedFor = isReplacing && chosen.any { it.status == ImportPlan.Status.CONFLICTING && it.fileName == name }
            if (name in expected.styles) assertTrue(isAskedFor, "$name was replaced, which nobody asked for")
            assertTrue(chosen.any { it.style.text == actual.styles[name] }, "The style $name was sent by nobody")
        }
        return expected.styles + result.importedStyleFileNames.associateWith { actual.styles.getValue(it) }
    }

    /** Everything of an import that went in whole is known when it arrives again. */
    private suspend fun checkIsKnown(picked: List<PickedFile>) {
        val received = picked.map { if (it.isArchive) device.staged(it.name, it.zipped()) else ImportedFile(name = it.name, bytes = it.entries.values.single()) }
        val plan = use<PrepareImportUseCase>()(received)
        use<DeleteImportStagingUseCase>()(received.mapNotNull { it.staged })
        val versions = device.contentsOnDisk().songs.values.map(::versionOf)
        // A song the library holds twice may be taken for either, and a setlist naming it then for another one.
        val isEverySongItsOwn = versions.distinct().size == versions.size
        val unknown = plan.songs.filter { it.status != ImportPlan.Status.IDENTICAL }.map { it.sourceFileName } +
            plan.setlists.filter { it.status != ImportPlan.Status.IDENTICAL && isEverySongItsOwn }.map { it.sourceFileName } +
            plan.styles.filter { it.status != ImportPlan.Status.IDENTICAL }.map { it.sourceFileName }
        assertEquals(emptyList(), unknown, "Files just imported that a second import does not know")
    }

    /** With nothing left to bring back, the only files kept are the ones a song names. */
    private suspend fun finish() {
        trail += "forget every deletion, and restart"
        use<ForgetDeletedUseCase>()(id = null)
        deletions.clear()
        restart()
        check()
        val named = expected.songs.values.flatMapTo(mutableSetOf(), ::libraryFilesNamedBy)
        repeat(PRUNE_POLLS) {
            if (device.storage.listNames(StorageDirectory.FILES).toSet() == named && device.storage.listNames(StorageDirectory.DRAFT_IMAGES).isEmpty()) return
            delay(PRUNE_POLL)
        }
        fail("Kept for nothing: ${device.storage.listNames(StorageDirectory.FILES) - named}, and ${device.storage.listNames(StorageDirectory.DRAFT_IMAGES)}")
    }

    private companion object {
        const val SENT_TAG = "{tag: Sent}"
        const val MAX_WRITES_BEFORE_FAULT = 7
        const val PRUNE_POLLS = 1_000
        const val PRUNE_POLL = 5L
        val NO_DAY = LocalDate(1, 1, 1)
        val UNTOUCHED = mapOf(
            "broken.setlist.json" to "{\"title\": \"Broken\", ",
            "later.setlist.json" to "{\"version\": 9, \"title\": \"Later\", \"songs\": [{\"file\": \"my song.cho\"}]}",
        )
    }
}
