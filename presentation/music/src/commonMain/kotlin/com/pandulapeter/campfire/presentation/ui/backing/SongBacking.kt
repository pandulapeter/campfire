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
import com.pandulapeter.campfire.chordpro.grid.ChordProChartFromChords
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.NewGridSection
import com.pandulapeter.campfire.chordpro.grid.SungSection
import com.pandulapeter.campfire.data.model.groove.StoredBackingDraft
import com.pandulapeter.campfire.data.model.groove.StoredSongBacking
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeController
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.navigation.Navigator
import com.pandulapeter.campfire.presentation.ui.playing.EffectiveTempo
import com.pandulapeter.campfire.presentation.ui.playing.PlayingOverrides
import com.pandulapeter.campfire.presentation.ui.state.LibraryUseCases
import com.pandulapeter.campfire.presentation.ui.state.PendingWrites
import com.pandulapeter.campfire.presentation.ui.state.asState
import com.pandulapeter.campfire.presentation.ui.state.songText.SongTextStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/**
 * Edit backing: the Backing screen on a song's own text ([CampfireDestination.EditBacking]). Its working text is the
 * song's whole file ([SongBackingText.openedTextOf]), edited by a [BackingDraft] of its own that names no key and played
 * at the song's tempo on this device ([tempo], `ui/playing`'s library override, which writes nothing into the file). It is
 * kept in a slot of its own (`SaveSongBackingUseCase`) so that it survives a restart, never in the groovebox's, and
 * written into the song only by [save], over the text the file held when it opened ([EditedSongBacking.fileText]),
 * asking first where the file changed meanwhile ([isChangedOnDisk]).
 *
 * One song at a time: opened by the screen as it is shown ([open]), let go of once no Edit backing is on the back stack,
 * its slot cleared with it unless something is still unsaved, which the next launch reopens ([startRecovery]), and at
 * once where the song is deleted ([forgetDeletedSong]). A song with chords but no grid is offered Chart from chords as
 * it opens ([chartFromChords]).
 *
 * @param builtIns The built-in styles, read once (`BackingGrooves.builtIns`).
 */
