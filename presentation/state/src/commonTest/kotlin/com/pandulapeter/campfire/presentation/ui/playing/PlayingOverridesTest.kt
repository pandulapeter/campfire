/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.playing

import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.model.follow.FollowedLink
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.share.ShareLinks
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.preferences.withSongRenamed
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.domain.api.preferences.UpdateUserPreferencesUseCase
import com.pandulapeter.campfire.domain.api.deletion.GetRecentlyDeletedUseCase
import com.pandulapeter.campfire.domain.api.deletion.RecentlyDeletedItems
import com.pandulapeter.campfire.domain.api.setlists.UpdateDeletedSetlistsUseCase
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.state.PendingWrites
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes

/** Over a store that keeps whatever is written into it, as the preferences and the setlist files do. */
class PlayingOverridesTest {

    private val preferences = MutableStateFlow(testPreferences())
    private val setlists = MutableStateFlow(listOf(setlist(Setlist.Entry(songFileName = SONG))))
    private val songs = MutableStateFlow(mapOf(SONG to song()))
    private val texts = MutableStateFlow(mapOf(SONG to "{title: Song}\n{tempo: 120}\n[G]One\n"))
    private val songText get() = texts.value.getValue(SONG)
    private var isFileWritable = true
    private var isPreferencesFailing = false
    private var syncedTransposition: Int? = null
    private var fileFailure: Exception? = null
    private var fileGate: CompletableDeferred<Unit>? = null

    /** What the song's file is called by the time a write has its turn, and what holds that up. */
    private var songFileName: String? = SONG
    private var turnGate: CompletableDeferred<Unit>? = null

    /** Held by whatever writes a song's file, a rename included, as `SongTextStore.songWriteMutex` is. */
    private val songWriteMutex = Mutex()

    /** The song files, written as `SongTextStore.replaceSongText` writes them. */
    private val files = object : SongFileTexts {
        override val songTexts = texts

        override suspend fun readSongText(fileName: String) = texts.value[fileName]

        override fun following(fileName: String) = { if (fileName == SONG) songFileName else fileName }

        override suspend fun <T> inTurn(file: () -> String?, block: suspend (fileName: String?) -> T): T {
            turnGate?.await()
            return songWriteMutex.withLock { block(file()) }
        }

        override suspend fun replaceSongText(fileName: String, expectedText: String, text: String, beforeShown: () -> Unit): Boolean {
            // Waiting for the library's lock, then failing to write, as a full disk or a locked file does.
            fileGate?.await()
            fileFailure?.let { throw it }
            if (!isFileWritable || texts.value[fileName] != expectedText) return false
            beforeShown()
            texts.update { it + (fileName to text) }
            return true
        }
    }

    /** The entry of the one song in each setlist that waits to be restored, by the id of its deletion. */
    private var deletedSetlists = emptyMap<String, Setlist.Entry>()

    /** Which of those were deleted once the test began, under the name [SETLIST]; the others have their id as their name. */
    private var deletedSince = emptySet<String>()
    private lateinit var sink: MessageSink
    private lateinit var sinkJob: Job
    private lateinit var pendingWrites: PendingWrites

    @Test
    fun `what is set just before a rename is kept under the new name alone and before a deletion under none`() = runTest {
        listOf("renamed.cho", null).forEach { newName ->
            preferences.value = testPreferences()
            songFileName = SONG
            val gate = CompletableDeferred<Unit>().also { turnGate = it }
            val overrides = overrides()
            overrides.setTempo(SONG, null, 90)
            // The first write is under way as the file goes, the second still waits for its half second.
            advanceTimeBy(1_000)
            overrides.stepTransposition(SONG, null, 2)
            overrides.stepCapo(SONG, null, 3)
            runCurrent()
            songFileName = newName
            if (newName == null) overrides.onSongDeleted(SONG) else overrides.followSongRename(SONG, newName)
            gate.complete(Unit)
            runCurrent()
            // Another song has the name by the time what was still waiting would be written.
            songFileName = SONG
            advanceTimeBy(1_000)
            val stored = preferences.value.run { listOf(tempos, capos, transpositions) }
            assertEquals(if (newName == null) listOf(emptyMap(), emptyMap(), emptyMap()) else listOf(mapOf(newName to 90), mapOf(newName to 3), mapOf(newName to 2)), stored)
        }
    }

    @Test
    fun `what is waiting to be written of a song about to be deleted is written first`() = runTest {
        val overrides = overrides()
        overrides.setTempo(SONG, null, 90)
        repeat(2) { overrides.stepTransposition(SONG, null, 1) }
        runCurrent()
        overrides.writeWaiting(SONG)
        assertEquals(mapOf(SONG to 90), preferences.value.tempos)
        assertEquals(mapOf(SONG to 2), preferences.value.transpositions)
    }

    @Test
    fun `a library transposition stepped back to zero leaves nothing behind in the preferences`() = runTest {
        val overrides = overrides()
        overrides.stepTransposition(SONG, null, 2)
        settle()
        assertEquals(mapOf(SONG to 2), preferences.value.transpositions)
        overrides.stepTransposition(SONG, null, -2)
        settle()
        assertEquals(emptyMap(), preferences.value.transpositions)
    }

