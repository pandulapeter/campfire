/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.edit.ChordProPrettifier
import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.repository.api.StyleRepository
import com.pandulapeter.campfire.data.source.local.api.RecentlyDeletedLocalSource
import com.pandulapeter.campfire.data.source.local.api.SetlistLocalSource
import com.pandulapeter.campfire.data.source.local.api.SongLocalSource
import com.pandulapeter.campfire.data.source.local.api.StyleLocalSource
import com.pandulapeter.campfire.data.source.local.api.UserPreferencesLocalSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.koin.mp.KoinPlatform
import java.io.File
import java.io.IOException

/**
 * The library of [scope]'s app as a random walk leaves it, held to what a user takes for granted wherever they press:
 * every file can be read and a song tidied up is still the same song, a song or setlist that is gone either waits among the recent
 * deletions or is there under another name, and what the screens are drawn from is what the files hold.
 */
internal class WalkedLibrary(private val scope: AppTestScope) {

    private var songs = emptyMap<String, String>()
    private var setlists = emptyMap<String, Setlist>()
    private val readTexts = mutableSetOf<String>()
    private var checkedFiles = emptyMap<String, Pair<Long, Long>>()
    private var checkedState = emptyList<Any?>()

    /**
     * What is wrong with the library as it is now, null where nothing is. The app writes off the main thread, so an answer
     * may only mean that it is not done yet. Reads nothing where neither a file nor the app's state changed since the last
     * answer of null.
     */
    fun problem(): String? {
        val files = files()
        val state = state()
        if (files == checkedFiles && state.size == checkedState.size && state.indices.all { state[it] === checkedState[it] }) return null
        val problem = try {
            // What a write moved meanwhile was read half before it and half after: a song being renamed has both its names among
            // the texts and one by the time the lists are compared, and would be missed under the old one at the next answer.
            runBlocking { findProblem { if (files() == files) null else "The library was being written as it was read." } }
        } catch (exception: IOException) {
            // Windows refuses to read a file while it is being replaced.
            "A file could not be read: $exception"
        }
        if (problem == null) {
            checkedFiles = files
            checkedState = state
        }
        return problem
    }

    private fun files() = listOf("library", "deleted", "preferences").flatMap { File(scope.dataDirectory, it).walk().filter(File::isFile) }
        .associate { it.path to (it.lastModified() to it.length()) }

    private fun state() = with(scope.viewModel) { listOf(libraryState.allSongs.value, libraryState.setlists.value, songTextStore.songTexts.value, userPreferences.value) }

    /** @param unsettled What is wrong with what was read by the time it all was, null where it can be relied on. */
    private suspend fun findProblem(unsettled: () -> String?): String? {
        val koin = KoinPlatform.getKoin()
        val texts = scope.songFileNames().associateWith { File(scope.songsFolder, it).readText() }
        val storedSetlists = koin.get<SetlistLocalSource>().loadSetlists().map { it.setlist }
        val setlistsNow = storedSetlists.associateBy { it.fileName }
        // After the files: a deletion writes its record before its file goes, so one that is gone has its record by now.
        val deletions = koin.get<RecentlyDeletedLocalSource>().loadRecords().readable
        val instrument = scope.viewModel.userPreferences.value?.instrument
        val problem = unreadable(texts, storedSetlists)
            ?: gone(texts, setlistsNow, deletions)
            // The app holds each as its player's instrument reads it.
            ?: difference("songs", koin.get<SongLocalSource>().loadSongs { }.map { (instrument?.let(it::readBy) ?: it).comparable() }, scope.viewModel.libraryState.allSongs.value.map { it.comparable() })
            ?: difference("setlists", storedSetlists.map { it.comparable() }, scope.viewModel.libraryState.setlists.value.map { it.comparable() })
            ?: difference("styles", koin.get<StyleLocalSource>().loadStyles(), koin.get<StyleRepository>().styles.first().data.orEmpty())
            ?: difference("texts of the open songs", texts.toList(), scope.viewModel.songTextStore.songTexts.value.filterKeys { it in texts }.toList(), isWhole = false)
            ?: difference("preferences", listOf(koin.get<UserPreferencesLocalSource>().loadUserPreferences()), listOfNotNull(scope.viewModel.userPreferences.value))
            ?: unsettled()
        // Only once nothing is wrong: this may have been read halfway through a write, where a file has neither of its names.
        if (problem == null) {
            songs = texts
            setlists = setlistsNow
        }
        return problem
    }

    private fun unreadable(texts: Map<String, String>, storedSetlists: List<Setlist>): String? {
        val setlistFiles = File(scope.library, "setlists").list().orEmpty().filter(LibraryFiles::isSetlistFileName)
        (setlistFiles - storedSetlists.mapTo(mutableSetOf()) { it.fileName }).firstOrNull()?.let { return "$it cannot be read." }
        texts.filterValues { it !in readTexts }.forEach { (name, text) ->
            if (ChordProParser.parse(ChordProPrettifier.prettify(text)).blocks != ChordProParser.parse(text).blocks) return "$name is another song once it is tidied up:\n$text"
            readTexts += text
        }
        return null
    }

    /** What is lost of the songs and setlists there were at the last answer of null. */
    private fun gone(songsNow: Map<String, String>, setlistsNow: Map<String, Setlist>, deletions: List<RecentlyDeleted>): String? {
        val deletedSongs = deletions.filterIsInstance<RecentlyDeleted.Song>().map { it.song.fileName to it.song.text }
        val newTexts = (songsNow - songs.keys).values
        (songs - songsNow.keys).forEach { (name, text) ->
            if (name to text !in deletedSongs && text !in newTexts) return "$name is gone, and nothing brings it back. It held:\n$text"
        }
        val deletedSetlists = deletions.filterIsInstance<RecentlyDeleted.Setlist>().map { it.setlist.fileName }
        val newEntries = (setlistsNow - setlists.keys).values.map { it.entries }
        (setlists - setlistsNow.keys).forEach { (name, setlist) ->
            if (name !in deletedSetlists && setlist.entries !in newEntries) return "$name is gone, and nothing brings it back. It was $setlist"
        }
        return null
    }

    /** What the app holds of [what] that is not [stored], and, where it is to hold [isWhole] of it, what it lacks. */
    private fun <T> difference(what: String, stored: List<T>, held: List<T>, isWhole: Boolean = true): String? {
        val unknown = held - stored.toSet()
        val missing = if (isWhole) stored - held.toSet() else emptyList()
        return if (unknown.isEmpty() && missing.isEmpty() && (!isWhole || held.size == stored.size)) null else "The $what the app holds are not those stored. It holds $unknown and lacks $missing."
    }

    /** Without what is no part of the file: when it was written, and what is read out of it only once somebody asks. */
    private fun Song.comparable() = copy(lastModified = 0, instrumentReadings = emptyMap())

    /** The app names a setlist's songs as the library spells them. */
    private fun Setlist.comparable() = copy(entries = entries.map { it.copy(songFileName = LibraryFiles.identityKey(it.songFileName)) })
}
