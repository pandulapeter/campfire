/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields
import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.model.importing.ImportConflictResolution
import com.pandulapeter.campfire.data.model.importing.ImportEntryKey
import com.pandulapeter.campfire.data.model.importing.ImportPlan
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.repository.api.SetlistRepository
import com.pandulapeter.campfire.data.repository.api.SongRepository
import com.pandulapeter.campfire.data.source.local.api.EditorDraftLocalSource
import com.pandulapeter.campfire.data.source.local.api.RecentlyDeletedLocalSource
import com.pandulapeter.campfire.data.source.local.api.SetlistLocalSource
import com.pandulapeter.campfire.data.source.local.api.UserPreferencesLocalSource
import com.pandulapeter.campfire.presentation.ui.CampfireViewModel
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.SongEditTarget
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.playing.SEMITONES_PER_OCTAVE
import com.pandulapeter.campfire.presentation.ui.playing.SongSavePart
import com.pandulapeter.campfire.presentation.ui.playing.wrapTransposition
import com.pandulapeter.campfire.presentation.ui.songView.firstSection.pickKeyChoice
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportReport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.io.File

/**
 * One run of [steps] over the app's own view model and a library folder on disk, whose songs' titles all make one of a
 * few file names, against the library the user was promised ([NameModel]). Each step is made by what the screens call,
 * walked to from wherever the last one left the app, and often before what that one started is done.
 *
 * @param counts How often each action took effect, and each outcome compared.
 * @param longestWaitMillis How long what is under way may take before the app is held to be wrong.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class NameSimulation(private val steps: List<NameStep>, private val counts: MutableMap<String, Int>, private val longestWaitMillis: Long) {
    private val main = VirtualMain()
    private val model = NameModel()
    private val trail = mutableListOf<String>()
    private lateinit var app: HeadlessApp
    private lateinit var scope: CoroutineScope
    private val viewModel: CampfireViewModel get() = app.viewModel
    private val navigator get() = viewModel.navigator
    private val top get() = navigator.backStack.last()
    private val songsFolder get() = File(app.dataDirectory, "library/songs")
    private var lastVersion = 0
    private var refreshing: Job? = null
    private var savedTempos = 0
    private var isSavingToSong = false

    private var arePlaysWaiting = false
    private var isCreating = false

    /** By their keys, every editor of the back stack: a song imported over one may be opened in another. */
    private val editors = mutableMapOf<String, EditorScreen>()
    private val editor get() = (top as? CampfireDestination.SongEditor)?.let { editors[it.contentKey] }
    private val openEditors get() = navigator.backStack.filterIsInstance<CampfireDestination.SongEditor>()

    /** The editors under another screen, whose files change without them. */
    private val coveredEditors get() = openEditors - listOfNotNull(top as? CampfireDestination.SongEditor)
    private val editorKey get() = (top as CampfireDestination.SongEditor).contentKey

    /** By the same keys, what the system kept of the editors not drawn yet since it ended the process. */
    private val savedEditors = mutableMapOf<String, Any>()

    /**
     * By the same keys, the texts of the editors that have not been shown the text of their file since the process ended: what
     * the file came to hold while they were covered is theirs only once they are.
     */
    private val textsSaved = mutableMapOf<String, SongText>()

    /** What was typed and neither saved nor thrown away, and the text in the file it was typed over (null for none). */
    private var unsaved: SongText? = null
    private var typedOver: SongText? = null
    private var typedIn: String? = null

    /** False where [unsaved] is only what the file held until a sync run took it, which may be left without a question. */
    private var isTyped = false

    fun run() = main.use {
        val songs = List(3) { SongText(TITLES[it], nextVersion()) }
        val files = songs.mapIndexed { index, text -> NAMES[index] to text }.toMap()
        runHeadlessApp(main, songs = files.mapValues { it.value.written() }) {
            app = this
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
            files.forEach { (name, text) -> model.add(text, name) }
            try {
                steps.forEach { step ->
                    pass(step.waitMillis)
                    draw()
                    if (perform(step)) {
                        countOf(step.action.name)
                        trail += "$step"
                    }
                    draw()
                }
                settle()
                walkToLists(pick = 0)
                settle()
                pass(LONG_AFTER_MILLIS)
                settle()
            } catch (throwable: Throwable) {
                throw AssertionError("At ${trail.lastOrNull()}, ${main.scheduler.currentTime}$KIND_SEPARATOR${throwable.message}\n${trail.joinToString("\n")}", throwable)
            } finally {
                scope.cancel()
            }
        }
    }

    private fun countOf(name: String) = counts.merge(name, 1, Int::plus)

    private fun nextVersion() = ++lastVersion

    /** What the screens on top do by themselves. */
    private fun draw() {
        // The words of a song that is gone, let go of with its editor.
        while (viewModel.editorSession.reopening.setAside.value != null) viewModel.editorSession.reopening.delete()
        if (viewModel.dialogHost.visibleDialog.value is DialogType.SongPicker) viewModel.dialogHost.dismissDialog()
        val destination = top
        val openEditors = openEditors.map { it.contentKey }
        if (unsaved != null && typedIn !in openEditors) {
            check(!isTyped) { "the editor went, and what was typed in it with it" }
            unsaved = null
        }
        editors.filterKeys { it != (destination as? CampfireDestination.SongEditor)?.contentKey }.values.forEach(EditorScreen::leaveComposition)
        editors.keys.retainAll(openEditors)
        textsSaved.keys.retainAll(openEditors)
        when (destination) {
            is CampfireDestination.SongEditor -> {
                val screen = editors.getOrPut(destination.contentKey) { EditorScreen(app, scope, destination.contentKey, savedEditors.remove(destination.contentKey)) }
                screen.draw(destination)
                destination.entryKey?.let { if (it != destination.fileName) model.onRenameSeen(from = it, to = destination.fileName) }
                // What was typed is what the file has come to say, by an edit of it that was still on its way.
                if (unsaved != null && unsaved == model.songOf(destination.fileName)?.text && unsaved == screen.text?.let(SongText::of) && !viewModel.editorSession.hasUnsavedEditorText()) unsaved = null
                val isGone = model.isGone(destination.fileName) && !model.isAnyBeingRenamed && !isBeingDeleted(destination.fileName)
                if (unsaved == null && !isCreating && screen.field != null && isGone && viewModel.editorSession.hasUnsavedEditorText()) {
                    // Nothing was typed, but the field is now the only copy, or is about to be: an editor just uncovered has yet to take it.
                    noteUnsaved(textsSaved[destination.contentKey] ?: model.lastTextOf(destination.fileName), over = null, isTyped = false)
                }
                if (!isGone && screen.text?.let(SongText::of) == model.songOf(destination.fileName)?.text) textsSaved -= destination.contentKey
            }
            is CampfireDestination.SongDetails -> if (destination.importPreview == null) drawDetails(destination)
            else -> Unit
        }
    }

    private fun noteUnsaved(text: SongText, over: SongText?, isTyped: Boolean) {
        if (unsaved == null) typedOver = over
        unsaved = text
        typedIn = editorKey
        this.isTyped = isTyped
    }

    /** The details screen closes itself once none of its songs is there, and its pager rests on one that is. */
    private fun drawDetails(destination: CampfireDestination.SongDetails) {
        val lookup = viewModel.libraryState.songLookup.value
        val renamed = viewModel.songTextStore.songsBeingRenamed.value
        val songs = destination.songFileNames.filter { it in lookup.songsByFileName || it in renamed }
        if (songs.isEmpty()) {
            check(destination.songFileNames.none(model::isBeingRenamed)) { "the screen of a song closed because it was renamed" }
            return navigator.navigateBack()
        }
        val current = navigator.currentSongFileName(destination)
        if (current !in songs) navigator.onSongDetailsPageSettled(destination, songs.first())
        val shown = navigator.currentSongFileName(destination) ?: return
        if (shown !in viewModel.songTextStore.songTexts.value) viewModel.songTextStore.loadSongContent(shown)
    }

    private fun awaitDrawn(what: String, isDone: () -> Boolean) = app.awaitUntil(what, longestWaitMillis) {
        draw()
        isDone()
    }

    /** Leaves whatever is open, answering what it asks by [pick], until a list is on top. */
    private fun walkToLists(pick: Int) {
        while (navigator.backStack.size > 1) {
            when (val destination = top) {
                is CampfireDestination.SongEditor -> leaveEditor(isSaved = pick % 3 != 0)
                is CampfireDestination.ImportReport -> answerImport(pick)
                is CampfireDestination.SongDetails -> if (destination.importPreview == null) navigator.navigateBack() else answerImport(pick)
                else -> navigator.popBackStack()
            }
            draw()
        }
    }

    private fun leaveEditor(isSaved: Boolean) {
        val depth = navigator.backStack.size
        navigator.navigateBack()
        if (viewModel.dialogHost.visibleDialog.value == DialogType.UnsavedChanges) {
            // An editor uncovered a moment ago may only have been filled since, with the words of a file that is gone.
            if (unsaved == null) awaitDrawn("the editor shows its words") { editor?.field != null }
            if (isSaved) {
                // Of a song that a sync run put another file in the place of, under an editor nothing was typed in.
                if (unsaved == null && viewModel.editorSession.hasUnsavedEditorText()) noteUnsaved(SongText.of(checkNotNull(editor?.text)), over = null, isTyped = false)
                // Nobody answers before the editor under the question has taken the last words of a song that is gone.
                if (!isTyped && unsaved != null) awaitDrawn("the editor has its song's last words") { editor?.text?.let(SongText::of) == unsaved }
                openEditors.last().fileName.let { name -> File(songsFolder, name).takeIf { it.exists() }?.let { model.onWrittenOver(name, SongText.of(it.readText())) } }
                viewModel.editorSession.saveEditorChangesAndLeave()
                noteSaved()
            } else {
                unsaved = null
                viewModel.editorSession.leaveEditorWithoutSaving()
            }
        }
        awaitDrawn("the editor is left") { navigator.backStack.size < depth || top !is CampfireDestination.SongEditor }
    }

    /** What the editor holds is the file's from here on, and a text that came into the file under the typing has a file of its own. */
    private fun noteSaved() {
        val typed = unsaved ?: return
        val name = openEditors.last().fileName
        val song = model.songOf(name)
        if (song == null) {
            model.add(typed, name)
        } else {
            if (song.text != typedOver && song.text != typed) {
                model.add(song.text)
                countOf(OTHER_VERSION_KEPT)
            }
            song.text = typed
        }
        typedOver = typed
        unsaved = null
    }

    /** A song of the list, by [pick], that nothing is being done to; null where there is none. */
    private fun pickSong(pick: Int): HeldSong? {
        val listed = viewModel.libraryState.allSongs.value
        if (listed.isEmpty()) return null
        return model.songOf(listed[pick % listed.size].fileName)?.takeIf { it.fileName != null }
    }

    private fun listedSong(song: HeldSong) = viewModel.libraryState.songsByFileName.value[song.fileName]

    private fun openSong(pick: Int): HeldSong? {
        val open = top as? CampfireDestination.SongDetails
        if (open != null && open.importPreview == null && (pick % 2 == 0 || coveredEditors.isNotEmpty())) navigator.currentSongFileName(open)?.let(model::songOf)?.takeIf { it.fileName != null }?.let { return it }
        walkToLists(pick)
        val song = pickSong(pick / 2) ?: return null
        navigator.openSong(listedSong(song) ?: return null)
        draw()
        return song
    }

    /** Opens a song from a setlist that lists [fewest] or more, by [pick], answering whether there was one. */
    private fun openInSetlist(pick: Int, fewest: Int = 1): Boolean {
        walkToLists(pick)
        val listed = viewModel.setlistsController.setlistsWithSongs.value.setlists.filter { it.songs.size >= fewest }.ifEmpty { return false }.let { it[pick % it.size] }
        navigator.openSongInSetlist(listed, listed.songs[pick % listed.songs.size])
        draw()
        return true
    }

    private fun openSetlist(pick: Int) = model.setlists.filter { it.fileName != null }.let { if (it.isEmpty()) null else it[pick % it.size] }

    /** The editor on top with its text in the field, opened on a song where none is. */
    private fun openEditor(pick: Int): EditorScreen? {
        awaitSavedToSong()
        if (top !is CampfireDestination.SongEditor) {
            // A song just renamed is edited from its own screen, before the rename has ended.
            val renamed = (top as? CampfireDestination.SongDetails)?.takeIf { it.importPreview == null }?.let(navigator::currentSongFileName)?.takeIf(model::isBeingRenamed)
                // Once that has ended, the name may be the next song's, which the model has yet to read back.
                ?.also { if (it !in viewModel.songTextStore.songsBeingRenamed.value) settle() }?.takeIf(model::isBeingRenamed)
            if (renamed == null) openSong(pick) ?: return null
            val name = renamed ?: navigator.currentSongFileName(top as? CampfireDestination.SongDetails ?: return null) ?: return null
            // What is typed is known by the name of its song, which the model otherwise reads back only once all has settled.
            if (model.isGone(name)) return null
            if (renamed != null) countOf(EDITED_IN_RENAME)
            openEditorOver(name)
        }
        awaitDrawn("the editor shows its song") { editor?.field != null || top !is CampfireDestination.SongEditor }
        return editor?.takeIf { it.field != null && !isBeingDeleted((top as CampfireDestination.SongEditor).fileName) }
    }

    /** Whether the song [name] was deleted from its screen over its editor, which is about to close with it. */
    private fun isBeingDeleted(name: String) = model.isGone(name) && model.deletions.lastOrNull()?.name == name && isAnythingUnderWay()

    /** The editor of [name], in place of any covered one; what that holds of a song the app has seen go is set aside. */
    private fun openEditorOver(name: String) {
        if (coveredEditors.isNotEmpty()) countOf(EDITOR_OVER_EDITOR)
        val lastCopy = coveredEditors.singleOrNull()?.takeIf { model.isGone(it.fileName) && viewModel.editorSession.hasUnsavedEditorText() }?.let { model.lastTextOf(it.fileName) }
        viewModel.editorSession.openEditor(name)
        if (lastCopy != null) check(viewModel.editorSession.reopening.setAside.value?.text?.let(SongText::of) == lastCopy) { "the only copy of a song went with its editor" }
    }

    /** Opens a song from outside over the editor on top, which it answers whether it could: not over one with something unsaved. */
    private fun coverEditor(pick: Int): Boolean {
        openEditor(pick / 2)
        val covered = top as? CampfireDestination.SongEditor ?: return false
        if (viewModel.editorSession.hasUnsavedEditorText()) return false
        val name = (if (pick % 2 == 0) model.songOf(covered.fileName) else pickSong(pick / 2))?.fileName ?: return false
        navigator.openImportedSong(name)
        return true
    }

    /**
     * Presses the button of [form], which is up until the song is written and its editor open: without it, the song picker of
     * a setlist created a moment before could come up meanwhile, and nothing opens under that.
     */
    private fun createFrom(form: DialogType, create: () -> Unit) {
        viewModel.dialogHost.showDialog(form)
        isCreating = true
        create()
        awaitDrawn("the song's editor is open") { editor?.field != null }
        isCreating = false
        viewModel.dialogHost.dismissSheet(form)
    }

    private fun duplicate(pick: Int): Boolean {
        val song = openSong(pick)?.takeIf { it.text.version != null } ?: return false
        val title = TITLES[pick % TITLES.size].takeIf { it != song.text.title } ?: return false
        // The copy is of what the app has read, which a file that arrived this moment is not yet.
        awaitDrawn("what arrived is read") { refreshing?.isActive != true }
        val field = ChordProMetadataFields.Field.TITLE
        val listed = listedSong(song) ?: return false
        val offered = mapOf(field to song.text.title)
        createFrom(DialogType.DuplicateSong(listed, offered)) { viewModel.songFilesController.duplicateSong(listed, values = mapOf(field to title), offeredValues = offered) }
        model.add(song.text.copy(title = title), (top as CampfireDestination.SongEditor).fileName)
        // Two songs of the same words could not be told apart from here on.
        typeInto(checkNotNull(editor), SongText(title, nextVersion()))
        viewModel.editorSession.saveSongContent(editorKey, checkNotNull(editor?.text))
        noteSaved()
        return true
    }

    private fun typeInto(editor: EditorScreen, text: SongText) {
        noteUnsaved(text, over = SongText.of(checkNotNull(editor.text)), isTyped = true)
        editor.type(text.written())
    }

    /** Makes [step] where it can be made now, answering whether it was. */
    private fun perform(step: NameStep): Boolean {
        val pick = step.pick
        when (step.action) {
            NameAction.CREATE -> {
                walkToLists(pick)
                val title = TITLES[pick % TITLES.size]
                createFrom(DialogType.NewSong) { viewModel.songFilesController.createSong(mapOf(ChordProMetadataFields.Field.TITLE to title)) }
                model.add(SongText(title, version = null), (top as CampfireDestination.SongEditor).fileName)
            }
            NameAction.OPEN -> {
                walkToLists(pick)
                navigator.openSong(listedSong(pickSong(pick) ?: return false) ?: return false)
            }
            NameAction.OPEN_IN_SETLIST -> return openInSetlist(pick)
            NameAction.PAGE -> {
                if (((top as? CampfireDestination.SongDetails)?.songFileNames?.size ?: 0) < 2 && !openInSetlist(pick, fewest = 2)) return false
                val details = top as? CampfireDestination.SongDetails ?: return false
                navigator.onSongDetailsPageSettled(details, details.songFileNames[pick % details.songFileNames.size])
            }
            NameAction.EDIT -> if (top is CampfireDestination.SongEditor || openEditor(pick) == null) return false
            NameAction.TYPE -> {
                val editor = openEditor(pick) ?: return false
                val title = if (pick % 3 == 0) TITLES[pick / 3 % TITLES.size] else SongText.of(checkNotNull(editor.text)).title
                typeInto(editor, SongText(title, nextVersion()))
            }
            NameAction.RETITLE_IN_EDITOR -> {
                val editor = openEditor(pick) ?: return false
                val text = SongText.of(checkNotNull(editor.text))
                val title = TITLES[pick % TITLES.size].takeIf { it != text.title } ?: return false
                // Taken back while a save is still giving the file another, it counts as nothing to save, and the save stands.
                if (viewModel.editorSession.currentSaveJob?.isActive == true && title == viewModel.songTextStore.songTexts.value[(top as CampfireDestination.SongEditor).fileName]?.let(SongText::of)?.title) return false
                noteUnsaved(text.copy(title = title), over = text, isTyped = true)
                retitle(SongEditTarget.EditorDraft((top as CampfireDestination.SongEditor).fileName, editorKey), from = text.title, to = title)
                awaitDrawn("the editor has the title") { SongText.of(checkNotNull(editor.text)).title == title }
                // The title taken back to the file's leaves nothing to save.
                if (!viewModel.editorSession.hasUnsavedEditorText()) unsaved = null
            }
            NameAction.SAVE -> {
                val editor = editor?.takeIf { unsaved != null } ?: return false
                viewModel.editorSession.saveSongContent(editorKey, checkNotNull(editor.text))
                noteSaved()
            }
            NameAction.LEAVE -> when (top) {
                is CampfireDestination.SongEditor -> leaveEditor(isSaved = pick % 2 == 0)
                is CampfireDestination.SongDetails -> if (coveredEditors.isEmpty()) walkToLists(pick) else navigator.navigateBack()
                else -> return false
            }
            NameAction.COVER_EDITOR -> return coverEditor(pick)
            NameAction.DUPLICATE -> return duplicate(pick)
            NameAction.RETITLE -> return retitleFile(openSong(pick) ?: return false, pick)
            NameAction.RENAME_FILE -> return renameFile(openSong(pick) ?: return false, pick)
            NameAction.DELETE -> {
                val song = openSong(pick) ?: return false
                viewModel.songDeletionController.deleteSong(checkNotNull(song.fileName), song.text.title)
                model.delete(song)
            }
            NameAction.RESTORE -> {
                val deletion = model.deletions.filter { it.song.text.version != null }.ifEmpty { return false }.let { it[pick % it.size] }
                // The list of them is several screens from the editor, which has long written by then what was saved in it.
                awaitDrawn("what was saved is written") { viewModel.editorSession.currentSaveJob?.isActive != true }
                viewModel.recentlyDeletedController.restore(viewModel.recentlyDeletedController.items.value.entries.firstOrNull { it is RecentlyDeleted.Song && SongText.of(it.song.text) == deletion.song.text } ?: return false)
                model.restore(deletion)
            }
            else -> return performElse(step)
        }
        return true
    }

    private fun performElse(step: NameStep): Boolean {
        val pick = step.pick
        when (step.action) {
            NameAction.NEW_SETLIST -> {
                if (model.setlists.size == MOST_SETLISTS) return false
                walkToLists(pick)
                val description = "Set ${nextVersion()}"
                viewModel.setlistsController.createSetlist(SETLIST_TITLES[pick % SETLIST_TITLES.size], description, LocalDate(2026, 12, 30), isCountdownShown = false)
                model.setlists += HeldSetlist(description, fileName = null)
            }
            NameAction.RETITLE_SETLIST -> {
                val setlist = openSetlist(pick) ?: return false
                walkToLists(pick)
                // The form is filled in with what was last read of the setlist.
                awaitDrawn("the library is written") { !isAnythingUnderWay() }
                awaitPlaysWritten()
                val offered = viewModel.libraryState.setlists.value.firstOrNull { it.fileName == setlist.fileName } ?: return false
                val title = SETLIST_TITLES[pick / 3 % SETLIST_TITLES.size].takeIf { it != offered.title } ?: return false
                viewModel.setlistsController.editSetlist(offered, title, offered.description, checkNotNull(offered.date), isCountdownShown = false)
                setlist.fileName = null
            }
            NameAction.DELETE_SETLIST -> {
                val setlist = openSetlist(pick) ?: return false
                // Deleted while a song of it is, it is kept with that song still in it.
                awaitDrawn("the library is written") { !isAnythingUnderWay() }
                awaitPlaysWritten()
                viewModel.setlistDeletionController.deleteSetlist(checkNotNull(setlist.fileName), setlist.description)
                model.deleteSetlist(setlist)
                // A song deleted in the same moment remembers its place in it, which no new setlist of that name is given.
                awaitDrawn("the setlist is deleted") { !isAnythingUnderWay() }
            }
            NameAction.RESTORE_SETLIST -> {
                val setlist = model.deletedSetlists.ifEmpty { return false }.let { it[pick % it.size] }
                // A song of it still being deleted remembers its place in it or not, by which is quicker.
                awaitDrawn("the library is written") { !isAnythingUnderWay() }
                viewModel.recentlyDeletedController.restore(viewModel.recentlyDeletedController.items.value.entries.firstOrNull { it is RecentlyDeleted.Setlist && it.setlist.description == setlist.description } ?: return false)
                model.restoreSetlist(setlist)
                // Nor does one deleted in the same moment.
                awaitDrawn("the setlist is back") { !isAnythingUnderWay() }
            }
            NameAction.TICK -> {
                val setlist = openSetlist(pick) ?: return false
                val missing = List(NAMES.size) { pickSong(pick / 3 + it) }.firstOrNull { it != null && setlist.entryOf(it) == null }
                // One with too few to page between is given another before any is taken out.
                val song = missing?.takeIf { setlist.entries.size < 2 } ?: pickSong(pick / 3) ?: return false
                val entry = setlist.entryOf(song)
                awaitPlaysWritten()
                viewModel.setlistsController.setSetlistSong(checkNotNull(setlist.fileName), checkNotNull(song.fileName), isTicked = entry == null)
                if (entry == null) setlist.entries += HeldEntry(song, name = null, plays = song.plays.copy(midi = null)) else model.untick(setlist, entry)
                // It is put in as it plays by the time it is written, for which the virtual time does not wait.
                awaitDrawn("the setlist is written") { !isAnythingUnderWay() }
            }
            NameAction.SAVE_TO_SONG -> return saveToSong(pick)
            NameAction.SAVE_KEY_TO_SONG -> return saveKeyToSong(pick)
            NameAction.SYNC_MOVES_SETLIST -> return moveSetlistElsewhere(pick)
            NameAction.TEMPO, NameAction.CAPO, NameAction.TRANSPOSE, NameAction.PICK_KEY, NameAction.RESET, NameAction.MIDI -> return play(step)
            NameAction.SYNC_CHANGES -> {
                settle()
                val song = pickSyncedSong(pick) ?: return false
                song.text = SongText(if (pick % 3 == 0) TITLES[pick % TITLES.size] else song.text.title, nextVersion())
                arrive(checkNotNull(song.fileName), song.text)
            }
            NameAction.SYNC_DELETES -> {
                settle()
                val song = pickSyncedSong(pick) ?: return false
                arrive(checkNotNull(song.fileName), text = null)
                model.take(song)
            }
            NameAction.SYNC_BRINGS -> {
                settle()
                val name = NAMES.filter { model.songOf(it) == null }.ifEmpty { return false }.let { it[pick % it.size] }
                val text = SongText(TITLES[pick % TITLES.size], nextVersion())
                arrive(name, text)
                model.add(text, name)
            }
            NameAction.END_PROCESS -> endProcess(pick)
            NameAction.IMPORT -> startImport(pick)
            NameAction.ANSWER_IMPORT -> if (viewModel.importReportState.importReport.value == null || !viewModel.importReportState.isOnBackStack) return false else answerImport(pick)
            else -> settle()
        }
        return true
    }

    /** Updates the file name of [song] where its menu offers it. */
    private fun renameFile(song: HeldSong, pick: Int): Boolean {
        // An editor whose song is gone shows whatever is given its name next, or saves its words over it, by which is quicker.
        if (coveredEditors.any { model.isGone(it.fileName) }) return false
        // Under its own editor, a song is seldom left with a name to update.
        if (coveredEditors.any { it.fileName == song.fileName } && listedSong(song)?.canUpdateFileName == false && retitleFile(song, pick / 2)) {
            awaitDrawn("the title is listed") { listedSong(song)?.title == song.text.title }
        }
        val listed = listedSong(song)?.takeIf { it.canUpdateFileName && it.title == song.text.title && song.text.version != null } ?: return false
        if (coveredEditors.any { it.fileName == song.fileName }) countOf(RENAMED_UNDER_EDITOR)
        viewModel.songFilesController.updateSongFileName(listed)
        model.rename(song)
        return true
    }

    /** Gives [song] a title by the details' form. */
    private fun retitleFile(song: HeldSong, pick: Int): Boolean {
        val name = checkNotNull(song.fileName)
        if (song.text.version == null) return false
        // The form is filled in from the text on screen, which a sync run may have changed the file under.
        var shown: String? = null
        awaitDrawn("the song's text is read") { viewModel.songTextStore.songTexts.value[name].also { shown = it } != null }
        val offered = SongText.of(checkNotNull(shown)).title
        val title = TITLES[pick % TITLES.size].takeIf { it != offered } ?: return false
        retitle(SongEditTarget.File(name), from = offered, to = title)
        song.text = song.text.copy(title = title)
        return true
    }

    /** Picks a key as the Playing sheet does, and answers the transposition that has [song] sound in it, null for a song without chords. */
    private fun pickKey(pick: Int, name: String, setlist: String?, song: HeldSong, plays: Plays): Int? {
        if (song.text.version == null) return null
        // The keys are offered once the song's own is known, by its chords.
        awaitDrawn("the song is shown in the key of its file") {
            viewModel.songTextStore.songTexts.value[name]?.let(SongText::of)?.key == song.text.key && name in viewModel.songTextStore.inferredKeys.keys.value
        }
        val key = pick.mod(SEMITONES_PER_OCTAVE)
        viewModel.overrides.pickKeyChoice(
            songRenderer = viewModel.songRenderer,
            song = viewModel.libraryState.songsByFileName.value[name] ?: return null,
            setlistFileName = setlist,
            index = key,
            spelling = UserPreferences.ChordSpelling.Default,
            inferredKeys = viewModel.songTextStore.inferredKeys.keys,
        )
        return wrapTransposition(key - song.text.key - (plays.capo ?: 0))
    }

    private fun retitle(target: SongEditTarget, from: String, to: String) = ChordProMetadataFields.Field.TITLE.let { field ->
        viewModel.songMetadataEditing.setSongMetadata(target, values = mapOf(field to to), offeredValues = mapOf(field to from))
    }

    /** Save to song writes over what the file holds and how it plays as it runs, which is what the next step makes of them where that comes first. */
    private fun awaitSavedToSong() {
        if (isSavingToSong) awaitDrawn("the song's file has how it plays") { !isAnythingUnderWay() }
        isSavingToSong = false
    }

    private fun play(step: NameStep): Boolean {
        val pick = step.pick
        awaitSavedToSong()
        if (pick / PLAYED_IN_SETLIST_ONE_IN % PLAYED_IN_SETLIST_ONE_IN != 0 || !openInSetlist(pick)) openSong(pick) ?: return false
        val details = top as? CampfireDestination.SongDetails ?: return false
        val name = navigator.currentSongFileName(details) ?: return false
        val song = model.songOf(name)?.takeIf { it.fileName == name } ?: return false
        val setlist = details.setlistFileName
        val entry = setlist?.let { fileName -> model.setlists.firstOrNull { it.fileName == fileName }?.entryOf(song) ?: return false }
        val plays = entry?.plays ?: song.plays
        val overrides = viewModel.overrides
        if (step.action == NameAction.MIDI) {
            song.plays = song.plays.copy(midi = pick % 100)
            viewModel.midiController.typeNumbers(songFileName = name, deviceId = MIDI_DEVICE, numbers = listOf(song.plays.midi))
            arePlaysWaiting = true
            return true
        }
        val changed = when (step.action) {
            NameAction.TEMPO -> plays.copy(tempo = 60 + pick % 50).also { overrides.setTempo(name, setlist, checkNotNull(it.tempo)) }
            NameAction.CAPO -> plays.copy(capo = 1 + pick % 5).also { overrides.stepCapo(name, setlist, checkNotNull(it.capo) - (plays.capo ?: 0)) }
            NameAction.TRANSPOSE -> plays.copy(transposition = wrapTransposition(plays.transposition + 1)).also { overrides.stepTransposition(name, setlist, 1) }
            NameAction.PICK_KEY -> plays.copy(transposition = pickKey(pick, name, setlist, song, plays) ?: return false)
            else -> Plays(midi = plays.midi).also {
                overrides.resetTempo(name, setlist)
                overrides.resetCapo(name, setlist)
                overrides.resetTransposition(name, setlist)
            }
        }
        if (entry == null) song.plays = changed else entry.plays = changed
        arePlaysWaiting = true
        if (entry != null) countOf(PLAYED_IN_SETLIST)
        return true
    }

    /**
     * Sets a tempo where a song is open and moves it into the file, whose own it is from then on: two times in three as the
     * file is being renamed.
     */
    private fun saveToSong(pick: Int): Boolean {
        settle()
        val song = openSong(pick)?.takeIf { it.text.version != null } ?: return false
        val details = top as? CampfireDestination.SongDetails ?: return false
        val name = checkNotNull(song.fileName)
        val setlist = details.setlistFileName
        val entry = setlist?.let { fileName -> model.setlists.firstOrNull { it.fileName == fileName }?.entryOf(song) ?: return false }
        // Nothing is written over a file whose text on screen is an older one.
        awaitDrawn("the song is shown as its file is") { viewModel.songTextStore.songTexts.value[name]?.let(SongText::of) == song.text }
        if (pick % 3 != 0) {
            if (listedSong(song)?.canUpdateFileName == false && retitleFile(song, pick / 3)) settle()
            if (renameFile(song, pick)) countOf(SAVED_TO_SONG_IN_RENAME)
        }
        val tempo = SongText.LOWEST_SAVED_TEMPO + savedTempos++
        viewModel.overrides.setTempo(name, setlist, tempo)
        viewModel.overrides.saveIntoSong(name, setlist, SongSavePart.TEMPO)
        isSavingToSong = true
        song.text = song.text.copy(savedTempo = tempo)
        if (entry == null) {
            song.plays = song.plays.copy(tempo = null)
            song.hasSavedTempo = song.fileName == null
        } else {
            entry.plays = entry.plays.copy(tempo = null)
        }
        arePlaysWaiting = true
        return true
    }

    /**
     * Transposes a song in a setlist and outside it, and moves that into the file, which every second time an Undo takes
     * back. The setlist is deleted before the move or between it and the Undo, and restored before that or at the end, its
     * own transposition then being of the chords the file has.
     */
    private fun saveKeyToSong(pick: Int): Boolean {
        // A review answered while the setlist is deleted could bring another of its name, and it would come back under a new one.
        walkToLists(pick)
        settle()
        val setlist = openSetlist(pick) ?: return false
        val entry = setlist.entries.firstOrNull { it.song?.text?.version != null } ?: return false
        val song = checkNotNull(entry.song)
        val name = checkNotNull(song.fileName)
        viewModel.overrides.stepTransposition(name, setlist.fileName, 1)
        entry.plays = entry.plays.copy(transposition = wrapTransposition(entry.plays.transposition + 1))
        settle()
        fun delete() {
            viewModel.setlistDeletionController.deleteSetlist(checkNotNull(setlist.fileName), setlist.description)
            model.deleteSetlist(setlist)
            settle()
        }
        fun restore() = performElse(NameStep(NameAction.RESTORE_SETLIST, waitMillis = 0, pick = model.deletedSetlists.indexOf(setlist))).also { settle() }
        val between = pick / 6 % 3
        if (between != DELETED_BETWEEN) delete()
        walkToLists(pick)
        settle()
        if (song.fileName == null || model.isGone(name)) return true
        navigator.openSong(checkNotNull(listedSong(song)))
        draw()
        awaitDrawn("the song is shown as its file is") { viewModel.songTextStore.songTexts.value[name]?.let(SongText::of) == song.text }
        // The capo would go into the file as well.
        viewModel.overrides.resetCapo(name, null)
        song.plays = song.plays.copy(capo = null)
        val semitones = 1 + pick % 3
        viewModel.overrides.stepTransposition(name, null, semitones)
        song.plays = song.plays.copy(transposition = wrapTransposition(song.plays.transposition + semitones))
        // Both make of the step what they do before the screens have it.
        val moved = song.plays.transposition
        val exported = scope.async(Dispatchers.Main.immediate) { viewModel.overrides.awaitTranspositions()[name, null] }
        viewModel.overrides.saveIntoSong(name, null, SongSavePart.PLAYING)
        val entries = model.entriesTransposing(song)
        model.moveKey(song, entries, moved)
        settle()
        check(exported.getCompleted() == moved) { "$name was exported ${exported.getCompleted()} semitones up rather than $moved" }
        if (between == DELETED_BETWEEN) delete()
        if (between == RESTORED_BETWEEN && !restore()) return true
        if (moved != 0 && pick / 3 % 2 == 0) {
            if (between == DELETED_BETWEEN) countOf(KEY_MOVED_BACK_INTO_DELETION)
            if (between == RESTORED_BETWEEN) countOf(KEY_MOVED_BACK_AFTER_RESTORE)
            viewModel.messageSink.messageQueue.value.map { it.value }.filterIsInstance<Message.MovedToSongFile>().last().undo()
            model.moveKey(song, entries, -moved)
            settle()
        }
        if (moved != 0 && between != DELETED_BETWEEN) countOf(KEY_MOVED_UNDER_DELETED_SETLIST)
        return if (between == RESTORED_BETWEEN) true else restore()
    }

    /**
     * The setlist a song is open from given another name by a sync run, or deleted by it: as a deletion and a new file, in
     * either order or at once, half the time with the song's key moved into its file. A song played alike is open from the
     * renamed setlist from then on; from one that is gone it plays as its file has it.
     */
    private fun moveSetlistElsewhere(pick: Int): Boolean {
        walkToLists(pick)
        settle()
        if (!openInSetlist(pick)) return false
        settle()
        val details = top as? CampfireDestination.SongDetails ?: return false
        // The lists it was opened from may be a moment behind: the setlist just deleted, or the song just taken out of it.
        val setlist = model.setlists.firstOrNull { it.fileName == details.setlistFileName } ?: return false
        val name = navigator.currentSongFileName(details) ?: return false
        val entry = setlist.entries.firstOrNull { (it.song?.fileName ?: it.name) == name } ?: return false
        val old = checkNotNull(setlist.fileName)
        val movedSong = entry.song?.takeIf { pick / 4 % 2 == 0 && it.text.version != null }
        if (movedSong != null && entry.plays.transposition == 0) {
            viewModel.overrides.stepTransposition(name, old, 2)
            entry.plays = entry.plays.copy(transposition = 2)
            settle()
        }
        val file = File(app.dataDirectory, "library/setlists/$old")
        var content = file.readText()
        if (movedSong != null) {
            movedSong.text = movedSong.text.transposed(entry.plays.transposition)
            entry.plays = entry.plays.copy(transposition = 0)
            val written = Regex("""("file": "${Regex.escape(name)}",\s*"transposition": )-?\d+""")
            check(written.containsMatchIn(content)) { "the setlist's file reads otherwise: $content" }
            content = content.replace(written, "$10")
            arrive(name, movedSong.text)
        }
        val plays = entry.plays
        val renamed = File(file.parentFile, "elsewhere_${nextVersion()}.setlist.json").takeIf { pick % 4 != 0 }
        val halves = listOfNotNull(renamed?.let { { it.writeText(content); it.name } }, { check(file.delete()); old }).let { if (pick % 4 == 1) it.reversed() else it }
        halves.forEachIndexed { index, half ->
            val changed = half()
            if (index == halves.lastIndex || pick % 4 != 2) refreshing = scope.launch { app.koin.get<SetlistRepository>().refresh(if (pick % 4 == 2) setOfNotNull(old, renamed?.name) else setOf(changed)) }
            awaitDrawn("the setlist is read") { refreshing?.isActive != true }
        }
        model.moveSetlist(setlist, renamed?.name)
        val from = if (renamed == null || movedSong != null) old else renamed.name
        awaitDrawn("the open song plays as its setlist has it or as none does") {
            val overrides = viewModel.overrides.playingOverrides.value
            (top as CampfireDestination.SongDetails).setlistFileName == from &&
                Plays(overrides.tempos[name, from], overrides.capos[name, from], overrides.transpositions[name, from]) == (if (from == old) Plays() else plays)
        }
        settle()
        countOf(if (movedSong != null) KEY_MOVED_WITH_SETLIST else if (renamed == null) SETLIST_DELETED_UNDER_SONG else SETLIST_RENAMED_UNDER_SONG)
        return true
    }

    /**
     * A tempo or a capo is written half a second after it was set: a song put in a setlist sooner goes in as it played before,
     * and a setlist deleted sooner is kept without it, neither of which has to be decided here.
     */
    private fun awaitPlaysWritten() {
        if (!arePlaysWaiting) return
        app.pass(DEBOUNCES_MILLIS)
        awaitDrawn("the plays are written") { !isAnythingUnderWay() && model.songs.all { song -> song.fileName?.let { viewModel.userPreferences.value?.playsOf(it) == song.plays } ?: true } }
        arePlaysWaiting = false
    }

    /** A sync run's download or deletion of the file [name], and what it tells the app of it. */
    private fun arrive(name: String, text: SongText?) {
        val file = File(songsFolder, name)
        if (text == null) check(file.delete()) else file.writeText(text.written())
        refreshing = scope.launch { app.koin.get<SongRepository>().refresh(setOf(name)) }
    }

    /** The song a covered editor is on more often than not, and otherwise any. */
    private fun pickSyncedSong(pick: Int): HeldSong? {
        val covered = coveredEditors.firstOrNull()?.takeIf { pick % 3 != 0 } ?: return pickSong(pick)
        return model.songOf(covered.fileName)?.takeIf { it.fileName != null }?.also { countOf(SYNCED_UNDER_EDITOR) }
    }

    /** Leaves the app, which the system then ends, and goes back to it two times in three from Recents and else anew. */
    private fun endProcess(pick: Int) {
        val isReturnedTo = pick % 3 != 0
        val isSyncedMeanwhile = pick / 3 % 4 == 0
        if (isSyncedMeanwhile) settle() else draw()
        // A text typed over one still being saved is kept as typed over the one before, until typing has rested.
        if (unsaved != null) awaitDrawn("what was typed over is saved") { viewModel.editorSession.currentSaveJob?.isActive != true }
        val synced = if (isSyncedMeanwhile) (top as? CampfireDestination.SongEditor)?.let { model.songOf(it.fileName) } ?: pickSyncedSong(pick / 12) else null
        val saved = mutableMapOf<String, Any>()
        val texts = editors.mapNotNull { (key, editor) -> editor.text?.let { key to SongText.of(it) } }
        val isUnderWay = isAnythingUnderWay()
        val typedOverSong = openEditors.find { it.contentKey == typedIn }?.let { model.songOf(it.fileName) }
        // Else what is under way may still rename the song, and a draft is opened instead of it.
        val isLeftAtRest = !isReviewOnTop() && !isUnderWay && unsaved == null && synced == null && openEditors.isEmpty()
        val left = songOnTop()
        val topLeft = top
        app.endProcess(
            isReturnedTo = isReturnedTo,
            savesAtOnce = pick / 3 % 4 == 1,
            saveScreens = {
                saved += savedEditors
                openEditors.forEach { editor -> editors[editor.contentKey]?.saveState()?.let { saved[editor.contentKey] = it } }
            },
            whileAway = { if (synced != null) syncFile(synced, pick) },
        )
        if (isUnderWay) countOf(ENDED_UNDER_WAY)
        if (unsaved != null) countOf(ENDED_WITH_UNSAVED)
        editors.clear()
        savedEditors.clear()
        if (isReturnedTo) {
            savedEditors += saved
            textsSaved += texts
        } else {
            textsSaved.clear()
        }
        arePlaysWaiting = false
        isSavingToSong = false
        // The names the app gave what was under way: a stack saved before that was done has the old ones.
        app.awaitUntil("the files are listed", longestWaitMillis) { runCatching { model.differenceFrom(seen()) }.isSuccess && model.songs.none { it.fileName == null } }
        // The very screen, not one opened again on its song: Android's stack goes before the note.
        if (isLeftAtRest && isReturnedTo) check(top == topLeft) { "The app was left on $topLeft, and comes back on $top" }
        if (isLeftAtRest && !isReturnedTo) {
            check(songOnTop() == left) { "The app was left on the song $left, and opens on ${songOnTop() ?: top}" }
            if (left != null) countOf(REOPENED)
        }
        if (unsaved != null) findUnsaved(typedOverSong)
        if (top is CampfireDestination.SongEditor) awaitDrawn("the editor shows its song again") { editor?.field != null || top !is CampfireDestination.SongEditor }
    }

    /** The song on screen and the setlist it is read from, null on any other screen. */
    private fun songOnTop() = (top as? CampfireDestination.SongDetails)?.takeIf { it.importPreview == null }?.let { navigator.currentSongFileName(it) to it.setlistFileName }

    /** What was typed over [song] is in an editor again, unless a write that was under way gave the file the same. */
    private fun findUnsaved(song: HeldSong?) {
        val held = checkNotNull(unsaved)
        val editor = openEditors.lastOrNull()
        if (editor == null && song?.text == held) {
            unsaved = null
            return
        }
        check(editor != null) { "$held was typed as the process ended, and no editor is open" }
        typedIn = editor.contentKey
    }

    /** Another device's change or deletion of [song], made by a sync run without the app. */
    private fun syncFile(song: HeldSong, pick: Int) {
        val file = File(songsFolder, checkNotNull(song.fileName))
        if (pick % 2 == 0) {
            check(file.delete())
            model.take(song)
        } else {
            song.text = SongText(song.text.title, nextVersion())
            file.writeText(song.text.written())
        }
        countOf(SYNCED_WHILE_ENDED)
    }

    private fun startImport(pick: Int) {
        if (viewModel.importReportState.importReport.value != null) answerImport(pick)
        val texts = List(1 + pick % 2) { SongText(TITLES[(pick / 2 + it) % TITLES.size], nextVersion()) }
        val songs = texts.mapIndexed { index, text -> ImportedFile(name = "Song $index.cho", bytes = text.written().encodeToByteArray()) }
        val setlist = if (pick % 3 == 0 && model.setlists.size < MOST_SETLISTS) writtenSetlist(SETLIST_TITLES[pick / 3 % SETLIST_TITLES.size], songs.map { it.name }) else null
        viewModel.importController.importFiles(songs + listOfNotNull(setlist))
        // Under an editor with something unsaved, the review waits for that to be left.
        awaitDrawn("the import is read") { viewModel.importReportState.importReport.value is ImportReport.Review }
        awaitDrawn("the review is shown") { viewModel.importReportState.isOnBackStack || viewModel.editorSession.hasUnsavedEditorText() }
    }

    /** A setlist's file as another device exports it with its [songs], each in a tempo of its own there. */
    private fun writtenSetlist(title: String, songs: List<String>) = ImportedFile(
        name = "Shared.setlist.json",
        bytes = buildJsonObject {
            put("title", title)
            put("description", "Set ${nextVersion()}")
            put("date", "2026-12-30")
            putJsonArray("songs") {
                songs.forEach { song ->
                    addJsonObject {
                        put("file", song)
                        put("tempo", IMPORTED_TEMPO)
                    }
                }
            }
        }.toString().encodeToByteArray(),
    )

    private fun answerImport(pick: Int) {
        val state = viewModel.importReportState
        awaitDrawn("the review can be answered") { state.importReport.value is ImportReport.Review }
        uncoverReview(pick)
        if (pick % 5 == 0) {
            navigator.navigateBack()
            awaitDrawn("the import is dropped") { state.importReport.value == null }
            return
        }
        val plan = (state.importReport.value as ImportReport.Review).plan
        // What is replaced is told by its name, and an edit still on its way to it lands on what replaced it.
        if (plan.songs.any { it.status == ImportPlan.Status.CONFLICTING }) settle()
        val songs = plan.songs.mapIndexed { index, entry ->
            val name = entry.replacesFileName ?: entry.fileName
            // Where the file to replace went meanwhile, the song goes in as a new one.
            val isReplaced = entry.status == ImportPlan.Status.CONFLICTING && (pick / 5 + index) % 2 == 0
            val resolution = if (isReplaced) ImportConflictResolution.REPLACE else ImportConflictResolution.KEEP_BOTH
            state.setImportConflictResolution(ImportEntryKey(ImportEntryKey.Kind.SONG, index), resolution)
            val text = SongText.of(entry.text)
            val replaced = if (isReplaced) model.songOf(name) else null
            if (isReplaced && openEditors.any { it.fileName == name }) countOf(REPLACED_UNDER_EDITOR)
            countOf(if (isReplaced) REPLACED else NUMBERED_OR_NEW)
            replaced?.also { it.text = text } ?: model.add(text)
        }
        plan.setlists.forEachIndexed { index, entry ->
            state.setImportConflictResolution(ImportEntryKey(ImportEntryKey.Kind.SETLIST, index), ImportConflictResolution.KEEP_BOTH)
            model.setlists += HeldSetlist(entry.setlist.description, fileName = null, entries = songs.mapTo(mutableListOf()) { HeldEntry(it, name = null, plays = Plays(tempo = IMPORTED_TEMPO)) })
            countOf(IMPORTED_SETLIST)
        }
        viewModel.importController.confirmImport()
        if (viewModel.dialogHost.visibleDialog.value is DialogType.ConfirmImportReplace) {
            viewModel.importController.resolveImport()
            viewModel.dialogHost.dismissDialog()
        }
        awaitDrawn("the import is written") { !viewModel.importController.isImporting.value && state.importReport.value.let { it == null || it is ImportReport.Finished } }
        if (state.importReport.value != null) state.close()
    }

    /** Leaves what is over the review, or keeps it from going up: an editor with something unsaved, or a new song's. */
    private fun uncoverReview(pick: Int) {
        while (!isReviewOnTop()) {
            when (top) {
                is CampfireDestination.SongEditor -> leaveEditor(isSaved = pick % 2 == 0)
                is CampfireDestination.SongDetails -> if (viewModel.importReportState.isOnBackStack || coveredEditors.isNotEmpty()) navigator.navigateBack()
                else -> Unit
            }
            awaitDrawn("the review is shown") { viewModel.importReportState.isOnBackStack || openEditors.isNotEmpty() }
        }
    }

    private fun isReviewOnTop() = top.let { it == CampfireDestination.ImportReport || it is CampfireDestination.SongDetails && it.importPreview != null }

    /** Waits until nothing is under way, and until everything is as the model has it. */
    private fun settle() {
        app.pass(DEBOUNCES_MILLIS)
        var difference: String? = null
        runCatching {
            awaitDrawn("everything is as asked") {
                difference = if (isAnythingUnderWay()) "something is still under way" else runCatching { model.differenceFrom(seen()) ?: screenDifference() }.getOrElse { "the library cannot be read: $it" }
                difference == null
            }
        }.onFailure { throw if (it is WaitedInVain) IllegalStateException(difference, it) else it }
        countOf(COMPARED)
    }

    private fun isAnythingUnderWay() = viewModel.isWriting() || refreshing?.isActive == true || viewModel.importController.isImporting.value

    private fun seen() = runBlocking {
        val preferences = app.koin.get<UserPreferencesLocalSource>().loadUserPreferences()
        SeenLibrary(
            files = songsFolder.listFiles().orEmpty().associate { it.name to SongText.of(it.readText()) },
            listed = viewModel.libraryState.allSongs.value.map { it.fileName to it.title },
            setlistFiles = app.koin.get<SetlistLocalSource>().loadSetlists().map { it.setlist },
            setlists = viewModel.libraryState.setlists.value,
            deleted = app.koin.get<RecentlyDeletedLocalSource>().loadRecords().readable,
            playsShown = { name, setlist ->
                viewModel.overrides.run { Plays(tempos.value[name, setlist], capos.value[name, setlist], transpositions.value[name, setlist], if (setlist == null) viewModel.userPreferences.value?.midiNumbers?.get(name)?.get(MIDI_DEVICE)?.first() else null) }
            },
            playsStored = { name -> preferences.playsOf(name) },
            storedNames = preferences.run { tempos.keys + capos.keys + transpositions.keys + midiNumbers.keys },
        )
    }

    private fun UserPreferences.playsOf(name: String) = Plays(tempos[name], capos[name], transpositions[name] ?: 0, midiNumbers[name]?.get(MIDI_DEVICE)?.first())

    /** What the screens hold that is not the library's: a song that is gone, or a text that is not its own. */
    private fun screenDifference(): String? {
        // One further down closes itself as it is uncovered.
        (top as? CampfireDestination.SongDetails)?.takeIf { it.importPreview == null }?.let { details ->
            val name = navigator.currentSongFileName(details)
            val song = name?.let(model::songOf) ?: return "the screen shows $name, which is gone"
            val text = viewModel.songTextStore.songTexts.value[name]?.let(SongText::of)
            if (text != song.text) return "$name is shown with $text, and holds ${song.text}"
        }
        val destination = top as? CampfireDestination.SongEditor ?: return null
        val song = model.songOf(destination.fileName)
        val text = editor?.text?.let(SongText::of) ?: return "the editor of ${destination.fileName} shows nothing"
        val expected = unsaved ?: song?.text
        if (text != expected) return "the editor of ${destination.fileName} is to have $expected, and has $text"
        if (viewModel.editorSession.hasUnsavedEditorText() != (unsaved != null)) return "the editor of ${destination.fileName} says it has ${if (unsaved == null) "something" else "nothing"} unsaved"
        val draft = runBlocking { app.koin.get<EditorDraftLocalSource>().loadEditorDraft() }
        val stored = draft?.takeUnless { it.isSetAside }?.let { it.fileName to SongText.of(it.text) }
        val due = unsaved?.let { destination.fileName to it }
        return if (stored == due) null else "the draft on the device is to be $due, and is $stored"
    }

    companion object {
        const val MIDI_DEVICE = "device"
        const val COMPARED = "compared"
        const val OTHER_VERSION_KEPT = "other version kept"
        const val EDITED_IN_RENAME = "edited in a rename"
        const val PLAYED_IN_SETLIST = "played in a setlist"
        const val EDITOR_OVER_EDITOR = "an editor over an editor"
        const val RENAMED_UNDER_EDITOR = "renamed under its editor"
        const val SYNCED_UNDER_EDITOR = "synced under its editor"
        const val REPLACED_UNDER_EDITOR = "replaced under its editor"
        const val SAVED_TO_SONG_IN_RENAME = "saved to a song in a rename"
        const val KEY_MOVED_UNDER_DELETED_SETLIST = "a key moved under a deleted setlist"
        const val KEY_MOVED_BACK_INTO_DELETION = "a key moved back into a setlist deleted since"
        const val KEY_MOVED_BACK_AFTER_RESTORE = "a key moved back into a setlist restored since"
        const val KEY_MOVED_WITH_SETLIST = "a setlist moved with a key under its song"
        const val SETLIST_RENAMED_UNDER_SONG = "a setlist renamed under its song"
        const val SETLIST_DELETED_UNDER_SONG = "a setlist deleted under its song"
        const val ENDED_UNDER_WAY = "ended with something under way"
        const val ENDED_WITH_UNSAVED = "ended with a text unsaved"
        const val SYNCED_WHILE_ENDED = "synced while the app was not there"
        const val REOPENED = "opened again on the song it was left on"
        const val IMPORTED_SETLIST = "a setlist imported"
        const val REPLACED = "replaced"
        const val NUMBERED_OR_NEW = "numbered or new"
        val OUTCOMES = listOf(
            COMPARED, OTHER_VERSION_KEPT, EDITED_IN_RENAME, PLAYED_IN_SETLIST, REPLACED, NUMBERED_OR_NEW, IMPORTED_SETLIST,
            ENDED_UNDER_WAY, ENDED_WITH_UNSAVED, SYNCED_WHILE_ENDED, REOPENED,
            EDITOR_OVER_EDITOR, RENAMED_UNDER_EDITOR, SYNCED_UNDER_EDITOR, REPLACED_UNDER_EDITOR, SAVED_TO_SONG_IN_RENAME,
            KEY_MOVED_UNDER_DELETED_SETLIST, KEY_MOVED_BACK_INTO_DELETION, KEY_MOVED_BACK_AFTER_RESTORE, KEY_MOVED_WITH_SETLIST, SETLIST_RENAMED_UNDER_SONG, SETLIST_DELETED_UNDER_SONG,
        )

        private const val DEBOUNCES_MILLIS = 700L
        private const val PLAYED_IN_SETLIST_ONE_IN = 3
        private const val LONG_AFTER_MILLIS = 5_000L

        /** What becomes of the setlist between a key moved into a song's file and its Undo, of three. */
        private const val RESTORED_BETWEEN = 1
        private const val DELETED_BETWEEN = 2
        private const val MOST_SETLISTS = 4
        private const val IMPORTED_TEMPO = 77

        /** Titles that all want one of the first few [NAMES], some by another spelling and some by the number itself. */
        private val TITLES = listOf("Nova", "Nova 2", "nova!", "Nóva", "Nova (2)", "Ember")
        private val NAMES = listOf("nova.cho", "nova_2.cho", "nova_3.cho", "ember.cho", "nova_2_2.cho")
        private val SETLIST_TITLES = listOf("Gig", "gig!", "Gig 2")
    }
}