    @Test
    fun `seven semitones up is stored as the five down that name the same chords`() = runTest {
        val overrides = overrides()
        overrides.stepTransposition(SONG, null, 7)
        overrides.stepTransposition(SONG, SETLIST, 7)
        settle()
        assertEquals(mapOf(SONG to -5), preferences.value.transpositions)
        assertEquals(-5, setlists.value.single().entries.single().transposition)
    }

    @Test
    fun `a key picked twice before the first write lands is the key picked`() = runTest {
        val overrides = overrides()
        overrides.stepTransposition(SONG, SETLIST, 1)
        repeat(2) { overrides.pickKey(SONG, SETLIST) { _, _ -> -5 } }
        settle()
        assertEquals(-5, setlists.value.single().entries.single().transposition)
        assertEquals(emptyMap(), preferences.value.transpositions)
    }

    @Test
    fun `a key picked while the song’s own is being moved into its file is counted from the one written`() = runTest {
        texts.value = mapOf(SONG to "{title: Song}\n{key: Am}\n[Am]One\n")
        songs.value = mapOf(SONG to song().copy(key = "Am", tempo = null))
        val overrides = overrides()
        overrides.stepTransposition(SONG, SETLIST, -5)
        settle()
        val gate = CompletableDeferred<Unit>().also { fileGate = it }
        overrides.saveIntoSong(SONG, SETLIST, SongSavePart.PLAYING)
        runCurrent()
        // Em is five down of the Am the sheet was drawn with, and the song's own once the file says so.
        val toEm = mapOf("Am" to -5, "Em" to 0)
        overrides.pickKey(SONG, SETLIST) { song, _ -> toEm[song.key] }
        runCurrent()
        gate.complete(Unit)
        settle()
        assertEquals("{title: Song}\n{key: Em}\n[Em]One\n", songText)
        assertEquals(0, setlists.value.single().entries.single().transposition)
        assertEquals(0, overrides.transpositions.value[SONG, SETLIST])
    }

    @Test
    fun `a capo stepped behind a write under way as the app is left is written too`() = runTest {
        val scope = CoroutineScope(backgroundScope.coroutineContext + Job(backgroundScope.coroutineContext[Job]))
        val overrides = overrides(overridesScope = scope)
        overrides.setTempo(SONG, null, 130)
        settle()
        val gate = CompletableDeferred<Unit>().also { fileGate = it }
        overrides.saveIntoSong(SONG, null, SongSavePart.TEMPO)
        overrides.stepCapo(SONG, null, 2)
        runCurrent()
        val write = pendingWrites.takeAll()
        scope.cancel()
        val leaving = launch { write() }
        runCurrent()
        gate.complete(Unit)
        leaving.join()
        assertEquals(mapOf(SONG to 2), preferences.value.capos)
    }

    /**
     * Every three of the ways to change how a song is played, asked for one right after the other, come to what they come
     * to with time between them: the key picked is the one named, no step is lost, and each lands on what the last one left.
     */
    @Test
    fun `whatever is asked for at once comes to what it does one by one`() = runTest(timeout = 10.minutes) {
        // Thousands of short lives of the page: more than runTest's own minute in the iOS simulator's debug binary.
        val places = listOf(null, SETLIST)
        val orders = Change.entries.flatMap { first -> Change.entries.flatMap { second -> Change.entries.map { listOf(first, second, it) } } }
        places.forEach { place ->
            listOf(false, true).forEach { isMovedBefore ->
                orders.forEach { order ->
                    val (atOnce, oneByOne) = listOf(false, true).map { isSettledBetween -> PlayingOverridesTest().run { playedAfter(order, place, isMovedBefore, isSettledBetween) } }
                    assertEquals(oneByOne, atOnce, "$order, opened from ${place ?: "the library"}, ${if (isMovedBefore) "moved into the file before" else "as set"}")
                }
            }
        }
    }

    private enum class Change { PICK_KEY, STEP_KEY, STEP_CAPO, RESET_CAPO, STEP_TEMPO, MOVE, UNDO, RENAME }

    /** What the file, the stores, and the page say once every change of [order] is made to a song in G at capo 2, up two semitones at 130. */
    private suspend fun TestScope.playedAfter(order: List<Change>, place: String?, isMovedBefore: Boolean, isSettledBetween: Boolean): String {
        texts.value = mapOf(SONG to "{title: Song}\n{key: G}\n{tempo: 120}\n[G]One\n")
        songs.value = mapOf(SONG to song().copy(key = "G"))
        val scope = CoroutineScope(backgroundScope.coroutineContext + Job(backgroundScope.coroutineContext[Job]))
        val overrides = overrides(scope)
        runCurrent()
        overrides.stepTransposition(SONG, place, 2)
        overrides.stepCapo(SONG, place, 2)
        overrides.setTempo(SONG, place, 130)
        settle()
        overrides.saveIntoSong(SONG, place, if (isMovedBefore) SongSavePart.EVERYTHING else SongSavePart.TEMPO)
        settle()
        val moved = messages().filterIsInstance<Message.MovedToSongFile>().last()
        order.forEach { change ->
            val name = songs.value.keys.single()
            when (change) {
                Change.PICK_KEY -> overrides.pickKey(name, place) { song, playback -> wrapTransposition(KEYS.indexOf("C") - KEYS.indexOf(song.key) - playback.pitchCapo) }
                Change.STEP_KEY -> overrides.stepTransposition(name, place, 1)
                Change.STEP_CAPO -> overrides.stepCapo(name, place, 1)
                Change.RESET_CAPO -> overrides.resetCapo(name, place)
                Change.STEP_TEMPO -> overrides.stepTempo(name, place, 5)
                Change.MOVE -> overrides.saveIntoSong(name, place, SongSavePart.EVERYTHING)
                Change.UNDO -> moved.undo()
                Change.RENAME -> scope.launch { songWriteMutex.withLock { if (songFileName == SONG) renameWithText(overrides) } }
            }
            if (isSettledBetween) settle()
        }
        settle()
        settle()
        val name = songs.value.keys.single()
        val stored = preferences.value.run { listOf(transpositions, capos, tempos) } + setlists.value.map { it.entries }
        val page = listOf(overrides.transpositions.value[name, place], overrides.effectiveCapoOf(name, place).fret, overrides.effectiveTempoOf(name, place).bpm)
        scope.cancel()
        return "$name, ${texts.value.getValue(name)}, $stored, $page"
    }

