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
import com.pandulapeter.campfire.data.model.style.LibraryStyle
import com.pandulapeter.campfire.data.model.style.StyleOrigin
import com.pandulapeter.campfire.data.model.style.StoredBackingDraft
import com.pandulapeter.campfire.data.model.preferences.BackingMixer
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.domain.api.backing.GetBackingDraftUseCase
import com.pandulapeter.campfire.domain.api.backing.SaveBackingDraftUseCase
import com.pandulapeter.campfire.domain.api.preferences.GetUserPreferencesUseCase
import com.pandulapeter.campfire.domain.api.styles.DeleteStyleUseCase
import com.pandulapeter.campfire.domain.api.styles.GetStyleUseCase
import com.pandulapeter.campfire.domain.api.styles.GetStylesUseCase
import com.pandulapeter.campfire.domain.api.styles.RenameStyleUseCase
import com.pandulapeter.campfire.domain.api.styles.SaveStyleUseCase
import com.pandulapeter.campfire.domain.api.library.GetScreenDataUseCase
import com.pandulapeter.campfire.domain.api.library.LoadScreenDataUseCase
import com.pandulapeter.campfire.domain.api.library.SongFilter
import com.pandulapeter.campfire.domain.api.songs.CreateSongFromTextUseCase
import com.pandulapeter.campfire.domain.api.songs.GetSungLyricsUseCase
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.metronome.ClickDecisions
import com.pandulapeter.campfire.presentation.ui.metronome.RecordingMetronome
import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import com.pandulapeter.campfire.presentation.ui.rendering.testSongRenderer
import com.pandulapeter.campfire.presentation.ui.state.LibraryUseCases
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BackingStylesTest {

    private val metronome = RecordingMetronome()

    private val funkFile = "Funk.cho"
    private val funkText = styleBlock("Funk", "kick: x . x .")
    private val rockText = styleBlock("Rock", "kick: x x x x")
    private val library = listOf(libraryStyle(funkFile, "Funk", funkText), libraryStyle("Rock.cho", "Rock", rockText))
    private val renamedFiles = mutableListOf<Pair<String, String>>()
    private val deletedFiles = mutableListOf<String>()
    private val storedDrafts = mutableListOf<StoredBackingDraft>()

    @Test
    fun `a rename of the draft’s own style renames it in the draft and moves its origin to the renamed file in one undo step`() = runTest(UnconfinedTestDispatcher()) {
        val (styles, session) = stylesOf(draftOf(songStyle = "Funk", funkText), origin = StyleOrigin.Library(funkFile, funkText))
        // An edit of the tracks not saved yet, which the rename keeps.
        session.draft.update { it.replace("kick: x . x .", "kick: x x . .") }
        styles.rename(funkFile, "Disco")
        val text = session.draft.current.orEmpty()
        assertTrue("label=\"Disco\"" in text && "{x_campfire_style: Disco}" in text && "kick: x x . ." in text, text)
        assertEquals(listOf(funkFile to "Disco"), renamedFiles)
        assertEquals("Disco.cho", (session.draft.originOf(null) as? StyleOrigin.Library)?.fileName)
        session.draft.undo()
        assertTrue("label=\"Funk\"" in session.draft.current.orEmpty())
        assertTrue("kick: x x . ." in session.draft.current.orEmpty())
    }

    @Test
    fun `a section’s style from the renamed file follows the rename`() = runTest(UnconfinedTestDispatcher()) {
        val (styles, session) = stylesOf(draftOf(songStyle = "Rock", rockText, funkText, sectionStyle = "Funk"), origin = null)
        session.draft.saved(StyleOrigin.Library(funkFile, funkText), styleName = "Funk")
        styles.rename(funkFile, "Disco")
        val text = session.draft.current.orEmpty()
        assertTrue("label=\"Disco\"" in text && "{x_campfire_style: Disco}" in text && "label=\"Rock\"" in text, text)
        assertEquals("Disco.cho", (session.draft.originOf("Disco") as? StyleOrigin.Library)?.fileName)
    }

    @Test
    fun `a rename to a name another style of the draft has leaves the draft alone`() = runTest(UnconfinedTestDispatcher()) {
        val (styles, session) = stylesOf(draftOf(songStyle = "Rock", rockText, funkText, sectionStyle = "Funk"), origin = null)
        session.draft.saved(StyleOrigin.Library(funkFile, funkText), styleName = "Funk")
        val before = session.draft.current
        styles.rename(funkFile, "Rock")
        assertEquals(before, session.draft.current)
        assertEquals(listOf(funkFile to "Rock"), renamedFiles)
    }

    @Test
    fun `a rename of another library style leaves the draft alone`() = runTest(UnconfinedTestDispatcher()) {
        val (styles, session) = stylesOf(draftOf(songStyle = "Funk", funkText), origin = StyleOrigin.Library(funkFile, funkText))
        val before = session.draft.current
        styles.rename("Rock.cho", "Disco")
        assertEquals(before, session.draft.current)
    }

    @Test
    fun `a delete removes the file and leaves the draft playing its style`() = runTest(UnconfinedTestDispatcher()) {
        val (styles, session) = stylesOf(draftOf(songStyle = "Funk", funkText), origin = StyleOrigin.Library(funkFile, funkText))
        val before = session.draft.current
        styles.delete(funkFile)
        assertEquals(listOf(funkFile), deletedFiles)
        assertEquals(before, session.draft.current)
    }

    @Test
    fun `a library name is free unless another style has it in any case or it is reserved`() = runTest(UnconfinedTestDispatcher()) {
        val (styles, _) = stylesOf(draftOf(songStyle = "Funk", funkText), origin = null)
        assertFalse(styles.isLibraryNameFree("rock", exceptFileName = funkFile))
        assertFalse(styles.isLibraryNameFree("none", exceptFileName = funkFile))
        assertFalse(styles.isLibraryNameFree(" ", exceptFileName = funkFile))
        assertTrue(styles.isLibraryNameFree("FUNK", exceptFileName = funkFile))
        assertTrue(styles.isLibraryNameFree("Disco", exceptFileName = funkFile))
    }

    @Test
    fun `a chart is the player’s own until another is taken and again once that is changed`() = runTest(UnconfinedTestDispatcher()) {
        val (styles, session) = stylesOf(draftOf(songStyle = "Funk", funkText), origin = null)
        assertTrue(styles.isChartEdited())
        val song = chartSongOf(fileName = "song.cho", title = "Song", artist = "", chart = "{tempo: 90}\n{start_of_grid: Riff}\n| E . . . |\n{end_of_grid}")
        styles.takeChart(song, sections = setOf(0), isProgression = false)
        assertFalse(styles.isChartEdited())
        val stored = storedDrafts.last()
        val (restarted, _) = stylesOf(stored.text, origin = stored.origin, takenChart = stored.takenChart)
        assertFalse(restarted.isChartEdited())
        session.draft.update { it.replace("| E . . . |", "| A . . . |") }
        assertTrue(styles.isChartEdited())
    }

    @Test
    fun `a chart just taken is the player’s own once a section plays a style of its own`() = runTest(UnconfinedTestDispatcher()) {
        val (styles, session) = stylesOf(draftOf(songStyle = "Funk", funkText), origin = null)
        val song = chartSongOf(fileName = "song.cho", title = "Song", artist = "", chart = "{start_of_grid: Riff}\n| E . . . |\n{end_of_grid}")
        styles.takeChart(song, sections = setOf(0), isProgression = false)
        val taken = session.draft.current.orEmpty()
        fun playInSection(styleName: String, block: String) =
            session.draft.update { "$block\n" + taken.replace("| E . . . |", "{x_campfire_style: $styleName}\n| E . . . |") }
        // Read on another thread, and until then any style may be the player’s own.
        styles.choices.first { !it?.yours.isNullOrEmpty() }
        playInSection("Rock", rockText)
        assertFalse(styles.isChartEdited())
        playInSection("Disco", styleBlock("Disco", "kick: x x . x"))
        assertTrue(styles.isChartEdited())
    }

    private fun styleBlock(name: String, track: String) =
        "{x_campfire_start_of_style: label=\"$name\" time=\"4/4\"}\n{x_campfire_track: $track}\n{x_campfire_end_of_style}"

    private fun libraryStyle(fileName: String, name: String, text: String) = LibraryStyle(fileName = fileName, name = name, text = text, size = text.length.toLong())

    private fun draftOf(songStyle: String, vararg blocks: String, sectionStyle: String? = null) = (
        listOf("{x_campfire_style: $songStyle}") + blocks +
            listOf("{start_of_grid: label=\"Verse\"}", "| C . . . |", "{end_of_grid}") +
            listOfNotNull("{start_of_grid: label=\"Chorus\"}", sectionStyle?.let { "{x_campfire_style: $it}" }, "| G . . . |", "{end_of_grid}")
        ).joinToString("\n")

    private fun TestScope.stylesOf(opened: String, origin: StyleOrigin?, takenChart: String? = null): Pair<BackingStyles, BackingSession> {
        val session = BackingSession(
            draft = BackingDraft(
                scope = backgroundScope,
                loadStored = { StoredBackingDraft(text = opened, origin = origin, takenChart = takenChart) },
                storedWrite = { storedDrafts += it },
                readBuiltInStyle = { null },
                namesKey = false,
            ),
            player = BackingPlayer(
                scope = backgroundScope,
                metronome = metronome,
                clickDecisions = ClickDecisions(backgroundScope, metronome),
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
        val styles = BackingStyles(
            scope = backgroundScope,
            session = session,
            songs = MutableStateFlow(emptyMap<String, Song>()),
            useCases = useCases(),
            messageSink = MessageSink(backgroundScope),
            openSong = {},
            songRenderer = testSongRenderer(),
            isReadOnly = MutableStateFlow(false),
        )
        backgroundScope.launch { styles.styles.collect {} }
        return styles to session
    }

    private fun useCases() = LibraryUseCases(
        getScreenData = object : GetScreenDataUseCase {
            override fun invoke(songFilter: Flow<SongFilter>) = error("Not used")
        },
        loadScreenData = object : LoadScreenDataUseCase {
            override suspend fun invoke(isRescan: Boolean) = error("Not used")
        },
        getStyles = object : GetStylesUseCase {
            override fun invoke() = flowOf<DataState<List<LibraryStyle>>>(DataState.Idle(library))
        },
        getBackingDraft = object : GetBackingDraftUseCase {
            override suspend fun invoke() = error("Not used")
        },
        saveBackingDraft = object : SaveBackingDraftUseCase {
            override suspend fun invoke(draft: StoredBackingDraft?) = error("Not used")
        },
        getStyle = object : GetStyleUseCase {
            override suspend fun invoke(fileName: String) = error("Not used")
        },
        saveStyle = object : SaveStyleUseCase {
            override suspend fun invoke(style: BackingStyle, fileName: String?, expectedText: String?) = error("Not used")
        },
        renameStyle = object : RenameStyleUseCase {
            override suspend fun invoke(fileName: String, name: String): LibraryStyle? {
                renamedFiles += fileName to name
                val old = library.firstOrNull { it.fileName == fileName } ?: return null
                return libraryStyle("$name.cho", name, old.text.replace("label=\"${old.name}\"", "label=\"$name\""))
            }
        },
        deleteStyle = object : DeleteStyleUseCase {
            override suspend fun invoke(fileName: String) {
                deletedFiles += fileName
            }
        },
        createSongFromText = object : CreateSongFromTextUseCase {
            override suspend fun invoke(text: String) = error("Not used")
        },
        getSungLyrics = object : GetSungLyricsUseCase {
            override fun invoke(fileNames: List<String>, instrument: UserPreferences.Instrument) = error("Not used")
        },
        getUserPreferences = object : GetUserPreferencesUseCase {
            override fun invoke() = error("Not used")
        },
    )
}