class SongBacking(
    private val scope: CoroutineScope,
    private val navigator: Navigator,
    private val metronomeController: MetronomeController,
    private val songTextStore: SongTextStore,
    private val overrides: PlayingOverrides,
    private val dialogHost: DialogHost,
    private val messageSink: MessageSink,
    private val useCases: LibraryUseCases,
    private val builtIns: suspend () -> List<Pair<String, BackingStyle>>,
    pendingWrites: PendingWrites,
) {
    /** What the slot is written with, once an edit holds still and on the way out; none clears it. */
    private class Slot(val stored: StoredSongBacking?)

    private val slotWrite = pendingWrites.write<Slot> { useCases.saveSongBacking(it.stored) }

    /** The grooves of a song's sections, picked on song details rather than here and written into the file at once. */
    val sectionGrooves = SongSectionGrooves(messageSink = messageSink, songTextStore = songTextStore)

    private val _edited = MutableStateFlow<EditedSongBacking?>(null)

    /** The song Edit backing is open on, null until its text is read and once it is left. */
    val edited: StateFlow<EditedSongBacking?> = _edited.asStateFlow()

    /** Whether the working text differs from what Edit backing opened on, or last saved. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val isUnsaved = _edited.flatMapLatest { edited ->
        edited?.session?.draft?.text?.map { it != null && it != edited.openedText } ?: flowOf(false)
    }.asState(scope, false)

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val changedOnDisk = MutableStateFlow<ChangedOnDisk?>(null)

    /** Whether Save found the song's file changed since Edit backing opened it, and asks before writing over it. */
    val isChangedOnDisk = changedOnDisk.map { it != null }.asState(scope, false)

    /** The tempo the song plays at on this device, which Edit backing plays and steps without writing it into the file. */
    val tempo: StateFlow<EffectiveTempo?> = combine(_edited, overrides.tempos) { edited, _ ->
        edited?.let { overrides.effectiveTempoOf(songFileName = it.fileName, setlistFileName = null) }
    }.asState(scope, null)

    private val _chartFromChords = MutableStateFlow<List<SungSection>?>(null)

    /**
     * The sections a song with chords but no grid is sung in, which Chart from chords offers as Edit backing opens on its
     * file ([createChart], [skipChart]), null once answered and where it is not offered: a song with a grid, or none
     * with a chord, and a working text reopened, which has its chart already.
     */
    val chartFromChords: StateFlow<List<SungSection>?> = _chartFromChords.asStateFlow()

    /** The song being opened, so that a second composition of the screen does not read it again. */
    private var opening: String? = null

    /** What Save was answered with where the file changed: whether Edit backing is left once it is written. */
    private class ChangedOnDisk(val isLeaving: Boolean)

    /** Opens Edit backing on [fileName], from its song's details. */
    fun edit(fileName: String) {
        println("Edit backing opened")
        navigator.updateBackStack { add(CampfireDestination.EditBacking(songFileName = fileName)) }
    }

    /**
     * Reads the song Edit backing is shown on, where it is not open on it already: its working text left by an earlier
     * run where that holds something unsaved, else the song's file, a section labelled [sectionLabel] added where it has
     * no grid. The song's file is read rather than the text on screen, since Save expects the file to hold it.
     */
    fun open(fileName: String, sectionLabel: String?) {
        if (_edited.value?.fileName == fileName || opening == fileName) return
        opening = fileName
        scope.launch {
            try {
                val stored = loadStored()?.takeIf { it.fileName == fileName && it.text != it.openedText }
                var sung: List<SungSection>? = null
                val start = stored ?: songTextStore.readSongText(fileName)?.let { fileText ->
                    sung = sungSectionsWithoutGridOf(fileText)
                    val opened = SongBackingText.openedTextOf(fileText, builtIns(), SongBackingText.startingChartOf(sectionLabel))
                    StoredSongBacking(fileName = fileName, fileText = fileText, openedText = opened, text = opened)
                }
                if (start == null || navigator.backStack.none { it is CampfireDestination.EditBacking && it.songFileName == fileName }) return@launch
                val draft = BackingDraft(
                    scope = scope,
                    loadStored = { StoredBackingDraft(text = start.text, origin = null) },
                    storedWrite = { written -> _edited.value?.let { slotWrite.set(Slot(it.storedWith(written.text))) } },
                    readBuiltInStyle = BuiltInBackingStyles::read,
                    namesKey = false,
                )
                val session = BackingSession(draft = draft, player = metronomeController.backingPlayer, played = ::played)
                _edited.value = EditedSongBacking(fileName = fileName, fileText = start.fileText, openedText = start.openedText, session = session)
                metronomeController.songBackingSession = session
                _chartFromChords.value = sung?.takeIf { it.isNotEmpty() }?.also { println("Chart from chords offered") }
            } finally {
                if (opening == fileName) opening = null
            }
        }
    }

    /** The sections of a song holding [text] that Chart from chords offers: none where it has a grid already. */
    private fun sungSectionsWithoutGridOf(text: String) =
        if (ChordProGridSections.sectionsOf(text).isEmpty()) ChordProChartFromChords.sungSectionsOf(BackingDraftReading(text).song) else null

    /**
     * Chart from chords' Create: [chart] above the song's first section in place of the empty Verse Edit backing opened
     * with, the song's style as it opened ([SongBackingText.openedTextOf]); or, where [sungBy] names the sections (by their
     * index among the sheet's) each grid is sung over, the grids hidden, each before the first of its sections
     * ([SongBackingText.openedTextWithHiddenChart]). One undo step, written into the file only by Save. [barsPerChord]
     * only names the sheet's choice in the breadcrumb.
     */
    fun createChart(chart: List<NewGridSection>, sungBy: List<List<Int>>?, barsPerChord: Int) {
        val edited = _edited.value ?: return
        if (_chartFromChords.value == null || chart.isEmpty()) return
        val sections = _chartFromChords.value.orEmpty()
        _chartFromChords.value = null
        println(
            if (sungBy == null) {
                "Chart from chords created shown: ${chart.size} sections, $barsPerChord bars per chord"
            } else {
                "Chart from chords created hidden: ${chart.size} grids, ${sungBy.sumOf { it.size }} sections, $barsPerChord bars per chord"
            },
        )
        scope.launch {
            val text = sungBy?.let { SongBackingText.openedTextWithHiddenChart(edited.fileText, builtIns(), sections, chart, it) }
                ?: SongBackingText.openedTextOf(edited.fileText, builtIns(), chart)
            if (_edited.value?.session == edited.session) edited.session.draft.update { text }?.let(edited.session::heard)
        }
    }

    /** Chart from chords put away without Create: the song stays on the empty Verse it opened with. */
    fun skipChart() {
        if (_chartFromChords.value == null) return
        println("Chart from chords skipped")
        _chartFromChords.value = null
    }

    /** What the player hears of [text]: the song at its tempo on this device, which the file never holds. */
    private fun played(text: String) = _edited.value?.let { edited ->
        BackingDraftText.withTempo(text, overrides.effectiveTempoOf(songFileName = edited.fileName, setlistFileName = null).bpm)
    } ?: text

    /** Sets the song's tempo on this device, as song details' Tempo sheet does, outside any setlist; the file keeps its own. */
    fun setTempo(bpm: Int) = _edited.value?.let { overrides.setTempo(songFileName = it.fileName, setlistFileName = null, bpm = bpm) }

    /** Puts the song back at the tempo its file names, the device's override dropped. */
    fun resetTempo() = _edited.value?.let { overrides.resetTempo(songFileName = it.fileName, setlistFileName = null) }

    /**
     * Writes the working text into the song ([SongBackingText.savedTextOf]), only where the file still holds what Edit
     * backing opened on ([isOverwriting] aside): otherwise it asks first ([isChangedOnDisk]). Edit backing stays open
     * unless [isLeaving], the unsaved changes question's Save.
     */
    fun save(isLeaving: Boolean = false, isOverwriting: Boolean = false) {
        val edited = _edited.value ?: return
        val working = edited.session.draft.current ?: return
        if (_isSaving.value) return
        _isSaving.value = true
        messageSink.launchLibraryChange("save a song's backing") {
            try {
                val written = SongBackingText.savedTextOf(working, builtIns())
                val isWritten = withContext(NonCancellable) {
                    songTextStore.songWriteMutex.withLock {
                        songTextStore.writeSongContent(fileName = edited.fileName, text = written, expectedText = edited.fileText.takeUnless { isOverwriting })
                    }
                }
                if (isWritten) {
                    println(if (isOverwriting) "Edit backing saved over a changed file" else "Edit backing saved")
                    _edited.value = _edited.value?.takeIf { it.session == edited.session }?.copy(fileText = written, openedText = working)
                    slotWrite.set(Slot(null))
                    messageSink.sendMessage(Message.SongBackingSaved)
                    if (isLeaving) navigator.popBackStack()
                } else {
                    println("Edit backing found its song changed")
                    changedOnDisk.value = ChangedOnDisk(isLeaving = isLeaving)
                }
            } finally {
                _isSaving.value = false
            }
        }
    }

    /** The changed file question's Save over it: the working text written over whatever the file holds now. */
    fun saveOverChangedFile() {
        val question = changedOnDisk.value ?: return
        println("Edit backing's changed file question answered: save over it")
        changedOnDisk.value = null
        save(isLeaving = question.isLeaving, isOverwriting = true)
    }

    /** The changed file question's Cancel: nothing written, Edit backing kept open with the working text. */
    fun keepEditing() {
        if (changedOnDisk.value == null) return
        println("Edit backing's changed file question answered: cancel")
        changedOnDisk.value = null
    }

    /** What a way back from [top] asks first: [DialogType.UnsavedBackingChanges] where Edit backing holds an unsaved edit. */
    fun unsavedChangesQuestion(top: CampfireDestination?) = DialogType.UnsavedBackingChanges.takeIf {
        top is CampfireDestination.EditBacking && isUnsaved.value
    }

    /** The unsaved changes question's Save. */
    fun saveAndLeave() {
        println("Edit backing's unsaved changes question answered: save")
        dialogHost.dismissDialog()
        save(isLeaving = true)
    }

    /** The unsaved changes question's Discard: the song left as it is, the working text and its slot gone. */
    fun discardAndLeave() {
        println("Edit backing discarded")
        dialogHost.dismissDialog()
        slotWrite.set(Slot(null))
        letGo()
        navigator.popBackStack()
    }

    /** The unsaved changes question's Cancel. */
    fun cancelLeaving() {
        println("Edit backing's unsaved changes question answered: cancel")
        dialogHost.dismissDialog()
    }

    /**
     * Lets go of Edit backing open on [fileName], a song just deleted, its working text dropped with it rather than kept
     * for the next launch, which would find no song to reopen it over; before the screens showing it are closed.
     */
    fun forgetDeletedSong(fileName: String) {
        if (_edited.value?.fileName != fileName) return
        println("Edit backing's song deleted: working text dropped")
        slotWrite.set(Slot(null))
        letGo()
    }

    private fun letGo() {
        _edited.value = null
        _chartFromChords.value = null
        metronomeController.songBackingSession = null
    }

    /** Follows the song's file renamed from [from] to [to] (`SongFilesController`), keeping Edit backing open on it. */
    fun followSongRename(from: String, to: String) {
        val edited = _edited.value?.takeIf { it.fileName == from } ?: return
        _edited.value = edited.copy(fileName = to)
        edited.session.draft.current?.let { text -> if (text != edited.openedText) slotWrite.set(Slot(edited.copy(fileName = to).storedWith(text))) }
    }

    /**
     * Reopens Edit backing over its song's details on the working text a previous run left unsaved, where the editor's
     * draft was not reopened ([editorDraftRecovery]), whose screen would otherwise go under it, and the song is still
     * there; a working text with nothing unsaved, or whose song is gone, is let go of.
     */
    fun startRecovery(editorDraftRecovery: Deferred<Boolean>) = scope.launch {
        if (editorDraftRecovery.await()) return@launch
        val stored = loadStored() ?: return@launch
        if (navigator.backStack.any { it is CampfireDestination.EditBacking }) return@launch
        if (stored.text == stored.openedText || songTextStore.readSongText(stored.fileName) == null) {
            useCases.saveSongBacking(null)
            return@launch
        }
        println("Edit backing restored")
        navigator.updateBackStack {
            if (!navigator.isSongShownOnTop(stored.fileName)) {
                add(CampfireDestination.SongDetails(songFileNames = listOf(stored.fileName), setlistFileName = null, initialIndex = 0))
            }
            add(CampfireDestination.EditBacking(songFileName = stored.fileName))
        }
        messageSink.sendMessage(Message.EditorDraftRestored)
    }

    private suspend fun loadStored() = try {
        useCases.getSongBacking()
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        println("Could not read Edit backing's working text: ${exception::class.simpleName}")
        null
    }

    /** Lets go of the song once no Edit backing is on [stack], its slot cleared unless it holds something unsaved. */
    private fun onBackStackChanged(stack: List<CampfireDestination>) {
        if (stack.any { it is CampfireDestination.EditBacking }) return
        if (_edited.value == null) return
        if (!isUnsaved.value) slotWrite.set(Slot(null))
        letGo()
    }

    /** Hands a tempo stepped on this device to the backing playing, from the next beat. */
    private fun startFollowingTempo() = scope.launch {
        tempo.collect {
            val session = _edited.value?.session ?: return@collect
            if (navigator.backStack.lastOrNull() is CampfireDestination.EditBacking) session.draft.settled.value?.let(session::heard)
        }
    }

    init {
        navigator.addOnBackStackChanged { _, stack -> onBackStackChanged(stack) }
        startFollowingTempo()
    }
}