    /** The song's file renamed and everything in memory with it, the library listing it by the new name at once. */
    private fun renameWithText(overrides: PlayingOverrides) {
        renameSong()
        texts.update { mapOf(RENAMED to it.getValue(SONG)) }
        songFileName = RENAMED
        overrides.followSongRename(SONG, RENAMED)
        songs.value = mapOf(RENAMED to writtenSongOf(fileName = SONG, text = texts.value.getValue(RENAMED), selectors = emptyList()).applyTo(song()).copy(fileName = RENAMED))
    }

    @Test
    fun `a tempo set back to the song’s own is no override`() = runTest {
        val overrides = overrides()
        overrides.setTempo(SONG, null, 130)
        settle()
        assertEquals(mapOf(SONG to 130), preferences.value.tempos)
        overrides.setTempo(SONG, null, SONG_TEMPO)
        settle()
        assertEquals(emptyMap(), preferences.value.tempos)
    }

    @Test
    fun `a tempo for a song a sync run took out of the setlist is reported and let go of and a reset there is not`() = runTest {
        setlists.value = listOf(setlist())
        val overrides = overrides()
        overrides.setTempo(SONG, SETLIST, 130)
        settle()
        assertEquals(listOf<Message>(Message.OperationFailed), messages())
        assertNull(overrides.tempos.value[SONG, SETLIST])
        assertEquals(emptyList(), setlists.value.single().entries)

        overrides.resetTempo(SONG, SETLIST)
        settle()
        assertEquals(listOf<Message>(Message.OperationFailed), messages())
    }

    @Test
    fun `a capo is kept on the frets a capo can sit on and the song’s own fret is no override`() = runTest {
        val overrides = overrides()
        overrides.stepCapo(SONG, null, 100)
        settle()
        assertEquals(mapOf(SONG to Song.CAPO_RANGE.last), preferences.value.capos)
        overrides.stepCapo(SONG, null, -100)
        settle()
        assertEquals(emptyMap(), preferences.value.capos)
    }

    @Test
    fun `a tempo and a capo still waiting to be written as their song’s file is renamed land on the new name`() = runTest {
        val overrides = overrides()
        overrides.setTempo(SONG, null, 130)
        overrides.stepCapo(SONG, SETLIST, 2)
        runCurrent()
        renameSong()
        overrides.followSongRename(SONG, RENAMED)
        settle()

        assertEquals(mapOf(RENAMED to 130), preferences.value.tempos)
        assertEquals(Setlist.Entry(songFileName = RENAMED, capo = 2), setlists.value.single().entries.single())
        assertEquals(130, overrides.tempos.value[RENAMED, null])
        assertEquals(2, overrides.capos.value[RENAMED, SETLIST])
        assertNull(overrides.tempos.value[SONG, null])
        assertEquals(emptyList(), messages())
    }

    @Test
    fun `a tempo saved into the song is written there and its override taken back on the same frame`() = runTest {
        val overrides = overrides()
        overrides.setTempo(SONG, null, 130)
        settle()
        overrides.saveIntoSong(SONG, null, SongSavePart.TEMPO)
        runCurrent()
        assertEquals("{title: Song}\n{tempo: 130}\n[G]One\n", songText)
        assertNull(overrides.tempos.value[SONG, null])
        // The library has not listed the written file yet, and the song still plays at what the file now says.
        assertEquals(130, overrides.effectiveTempoOf(SONG, null).bpm)
        settle()
        assertEquals(emptyMap(), preferences.value.tempos)
        songs.value = mapOf(SONG to song().copy(tempo = 130))
        settle()
        assertEquals(130, overrides.effectiveTempoOf(SONG, null).bpm)
    }

    @Test
    fun `a tempo is saved into a file the library has yet to list as it was just edited`() = runTest {
        val overrides = overrides()
        overrides.setTempo(SONG, null, 130)
        settle()
        texts.value = mapOf(SONG to "{title: Song}\n{tempo: 97}\n[G]One\n")
        overrides.saveIntoSong(SONG, null, SongSavePart.TEMPO)
        settle()
        assertEquals("{title: Song}\n{tempo: 130}\n[G]One\n", songText)
        assertNull(overrides.tempos.value[SONG, null])
    }

    @Test
    fun `a tempo stepped right after the save is a change of its own and kept once the library lists the file`() = runTest {
        val overrides = overrides()
        overrides.setTempo(SONG, null, 130)
        settle()
        overrides.saveIntoSong(SONG, null, SongSavePart.TEMPO)
        runCurrent()
        overrides.stepTempo(SONG, null, 1)
        settle()
        songs.value = mapOf(SONG to song().copy(tempo = 130))
        settle()
        assertEquals(mapOf(SONG to 131), preferences.value.tempos)
        assertEquals(131, overrides.effectiveTempoOf(SONG, null).bpm)
    }

