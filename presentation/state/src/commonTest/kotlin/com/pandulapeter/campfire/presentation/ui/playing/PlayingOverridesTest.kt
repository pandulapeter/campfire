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

import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.preferences.withSongRenamed
import com.pandulapeter.campfire.domain.api.preferences.UpdateUserPreferencesUseCase
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.state.PendingWrites
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Over a store that keeps whatever is written into it, as the preferences and the setlist files do. */
class PlayingOverridesTest {

    private val preferences = MutableStateFlow(testPreferences())
    private val setlists = MutableStateFlow(listOf(setlist(Setlist.Entry(songFileName = SONG))))
    private val songs = MutableStateFlow(mapOf(SONG to song()))
    private var songText = "{title: Song}\n{tempo: 120}\n[G]One\n"
    private lateinit var sink: MessageSink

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
    fun `a tempo saved into the song is written there and its override taken back once the library lists the file`() = runTest {
        val overrides = overrides()
        overrides.setTempo(SONG, null, 130)
        settle()
        overrides.saveIntoSong(song(), null, SongAsPlayed(semitones = 0, capo = null, tempo = 130, transposition = 0, preferFlats = null), emptyList(), ::write)
        runCurrent()
        assertEquals("{title: Song}\n{tempo: 130}\n[G]One\n", songText)
        // Until the library lists the written file, the override still says what the screen plays.
        assertEquals(mapOf(SONG to 130), preferences.value.tempos)
        songs.value = mapOf(SONG to song().copy(tempo = 130))
        settle()
        assertEquals(emptyMap(), preferences.value.tempos)
        assertNull(overrides.tempos.value[SONG, null])
        assertEquals(130, overrides.effectiveTempoOf(SONG, null).bpm)
    }

    @Test
    fun `a setlist’s transposition saved into the song moves its chords and reads as none at once - the library’s kept`() = runTest {
        val overrides = overrides()
        overrides.stepTransposition(SONG, SETLIST, 2)
        overrides.stepTransposition(SONG, null, 1)
        settle()
        overrides.saveIntoSong(song(), SETLIST, SongAsPlayed(semitones = 2, capo = null, tempo = null, transposition = 2, preferFlats = null), emptyList(), ::write)
        runCurrent()
        assertEquals("{title: Song}\n{tempo: 120}\n[A]One\n", songText)
        assertEquals(0, overrides.transpositions.value[SONG, SETLIST])
        settle()
        assertEquals(0, setlists.value.single().entries.single().transposition)
        assertEquals(mapOf(SONG to 1), preferences.value.transpositions)
        // A step after the save starts from the key now written.
        overrides.stepTransposition(SONG, SETLIST, 1)
        settle()
        assertEquals(1, overrides.transpositions.value[SONG, SETLIST])
    }

    @Test
    fun `a save that is not written keeps every override`() = runTest {
        val overrides = overrides()
        overrides.stepCapo(SONG, null, 2)
        overrides.stepTransposition(SONG, null, 2)
        settle()
        overrides.saveIntoSong(song(), null, SongAsPlayed(semitones = 2, capo = 2, tempo = null, transposition = 2, preferFlats = null), emptyList()) { false }
        settle()
        assertEquals(mapOf(SONG to 2), preferences.value.capos)
        assertEquals(mapOf(SONG to 2), preferences.value.transpositions)
        assertEquals(2, overrides.transpositions.value[SONG, null])
    }

    /** The song file, written as `SongTextStore.writesInto` writes it. */
    @Suppress("RedundantSuspendModifier")
    private suspend fun write(edit: (String) -> String): Boolean {
        songText = edit(songText)
        return true
    }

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

    private fun TestScope.overrides(): PlayingOverrides {
        sink = MessageSink(backgroundScope)
        return PlayingOverrides(
            scope = backgroundScope,
            userPreferences = preferences,
            setlists = setlists,
            songsByFileName = songs,
            updateUserPreferences = object : UpdateUserPreferencesUseCase {
                override suspend fun invoke(update: (UserPreferences) -> UserPreferences) = preferences.update(update)
            },
            updateEditableSetlist = { fileName, transform ->
                setlists.value.firstOrNull { it.fileName == fileName }?.let { if (it.isArchived) it else transform(it) }?.also { updated ->
                    setlists.update { all -> all.map { if (it.fileName == fileName) updated else it } }
                }
            },
            messageSink = sink,
            pendingWrites = PendingWrites(backgroundScope, delayMillis = DELAY, writePreferences = {}),
        )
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
        const val RENAMED = "renamed.cho"
        const val SETLIST = "set.setlist.json"
        const val SONG_TEMPO = 120
    }
}
