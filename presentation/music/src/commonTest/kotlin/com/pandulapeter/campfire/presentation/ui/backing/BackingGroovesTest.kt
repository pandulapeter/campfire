/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.groove.Groove
import com.pandulapeter.campfire.data.model.groove.GrooveOrigin
import com.pandulapeter.campfire.data.model.groove.StoredBackingDraft
import com.pandulapeter.campfire.data.model.preferences.BackingMixer
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.domain.api.backing.GetBackingDraftUseCase
import com.pandulapeter.campfire.domain.api.backing.SaveBackingDraftUseCase
import com.pandulapeter.campfire.domain.api.grooves.DeleteGrooveUseCase
import com.pandulapeter.campfire.domain.api.grooves.GetGrooveUseCase
import com.pandulapeter.campfire.domain.api.grooves.GetGroovesUseCase
import com.pandulapeter.campfire.domain.api.grooves.RenameGrooveUseCase
import com.pandulapeter.campfire.domain.api.grooves.SaveGrooveUseCase
import com.pandulapeter.campfire.domain.api.library.GetScreenDataUseCase
import com.pandulapeter.campfire.domain.api.library.LoadScreenDataUseCase
import com.pandulapeter.campfire.domain.api.library.SongFilter
import com.pandulapeter.campfire.domain.api.songs.CreateSongFromTextUseCase
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.metronome.RecordingMetronome
import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import com.pandulapeter.campfire.presentation.ui.state.LibraryUseCases
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BackingGroovesTest {

    private val funkFile = "Funk.cho"
    private val funkText = grooveBlock("Funk", "kick: x . x .")
    private val rockText = grooveBlock("Rock", "kick: x x x x")
    private val library = listOf(groove(funkFile, "Funk", funkText), groove("Rock.cho", "Rock", rockText))
    private val renamedFiles = mutableListOf<Pair<String, String>>()
    private val deletedFiles = mutableListOf<String>()

    @Test
    fun `a rename of the draft’s own groove renames it in the draft and moves its origin to the renamed file in one undo step`() = runTest(UnconfinedTestDispatcher()) {
        val (grooves, session) = groovesOf(draftOf(songGroove = "Funk", funkText), origin = GrooveOrigin.Library(funkFile, funkText))
        // An edit of the tracks not saved yet, which the rename keeps.
        session.draft.update { it.replace("kick: x . x .", "kick: x x . .") }
        grooves.rename(funkFile, "Disco")
        val text = session.draft.current.orEmpty()
        assertTrue("label=\"Disco\"" in text && "{x_campfire_groove: Disco}" in text && "kick: x x . ." in text, text)
        assertEquals(listOf(funkFile to "Disco"), renamedFiles)
        assertEquals("Disco.cho", (session.draft.originOf(null) as? GrooveOrigin.Library)?.fileName)
        session.draft.undo()
        assertTrue("label=\"Funk\"" in session.draft.current.orEmpty())
        assertTrue("kick: x x . ." in session.draft.current.orEmpty())
    }

    @Test
    fun `a section’s groove from the renamed file follows the rename`() = runTest(UnconfinedTestDispatcher()) {
        val (grooves, session) = groovesOf(draftOf(songGroove = "Rock", rockText, funkText, sectionGroove = "Funk"), origin = null)
        session.draft.saved(GrooveOrigin.Library(funkFile, funkText), groove = "Funk")
        grooves.rename(funkFile, "Disco")
        val text = session.draft.current.orEmpty()
        assertTrue("label=\"Disco\"" in text && "{x_campfire_groove: Disco}" in text && "label=\"Rock\"" in text, text)
        assertEquals("Disco.cho", (session.draft.originOf("Disco") as? GrooveOrigin.Library)?.fileName)
    }

    @Test
    fun `a rename to a name another groove of the draft has leaves the draft alone`() = runTest(UnconfinedTestDispatcher()) {
        val (grooves, session) = groovesOf(draftOf(songGroove = "Rock", rockText, funkText, sectionGroove = "Funk"), origin = null)
        session.draft.saved(GrooveOrigin.Library(funkFile, funkText), groove = "Funk")
        val before = session.draft.current
        grooves.rename(funkFile, "Rock")
        assertEquals(before, session.draft.current)
        assertEquals(listOf(funkFile to "Rock"), renamedFiles)
    }

    @Test
    fun `a rename of another library groove leaves the draft alone`() = runTest(UnconfinedTestDispatcher()) {
        val (grooves, session) = groovesOf(draftOf(songGroove = "Funk", funkText), origin = GrooveOrigin.Library(funkFile, funkText))
        val before = session.draft.current
        grooves.rename("Rock.cho", "Disco")
        assertEquals(before, session.draft.current)
    }

    @Test
    fun `a delete removes the file and leaves the draft playing its groove`() = runTest(UnconfinedTestDispatcher()) {
        val (grooves, session) = groovesOf(draftOf(songGroove = "Funk", funkText), origin = GrooveOrigin.Library(funkFile, funkText))
        val before = session.draft.current
        grooves.delete(funkFile)
        assertEquals(listOf(funkFile), deletedFiles)
        assertEquals(before, session.draft.current)
    }

    @Test
    fun `a library name is free unless another groove has it in any case or it is reserved`() = runTest(UnconfinedTestDispatcher()) {
        val (grooves, _) = groovesOf(draftOf(songGroove = "Funk", funkText), origin = null)
        assertFalse(grooves.isLibraryNameFree("rock", exceptFileName = funkFile))
        assertFalse(grooves.isLibraryNameFree("none", exceptFileName = funkFile))
        assertFalse(grooves.isLibraryNameFree(" ", exceptFileName = funkFile))
        assertTrue(grooves.isLibraryNameFree("FUNK", exceptFileName = funkFile))
        assertTrue(grooves.isLibraryNameFree("Disco", exceptFileName = funkFile))
    }

    private fun grooveBlock(name: String, track: String) =
        "{x_campfire_start_of_groove: label=\"$name\" time=\"4/4\"}\n{x_campfire_track: $track}\n{x_campfire_end_of_groove}"

    private fun groove(fileName: String, name: String, text: String) = Groove(fileName = fileName, name = name, text = text, size = text.length.toLong())

    private fun draftOf(songGroove: String, vararg blocks: String, sectionGroove: String? = null) = (
        listOf("{x_campfire_groove: $songGroove}") + blocks +
            listOf("{start_of_grid: label=\"Verse\"}", "| C . . . |", "{end_of_grid}") +
            listOfNotNull("{start_of_grid: label=\"Chorus\"}", sectionGroove?.let { "{x_campfire_groove: $it}" }, "| G . . . |", "{end_of_grid}")
        ).joinToString("\n")

    private fun TestScope.groovesOf(opened: String, origin: GrooveOrigin?): Pair<BackingGrooves, BackingSession> {
        val session = BackingSession(
            draft = BackingDraft(
                scope = backgroundScope,
                loadStored = { StoredBackingDraft(text = opened, origin = origin) },
                storedWrite = {},
                readBuiltInStyle = { null },
                namesKey = false,
            ),
            player = BackingPlayer(
                scope = backgroundScope,
                metronome = RecordingMetronome(),
                userPreferences = MutableStateFlow(testPreferences()),
                mixer = MutableStateFlow(BackingMixer()),
                clickPattern = { MetronomePattern(bpm = 100) },
                isClickOfItsOwn = { true },
                beatLevelsOf = { it.defaultBeatLevels() },
                arrangingDispatcher = UnconfinedTestDispatcher(testScheduler),
                arrange = ::backingLoopOf,
                onNothingToPlay = {},
            ),
        )
        val grooves = BackingGrooves(
            scope = backgroundScope,
            session = session,
            songs = MutableStateFlow(emptyMap<String, Song>()),
            useCases = useCases(),
            messageSink = MessageSink(backgroundScope),
            openSong = {},
            normalizeForSearch = { it.lowercase() },
            isLibraryReadOnly = MutableStateFlow(false),
        )
        backgroundScope.launch { grooves.grooves.collect {} }
        return grooves to session
    }

    private fun useCases() = LibraryUseCases(
        getScreenData = object : GetScreenDataUseCase {
            override fun invoke(songFilter: Flow<SongFilter>) = error("Not used")
        },
        loadScreenData = object : LoadScreenDataUseCase {
            override suspend fun invoke(isRescan: Boolean) = error("Not used")
        },
        getGrooves = object : GetGroovesUseCase {
            override fun invoke() = flowOf<DataState<List<Groove>>>(DataState.Idle(library))
        },
        getBackingDraft = object : GetBackingDraftUseCase {
            override suspend fun invoke() = error("Not used")
        },
        saveBackingDraft = object : SaveBackingDraftUseCase {
            override suspend fun invoke(draft: StoredBackingDraft?) = error("Not used")
        },
        getGroove = object : GetGrooveUseCase {
            override suspend fun invoke(fileName: String) = error("Not used")
        },
        saveGroove = object : SaveGrooveUseCase {
            override suspend fun invoke(style: BackingStyle, fileName: String?, expectedText: String?) = error("Not used")
        },
        renameGroove = object : RenameGrooveUseCase {
            override suspend fun invoke(fileName: String, name: String): Groove? {
                renamedFiles += fileName to name
                val old = library.firstOrNull { it.fileName == fileName } ?: return null
                return groove("$name.cho", name, old.text.replace("label=\"${old.name}\"", "label=\"$name\""))
            }
        },
        deleteGroove = object : DeleteGrooveUseCase {
            override suspend fun invoke(fileName: String) {
                deletedFiles += fileName
            }
        },
        createSongFromText = object : CreateSongFromTextUseCase {
            override suspend fun invoke(text: String) = error("Not used")
        },
    )
}