    @Test
    fun `a capo saved where the capo keeps the key never shows the written shapes moved again`() = runTest {
        preferences.update { it.copy(capoKeepsKey = true) }
        val overrides = overrides()
        overrides.stepCapo(SONG, null, 3)
        settle()
        // The shapes shown are the file's chords moved by this, G moved three down to E shapes at the third fret.
        fun shapesMove() = songPlaybackOf(songs.value.getValue(SONG), null, overrides.playingOverrides.value).let { it.soundingTransposition - it.capo.fret }
        assertEquals(-3, shapesMove())
        overrides.saveIntoSong(SONG, null, SongSavePart.PLAYING)
        runCurrent()
        assertEquals("{title: Song}\n{capo: 3}\n{tempo: 120}\n[E]One\n", songText)
        assertEquals(0, shapesMove())
        settle()
        assertEquals(0, shapesMove())
        songs.value = mapOf(SONG to song().copy(capo = 3, key = null))
        settle()
        assertEquals(0, shapesMove())
        assertEquals(emptyMap(), preferences.value.capos)
    }

    @Test
    fun `a transposition saved into the song is taken off every other place so each still plays as it did`() = runTest {
        setlists.value = listOf(
            setlist(Setlist.Entry(songFileName = SONG)),
            setlist(Setlist.Entry(songFileName = SONG, transposition = 5, tempo = 90, capo = 1)).copy(fileName = OTHER_SETLIST, isArchived = true),
            setlist(Setlist.Entry(songFileName = SONG, transposition = 2)).copy(fileName = THIRD_SETLIST),
        )
        val overrides = overrides()
        overrides.stepTransposition(SONG, SETLIST, 2)
        overrides.stepTransposition(SONG, null, -4)
        settle()
        overrides.saveIntoSong(SONG, SETLIST, SongSavePart.PLAYING)
        runCurrent()
        assertEquals("{title: Song}\n{tempo: 120}\n[A]One\n", songText)
        // On the frame the moved chords reach the screens, every place reads what it will hold.
        assertEquals(listOf(0, 3, 0, 6), listOf(SETLIST, OTHER_SETLIST, THIRD_SETLIST, null).map { overrides.transpositions.value[SONG, it] })
        settle()
        assertEquals(mapOf(SONG to 6), preferences.value.transpositions)
        assertEquals(
            listOf(Setlist.Entry(songFileName = SONG), Setlist.Entry(songFileName = SONG, transposition = 3, tempo = 90, capo = 1), Setlist.Entry(songFileName = SONG)),
            setlists.value.map { it.entries.single() },
        )
        // A step after the save starts from the key now written.
        overrides.stepTransposition(SONG, SETLIST, 1)
        settle()
        assertEquals(1, overrides.transpositions.value[SONG, SETLIST])
    }

    @Test
    fun `a save that is not written keeps every override and the file`() = runTest {
        val overrides = overrides()
        overrides.stepCapo(SONG, null, 2)
        overrides.stepTransposition(SONG, null, 2)
        settle()
        isFileWritable = false
        overrides.saveIntoSong(SONG, null, SongSavePart.PLAYING)
        settle()
        assertEquals(mapOf(SONG to 2), preferences.value.capos)
        assertEquals(mapOf(SONG to 2), preferences.value.transpositions)
        assertEquals(2, overrides.transpositions.value[SONG, null])
        assertEquals("{title: Song}\n{tempo: 120}\n[G]One\n", songText)
        assertEquals(Message.SongFileNotWritten, messages().last())
    }

    @Test
    fun `the setlists waiting to be restored go with the chords moved into the file and back with its Undo or its failure`() = runTest {
        val overrides = overrides()
        val before = mapOf("moved" to Setlist.Entry(SONG, transposition = 3, capo = 2), "still" to Setlist.Entry(SONG), "other" to Setlist.Entry("other.cho", transposition = 3))
        val moved = before + ("moved" to Setlist.Entry(SONG, transposition = 1, capo = 2))
        deletedSetlists = before
        overrides.stepTransposition(SONG, null, 2)
        settle()

        isFileWritable = false
        overrides.saveIntoSong(SONG, null, SongSavePart.PLAYING)
        settle()
        assertEquals(before, deletedSetlists)

        isFileWritable = true
        overrides.saveIntoSong(SONG, null, SongSavePart.PLAYING)
        settle()
        assertEquals("{title: Song}\n{tempo: 120}\n[A]One\n", songText)
        assertEquals(moved, deletedSetlists)

        undoLastMove()
        settle()
        assertEquals("{title: Song}\n{tempo: 120}\n[G]One\n", songText)
        assertEquals(before, deletedSetlists)
    }

    @Test
    fun `an Undo finds a setlist deleted since in its deletion and one restored since in the library`() = runTest {
        val overrides = overrides()
        deletedSetlists = mapOf("restored" to Setlist.Entry(SONG, transposition = 3))
        overrides.stepTransposition(SONG, SETLIST, 5)
        overrides.stepTransposition(SONG, null, 2)
        settle()
        overrides.saveIntoSong(SONG, null, SongSavePart.PLAYING)
        settle()
        assertEquals(3, setlists.value.single().entries.single().transposition)
        assertEquals(1, deletedSetlists.getValue("restored").transposition)

        // Another setlist has the name of the deleted one by then, and is not the one moved.
        val another = setlist(Setlist.Entry(SONG, transposition = 4))
        setlists.value = listOf(another, setlist(deletedSetlists.getValue("restored")).copy(fileName = "restored"))
        deletedSetlists = mapOf("deleted" to Setlist.Entry(SONG, transposition = 3))
        deletedSince = setOf("deleted")
        undoLastMove()
        settle()
        assertEquals("{title: Song}\n{tempo: 120}\n[G]One\n", songText)
        assertEquals(listOf(4, 3), setlists.value.map { it.entries.single().transposition })
        assertEquals(5, deletedSetlists.getValue("deleted").transposition)
    }

    @Test
    fun `a transposition the store will not take back leaves the file and every store as they are and nothing held`() = runTest {
        val overrides = overrides()
        overrides.stepTransposition(SONG, SETLIST, 2)
        overrides.stepTransposition(SONG, null, 1)
        settle()
        isPreferencesFailing = true
        overrides.saveIntoSong(SONG, SETLIST, SongSavePart.PLAYING)
        settle()
        isPreferencesFailing = false
        assertEquals("{title: Song}\n{tempo: 120}\n[G]One\n", songText)
        assertEquals(2, setlists.value.single().entries.single().transposition)
        assertEquals(mapOf(SONG to 1), preferences.value.transpositions)
        assertEquals(2, overrides.transpositions.value[SONG, SETLIST])
        assertEquals(listOf<Message>(Message.OperationFailed), messages())
    }

    @Test
    fun `the key and the tempo moved into the file at once are taken back by one Undo`() = runTest {
        val overrides = overrides()
        overrides.stepTransposition(SONG, null, 2)
        overrides.setTempo(SONG, null, 130)
        settle()
        overrides.saveIntoSong(SONG, null, SongSavePart.EVERYTHING)
        settle()
        assertEquals("{title: Song}\n{tempo: 130}\n[A]One\n", songText)
        assertEquals(emptyMap(), preferences.value.transpositions)
        assertEquals(emptyMap(), preferences.value.tempos)

        (messages().single() as Message.MovedToSongFile).undo()
        settle()
        assertEquals("{title: Song}\n{tempo: 120}\n[G]One\n", songText)
        assertEquals(mapOf(SONG to 2), preferences.value.transpositions)
        assertEquals(mapOf(SONG to 130), preferences.value.tempos)
    }

    @Test
    fun `a save pressed during a rename and its Undo pressed after another write the song they were pressed on`() = runTest {
        val overrides = overrides()
        overrides.stepTransposition(SONG, null, 2)
        overrides.setTempo(SONG, null, 130)
        settle()
        val gate = CompletableDeferred<Unit>().also { turnGate = it }
        overrides.saveIntoSong(SONG, null, SongSavePart.EVERYTHING)
        runCurrent()
        // The library lists the new name later than the file has it, and another song has the old one.
        takeNameOver(overrides)
        runCurrent()
        gate.complete(Unit)
        settle()
        assertEquals(mapOf(SONG to OTHER_TEXT, RENAMED to "{title: Song}\n{tempo: 130}\n[A]One\n"), texts.value)
        assertEquals(emptyMap(), preferences.value.transpositions)
        assertEquals(emptyMap(), preferences.value.tempos)
        undoLastMove()
        settle()
        assertEquals(mapOf(SONG to OTHER_TEXT, RENAMED to "{title: Song}\n{tempo: 120}\n[G]One\n"), texts.value)
        assertEquals(mapOf(RENAMED to 2), preferences.value.transpositions)
        assertEquals(mapOf(RENAMED to 130), preferences.value.tempos)
    }

    @Test
    fun `the Undo of a save takes it back from a song renamed since`() = runTest {
        val overrides = overrides()
        overrides.stepTransposition(SONG, null, 2)
        settle()
        overrides.saveIntoSong(SONG, null, SongSavePart.EVERYTHING)
        settle()
        takeNameOver(overrides)
        undoLastMove()
        settle()
        assertEquals(mapOf(SONG to OTHER_TEXT, RENAMED to "{title: Song}\n{tempo: 120}\n[G]One\n"), texts.value)
        assertEquals(mapOf(RENAMED to 2), preferences.value.transpositions)
    }

    /** The song is renamed, and another takes its name. */
    private fun takeNameOver(overrides: PlayingOverrides) {
        renameSong()
        texts.update { mapOf(RENAMED to it.getValue(SONG), SONG to OTHER_TEXT) }
        songFileName = RENAMED
        overrides.followSongRename(SONG, RENAMED)
    }

    @Test
    fun `a tempo moved into the file with the chords switched off leaves the transposition`() = runTest {
        val overrides = overrides()
        overrides.stepTransposition(SONG, null, 2)
        overrides.setTempo(SONG, null, 130)
        settle()
        preferences.value = preferences.value.copy(areChordsEnabled = false)
        settle()
        overrides.saveIntoSong(SONG, null, SongSavePart.EVERYTHING)
        settle()
        assertEquals("{title: Song}\n{tempo: 130}\n[G]One\n", songText)
        assertEquals(mapOf(SONG to 2), preferences.value.transpositions)
        assertEquals(emptyMap(), preferences.value.tempos)
    }

    @Test
    fun `pressed twice the chords move once`() = runTest {
        val overrides = overrides()
        overrides.stepTransposition(SONG, null, 2)
        settle()
        overrides.saveIntoSong(SONG, null, SongSavePart.PLAYING)
        overrides.saveIntoSong(SONG, null, SongSavePart.PLAYING)
        settle()
        assertEquals("{title: Song}\n{tempo: 120}\n[A]One\n", songText)
        assertEquals(emptyMap(), preferences.value.transpositions)
    }

    @Test
    fun `saved then stepped then saved again the chords move by both`() = runTest {
        val overrides = overrides()
        overrides.stepTransposition(SONG, null, 2)
        settle()
        overrides.saveIntoSong(SONG, null, SongSavePart.PLAYING)
        overrides.stepTransposition(SONG, null, 1)
        overrides.saveIntoSong(SONG, null, SongSavePart.PLAYING)
        settle()
        assertEquals("{title: Song}\n{tempo: 120}\n[Bb]One\n", songText)
        assertEquals(emptyMap(), preferences.value.transpositions)
        assertEquals(0, overrides.transpositions.value[SONG, null])
    }

    @Test
    fun `a capo saved twice where the capo keeps the key moves the shapes once`() = runTest {
        preferences.update { it.copy(capoKeepsKey = true) }
        val overrides = overrides()
        overrides.stepCapo(SONG, null, 3)
        settle()
        overrides.saveIntoSong(SONG, null, SongSavePart.PLAYING)
        overrides.saveIntoSong(SONG, null, SongSavePart.PLAYING)
        settle()
        assertEquals("{title: Song}\n{capo: 3}\n{tempo: 120}\n[E]One\n", songText)
    }

    @Test
    fun `Undo writes the text back and every override the save took back`() = runTest {
        setlists.value = listOf(setlist(Setlist.Entry(songFileName = SONG, capo = 2)), setlist(Setlist.Entry(songFileName = SONG, transposition = 5)).copy(fileName = OTHER_SETLIST))
        val overrides = overrides()
        overrides.stepTransposition(SONG, SETLIST, 2)
        overrides.stepTransposition(SONG, null, 1)
        settle()
        overrides.saveIntoSong(SONG, SETLIST, SongSavePart.PLAYING)
        settle()
        assertEquals("{title: Song}\n{capo: 2}\n{tempo: 120}\n[A]One\n", songText)
        undoLastMove()
        settle()
        assertEquals("{title: Song}\n{tempo: 120}\n[G]One\n", songText)
        assertEquals(listOf(Setlist.Entry(songFileName = SONG, transposition = 2, capo = 2), Setlist.Entry(songFileName = SONG, transposition = 5)), setlists.value.map { it.entries.single() })
        assertEquals(mapOf(SONG to 1), preferences.value.transpositions)
        assertEquals(2, overrides.capos.value[SONG, SETLIST])
        assertEquals(2, overrides.transpositions.value[SONG, SETLIST])
    }

    @Test
    fun `Undo writes nothing over a file changed since and says it can no longer be undone`() = runTest {
        val overrides = overrides()
        overrides.stepTransposition(SONG, null, 2)
        settle()
        overrides.saveIntoSong(SONG, null, SongSavePart.PLAYING)
        settle()
        val edited = "{title: Song}\n{tempo: 120}\n[A]One, edited\n"
        texts.update { it + (SONG to edited) }
        undoLastMove()
        settle()
        assertEquals(edited, songText)
        assertEquals(emptyMap(), preferences.value.transpositions)
        assertEquals(0, overrides.transpositions.value[SONG, null])
        assertEquals(Message.MoveToSongFileUndoGone, messages().last())
    }

    @Test
    fun `a file write that fails leaves every transposition and the file as they were`() = runTest {
        setlists.value = listOf(setlist(Setlist.Entry(songFileName = SONG)), setlist(Setlist.Entry(songFileName = SONG, transposition = 5)).copy(fileName = OTHER_SETLIST))
        val overrides = overrides()
        overrides.stepTransposition(SONG, null, 2)
        settle()
        fileFailure = IllegalStateException("The disk is full.")
        overrides.saveIntoSong(SONG, null, SongSavePart.PLAYING)
        settle()
        assertEquals("{title: Song}\n{tempo: 120}\n[G]One\n", songText)
        assertEquals(mapOf(SONG to 2), preferences.value.transpositions)
        assertEquals(listOf(0, 5), setlists.value.map { it.entries.single().transposition })
        assertEquals(2, overrides.transpositions.value[SONG, null])
        assertEquals(Message.SongFileNotWritten, messages().last())
    }

    @Test
    fun `a save cancelled while it waits for the file finishes what it started`() = runTest {
        val overrides = overrides()
        overrides.stepTransposition(SONG, null, 2)
        settle()
        val gate = CompletableDeferred<Unit>().also { fileGate = it }
        overrides.saveIntoSong(SONG, null, SongSavePart.PLAYING)
        runCurrent()
        sinkJob.cancel()
        gate.complete(Unit)
        settle()
        assertEquals("{title: Song}\n{tempo: 120}\n[A]One\n", songText)
        assertEquals(emptyMap(), preferences.value.transpositions)
        assertEquals(0, overrides.transpositions.value[SONG, null])
    }

    @Test
    fun `Undo keeps a tempo set since the save`() = runTest {
        val overrides = overrides()
        overrides.setTempo(SONG, null, 130)
        settle()
        overrides.saveIntoSong(SONG, null, SongSavePart.TEMPO)
        settle()
        songs.value = mapOf(SONG to song().copy(tempo = 130))
        overrides.setTempo(SONG, null, 140)
        settle()
        undoLastMove()
        settle()
        assertEquals("{title: Song}\n{tempo: 120}\n[G]One\n", songText)
        assertEquals(mapOf(SONG to 140), preferences.value.tempos)
    }

    @Test
    fun `a setlist naming the song in another case has its transposition moved too`() = runTest {
        setlists.value = listOf(setlist(Setlist.Entry(songFileName = "Song.cho", transposition = 5)))
        val overrides = overrides()
        overrides.stepTransposition(SONG, null, 2)
        settle()
        overrides.saveIntoSong(SONG, null, SongSavePart.PLAYING)
        settle()
        assertEquals(3, setlists.value.single().entries.single().transposition)
    }

    @Test
    fun `a held transposition a sync run changes as the save lands follows the store`() = runTest {
        setlists.value = listOf(setlist(Setlist.Entry(songFileName = SONG, transposition = 2)))
        val overrides = overrides()
        settle()
        syncedTransposition = 4
        overrides.saveIntoSong(SONG, SETLIST, SongSavePart.PLAYING)
        settle()
        syncedTransposition = null
        assertEquals("{title: Song}\n{tempo: 120}\n[A]One\n", songText)
        assertEquals(4, overrides.transpositions.value[SONG, SETLIST])
    }

    /** The snackbar's Undo for the last Save to song. */
    @Test
    fun `a followed song keeps the reader’s key and tempo and capo with its link - apart in its setlist and by itself`() = runTest {
        follow()
        val overrides = overrides()
        overrides.stepTransposition(FOLLOWED_SONG, FOLLOWED_SETLIST, 1)
        overrides.stepTransposition(FOLLOWED_SONG, FOLLOWED_SETLIST, 1)
        overrides.setTempo(FOLLOWED_SONG, FOLLOWED_SETLIST, 140)
        overrides.stepCapo(FOLLOWED_SONG, null, 3)
        settle()

        // Two steps on from the two semitones the sender's setlist asks for.
        assertEquals(4, overrides.transpositions.value[FOLLOWED_SONG, FOLLOWED_SETLIST])
        assertEquals(140, overrides.tempos.value[FOLLOWED_SONG, FOLLOWED_SETLIST])
        assertEquals(3, overrides.capos.value[FOLLOWED_SONG, null])
        assertEquals(0, overrides.transpositions.value[FOLLOWED_SONG, null])
        assertNull(overrides.capos.value[FOLLOWED_SONG, FOLLOWED_SETLIST])
        assertEquals(testPreferences(), preferences.value.copy(followedLinks = emptyList()))
        assertEquals(emptyList(), messages())
    }

    @Test
    fun `the reader’s key gives way once the sender changes theirs and their tempo stays`() = runTest {
        follow()
        val overrides = overrides()
        overrides.stepTransposition(FOLLOWED_SONG, FOLLOWED_SETLIST, 1)
        overrides.setTempo(FOLLOWED_SONG, FOLLOWED_SETLIST, 140)
        settle()

        songs.update { it + (FOLLOWED_SONG to song().copy(fileName = FOLLOWED_SONG, key = "D")) }
        settle()

        assertEquals(2, overrides.transpositions.value[FOLLOWED_SONG, FOLLOWED_SETLIST])
        assertEquals(140, overrides.tempos.value[FOLLOWED_SONG, FOLLOWED_SETLIST])
    }

    @Test
    fun `a followed song goes back to its file’s own key over its setlist’s and to the setlist’s with nothing kept`() = runTest {
        follow()
        val overrides = overrides()
        overrides.resetTransposition(FOLLOWED_SONG, FOLLOWED_SETLIST)
        overrides.resetTempo(FOLLOWED_SONG, FOLLOWED_SETLIST)
        settle()
        assertEquals(0, overrides.transpositions.value[FOLLOWED_SONG, FOLLOWED_SETLIST])
        assertNull(overrides.tempos.value[FOLLOWED_SONG, FOLLOWED_SETLIST])

        overrides.stepTransposition(FOLLOWED_SONG, FOLLOWED_SETLIST, 2)
        overrides.setTempo(FOLLOWED_SONG, FOLLOWED_SETLIST, 90)
        settle()
        assertEquals(emptyMap(), preferences.value.followedLinks.single().songSettings)
        assertEquals(90, overrides.tempos.value[FOLLOWED_SONG, FOLLOWED_SETLIST])
    }

    @Test
    fun `a value set for a song whose link was unfollowed is let go of and said so`() = runTest {
        follow()
        val overrides = overrides()
        preferences.update { it.copy(followedLinks = emptyList()) }
        overrides.setTempo(FOLLOWED_SONG, null, 140)
        settle()
        assertEquals(listOf<Message>(Message.OperationFailed), messages())
        assertNull(overrides.tempos.value[FOLLOWED_SONG, null])
    }

    /** A followed setlist asking for its one song two semitones up at 90. */
    private fun follow() {
        preferences.update { it.copy(followedLinks = listOf(FOLLOWED_LINK)) }
        songs.update { it + (FOLLOWED_SONG to song().copy(fileName = FOLLOWED_SONG)) }
        setlists.update { it + setlist(Setlist.Entry(songFileName = FOLLOWED_SONG, transposition = 2, tempo = 90)).copy(fileName = FOLLOWED_SETLIST) }
    }

    private fun undoLastMove() = messages().filterIsInstance<Message.MovedToSongFile>().last().undo()

    /** What the rename's use case does to the store before the screens follow: every reference moved to the new name. */
    private fun renameSong() {
        preferences.update { it.withSongRenamed(SONG, RENAMED) }
        setlists.update { all -> all.map { setlist -> setlist.copy(entries = setlist.entries.map { if (it.songFileName == SONG) it.copy(songFileName = RENAMED) else it }) } }
    }

    private fun TestScope.settle() {
        advanceTimeBy(DELAY * 2)
        runCurrent()
    }

    private fun messages() = sink.messageQueue.value.map { it.value }

    private fun TestScope.overrides(scope: CoroutineScope = backgroundScope, overridesScope: CoroutineScope = scope): PlayingOverrides {
        sinkJob = Job(scope.coroutineContext[Job])
        sink = MessageSink(CoroutineScope(scope.coroutineContext + sinkJob))
        val sink = sink
        pendingWrites = PendingWrites(overridesScope, delayMillis = DELAY, writePreferences = {}, storePreferences = {}, awaitLaunchedWrites = { sink.awaitWrites() })
        return PlayingOverrides(
            scope = overridesScope,
            userPreferences = preferences,
            setlists = setlists,
            songsByFileName = songs,
            songFiles = files,
            stores = OverrideStores(
                setlists = setlists,
                songsByFileName = songs,
                storedPreferences = preferences.map { DataState.Idle(it) },
                storedSetlists = setlists.map { DataState.Idle(it) },
                updateUserPreferences = object : UpdateUserPreferencesUseCase {
                    override suspend fun invoke(update: (UserPreferences) -> UserPreferences) {
                        if (isPreferencesFailing) throw IllegalStateException("The disk is full.")
                        preferences.update(update)
                    }
                },
                updateSetlist = { fileName, transform ->
                    setlists.value.firstOrNull { it.fileName == fileName }?.let(transform)?.also { updated ->
                        setlists.update { all -> all.map { if (it.fileName == fileName) updated else it } }
                        // A sync run landing a change of its own to the entry on the same turn.
                        syncedTransposition?.let { semitones -> setlists.update { all -> all.map { it.copy(entries = it.entries.map { entry -> entry.copy(transposition = semitones) }) } } }
                    }
                },
            ),
            updateDeletedSetlists = object : UpdateDeletedSetlistsUseCase {
                override suspend fun invoke(songFileName: String, ids: Set<String>?, transform: (Setlist.Entry) -> Setlist.Entry): List<RecentlyDeleted.Setlist> {
                    val changed = deletedSetlists.filter { (id, entry) -> (ids == null || id in ids) && entry.songFileName == songFileName }.mapValues { transform(it.value) }.filter { it.value != deletedSetlists[it.key] }
                    deletedSetlists += changed
                    return deletions().filter { it.id in changed }
                }
            },
            getRecentlyDeleted = object : GetRecentlyDeletedUseCase {
                override fun invoke() = flowOf(RecentlyDeletedItems(entries = deletions()))
            },
            messageSink = sink,
            pendingWrites = pendingWrites,
        )
    }

    private fun deletions() = deletedSetlists.map { (id, entry) ->
        RecentlyDeleted.Setlist(id = id, deletedAt = if (id in deletedSince) Long.MAX_VALUE else 0, size = 0, setlist = setlist(entry).copy(fileName = if (id in deletedSince) SETLIST else id))
    }

    private fun song() = Song(
        fileName = SONG, title = "Song", artist = "", key = "C", transpose = 0, tags = emptyList(), languages = emptyList(),
        coverArtUrl = null, hasChords = true, canUpdateFileName = false, lastModified = 0L, size = 0L, tempo = SONG_TEMPO,
    )

    private fun setlist(vararg entries: Setlist.Entry) = Setlist(
        fileName = SETLIST,
        title = "Set",
        description = "",
        date = LocalDate(2026, 1, 1),
        isArchived = false,
        entries = entries.toList(),
        size = 0L,
    )

    private companion object {
        const val DELAY = 500L
        const val SONG = "song.cho"
        const val OTHER_TEXT = "{title: Other}\n"
        const val RENAMED = "renamed.cho"
        const val SETLIST = "set.setlist.json"
        val FOLLOWED_LINK = FollowedLink(
            link = checkNotNull(ShareLinks.create(SyncProviderId.GOOGLE_DRIVE, SharedLinkKind.SETLIST, "k3jq7abcdz2m5x6y", listOf("1AbCdEfGhIjKlMnOpQrStUvWxYz012345"), "Gig")),
            updatedAtEpochMillis = 0,
        )
        val FOLLOWED_SONG = FollowedName(key = FOLLOWED_LINK.key, fileName = "a.cho").toString()
        val FOLLOWED_SETLIST = FollowedName(key = FOLLOWED_LINK.key, fileName = "gig.setlist.json").toString()
        const val OTHER_SETLIST = "other.setlist.json"
        const val THIRD_SETLIST = "third.setlist.json"
        const val SONG_TEMPO = 120
        val KEYS = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    }
}
