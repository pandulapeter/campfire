/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.editor

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.convert.PageTitle
import com.pandulapeter.campfire.data.model.song.EditorDraft
import com.pandulapeter.campfire.data.model.song.SongContent
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.importing.ImportPlan
import com.pandulapeter.campfire.presentation.ui.state.importing.isPictureSong
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.localization.LocalizedStrings
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.new_song_placeholder_title
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination.SongEditor.Companion.NEW_SONG_FILE_NAME
import com.pandulapeter.campfire.presentation.ui.navigation.songEditorEntries
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.rendering.writtenKeyOfText
import com.pandulapeter.campfire.presentation.ui.state.PendingExit
import com.pandulapeter.campfire.presentation.ui.state.songText.SongTextStore
import com.pandulapeter.campfire.presentation.ui.state.asState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The editor: the text it holds and has not written yet, the draft kept on disk in case the process ends in the
 * background, the field kept across a recreation, its ways out and its saves.
 *
 * @param updateBackStack Changes the back stack, see `Navigator.updateBackStack`.
 * @param isSongShownOnTop Whether the screen on top is a details screen showing the song, see `Navigator.isSongShownOnTop`.
 * @param popBackStack Leaves the screen on top, see `Navigator.popBackStack`.
 * @param takePendingExit Takes the exit the unsaved changes question was asked for, see `AppExitController.takePendingExit`.
 * @param requestExit Closes the application, see `CampfireViewModel.requestExit`.
 * @param followNewSongCreated Puts the song the new song's first Save wrote under its editor, see
 *   `Navigator.followNewSongCreated`.
 * @param computation Where the draft is made ready for the disk, see [EditorDraftStore].
 * @param images The pictures the editor's text names that are not in the library yet, let go of once no editor is left.
 */
class EditorSession(
    private val scope: CoroutineScope,
    private val dialogHost: DialogHost,
    private val messageSink: MessageSink,
    private val songTextStore: SongTextStore,
    private val songRenderer: SongRenderer,
    private val backStack: List<CampfireDestination>,
    private val userPreferences: StateFlow<UserPreferences?>,
    private val arePreferencesLoaded: StateFlow<Boolean>,
    private val useCases: EditorUseCases,
    val images: EditorImages,
    private val updateBackStack: (SnapshotStateList<CampfireDestination>.() -> Unit) -> Unit,
    private val isSongShownOnTop: (fileName: String) -> Boolean,
    private val popBackStack: () -> Unit,
    private val takePendingExit: () -> PendingExit?,
    private val requestExit: (onExit: () -> Unit, onCancelled: () -> Unit) -> Unit,
    private val followNewSongCreated: (fileName: String) -> Unit,
    computation: CoroutineDispatcher = Dispatchers.Default,
) {

    /**
     * True until the draft a previous run left behind has been read and, where there was one, the editor reopened on
     * it (see [recoverEditorDraft]). The launch screen waits for it, so that the app is uncovered on the editor, not the songs.
     */
    private val _isEditorDraftRecoveryPending = MutableStateFlow(true)
    val isEditorDraftRecoveryPending: StateFlow<Boolean> = _isEditorDraftRecoveryPending.asStateFlow()

    /** Completed with whether the editor was reopened on a stored draft, which the other start-up navigations defer to. */
    val editorDraftRecovery = CompletableDeferred<Boolean>()

    /**
     * What the open editor currently has in it, reported by the screen as it is typed but never written until the user asks for
     * it. The text itself still lives in the field's own state; this copy exists so that leaving the screen can be stopped
     * ([navigateBack]) and the save finished from the dialog without the screen that holds the field. Null while no editor is open.
     */
    private val _editorDraft = MutableStateFlow<SongContent?>(null)
    val editorDraft: StateFlow<SongContent?> = _editorDraft.asStateFlow()

    /** What is asked of the open editor, the pictures and files [images] keeps for it included. */
    val requests = images.requests

    val wholePage = WholePageOffer(scope = scope, editorDraft = editorDraft, emitEdit = { requests.ask(it) })

    /** The line song details shows the song at once the editor that saved it is left, see [EditorReturn]. */
    val editorReturn = EditorReturn()

    private val songWriter = EditorSongWriter(songTextStore = songTextStore, saveEditedSong = useCases.saveEditedSong, messageSink = messageSink)
    private val draftStore = EditorDraftStore(saveEditorDraft = useCases.saveEditorDraft, unsavedDraft = ::unsavedDraft, computation = computation)

    /**
     * The open editor's field as its screen last saved it, by the editor's [CampfireDestination.contentKey]. The screen's
     * saved state only holds the text, and not even that for a long document (see the editor's saver); this holds the field
     * itself, for the restorations this object lives through (a rotation, a new theme or language), where the undo history
     * and a draft of any length can simply be handed back.
     */
    private var retainedEditorField: Pair<String, TextFieldState>? = null

    /** The draft a previous run left, for the editor an Android process was restored on. */
    private var recoveredEditorField: RecoveredEditorField? = null

    /** True while the editor's text differs from what is on disk, which is what [navigateBack] asks before it leaves. */
    val hasUnsavedEditorChanges = combine(_editorDraft, songTextStore.songTexts, userPreferences) { draft, songTexts, _ ->
        draft != null && draft.text != songTexts[draft.fileName]?.let(::editorTextOf)
    }.asState(scope, false)

    /** The last write of the editor's text (its Save action's or the `UnsavedChanges` dialog's), which closing the app waits for. */
    var currentSaveJob: Job? = null
        private set

    /** The save the `UnsavedChanges` dialog is waiting for, so that a second press of its Save does not start another. */
    private var editorLeaveJob: Job? = null

    /** True while the editor's text is being written, which it shows in place of its "Saved" label. */
    private val _isSavingSong = MutableStateFlow(false)
    val isSavingSong: StateFlow<Boolean> = _isSavingSong.asStateFlow()

    /**
     * The notation the editor's field is written in, the reader's own: the file is converted out of the standard one
     * as it is opened ([SongRenderer.editorTextOf]) and back into it as it is saved ([SongRenderer.fileTextOf]). It never changes under an open
     * editor, since Settings is only reached by selecting a top level screen, which takes the editor off the stack.
     *
     * Under a numbering it is the standard notation, and only the Visual pane is in numbers: a field in numbers would make
     * correcting a wrong `{key}` move every chord of the song at Save, the numbers staying where they are, and a key
     * half typed would leave every number with nothing to count from (see [UserPreferences.Notation.forTyping]).
     */
    val editorNotation get() = (userPreferences.value?.chordSpelling?.notation ?: UserPreferences.Notation.STANDARD).forTyping

    /** Opens the editor over the song's details screen (put under it first where not on top), adding backing to every section where asked. */
    fun openEditor(fileName: String, shouldStartInsideFirstSection: Boolean = false, addsBacking: Boolean = false, startLine: Int? = null) {
        if (backStack.lastOrNull() !is CampfireDestination.SongEditor) {
            pushEditor(CampfireDestination.SongEditor(fileName, shouldStartInsideFirstSection, addsBacking = addsBacking, startLine = startLine))
        }
    }

    /**
     * Opens the editor on [song], a pasted, dropped or shared text that is one song the library does not hold, or pictures that
     * arrived alone ([ImportPlan.SongEntry.images], titled by the first one's name, kept as draft pictures; a text's own
     * pictures, which its import downloaded from the addresses it names, are kept as draft pictures too), with no file until its
     * first Save ([CampfireDestination.SongEditor.NEW_SONG_FILE_NAME]): shaped like a new song, with the [suggestion]'s title and
     * artist, or placeholders, for what it does not declare, the title selected to be typed over. It replaces an editor on top
     * (nothing unsaved: the import queue waits that out) or the import screen it was read under. The draft goes to disk at once, as
     * the only copy of a share the iOS share extension's inbox lets go of. False, opening nothing, where every picture was refused. A
     * page's text the import cropped offers its whole page ([WholePageOffer]), which keeps its header lines and so is suggested only
     * the subject's title; the crop's song takes the title and artist those lines name first ([ImportPlan.SongEntry.pageTitle]).
     */
    suspend fun openNewSongEditor(song: ImportPlan.SongEntry, suggestion: PageTitle?): Boolean {
        val isPictureSong = song.isPictureSong
        val text = if (isPictureSong) images.pictureSongText(song.images) ?: return false else song.text.also { images.keepBrought(song.images) }
        val suggestion = suggestion ?: PageTitle(title = song.title, artist = null).takeIf { isPictureSong }
        // The lines the page heads its song with name it more surely than the share's subject, which may name the site.
        val pageSuggestion = song.pageHeaderOver(suggestion)
        arePreferencesLoaded.first { it }
        val placeholderTitle = LocalizedStrings.get(Res.string.new_song_placeholder_title)
        val draft = editorTextOf(useCases.newSongDraft(text, pageSuggestion, songRenderer::writtenKeyOfText))
        val editor = CampfireDestination.SongEditor.newSong()
        _editorDraft.value = SongContent(fileName = NEW_SONG_FILE_NAME, text = draft)
        wholePage.offer(editorKey = editor.contentKey, draft = draft, wholePageDraft = song.wholePageText?.let { editorTextOf(useCases.newSongDraft(it, suggestion, songRenderer::writtenKeyOfText)) }, cutAfterLines = song.cutAfterLines)
        retainedEditorField = editor.contentKey to TextFieldState(initialText = draft, initialSelection = placeholderTitleSelection(draft, pageSuggestion?.title?.ifBlank { null } ?: placeholderTitle))
        updateBackStack {
            if (lastOrNull().let { it is CampfireDestination.SongEditor || it == CampfireDestination.ImportReport }) removeAt(lastIndex)
            add(editor)
        }
        draftStore.store()
        return true
    }

    private fun pushEditor(editor: CampfireDestination.SongEditor) {
        val entries = songEditorEntries(editor = editor, isSongShownOnTop = isSongShownOnTop(editor.fileName))
        updateBackStack { addAll(entries) }
    }

    private val openEditors get() = backStack.filterIsInstance<CampfireDestination.SongEditor>()

    /**
     * The file the editor of [editorKey] is on as of now, null once the stack has let go of it. Asked here rather than of the
     * screen, which follows a new song's first Save a composition later: the text typed or saved meanwhile would be the new
     * song's again.
     */
    private fun fileNameOf(editorKey: String) = openEditors.firstOrNull { it.contentKey == editorKey }?.fileName

    private fun editorKeyOf(fileName: String) = openEditors.firstOrNull { it.fileName == fileName }?.contentKey

    /** Reported by the editor on every change, see [_editorDraft]. Nothing is written here; [draftStore] follows it. */
    fun onEditorTextChanged(editorKey: String, text: String) {
        val draft = SongContent(fileName = fileNameOf(editorKey) ?: return, text = text)
        songWriter.onTextChanged(editorKey = editorKey, fileName = draft.fileName, isUntouched = _editorDraft.value?.let { !isUnsaved(it) } ?: true || !isUnsaved(draft))
        _editorDraft.value = draft
    }

    /**
     * Reported by an editor once it is gone, whatever became of the text it had: a draft no editor is on goes with it. An
     * editor that is still on the stack is only being composed again (a rotation, a new theme), and its draft stands until
     * the new composition reports it: dropped in between, the moment would read as "nothing unsaved" to everything that
     * asks, the way out of the editor included.
     */
    fun onEditorClosed() = _editorDraft.update { draft -> draft?.takeIf { openEditors.any { editor -> editor.fileName == it.fileName } } }

    /**
     * Called by the editor whenever its state is saved, one last time as the screen leaves for good included, by which time the
     * stack has let go of it, and there is nothing to keep the field for.
     */
    fun retainEditorField(editorKey: String, textFieldState: TextFieldState) {
        if (fileNameOf(editorKey) != null) retainedEditorField = editorKey to textFieldState
    }

    fun retainedEditorField(editorKey: String) = retainedEditorField?.takeIf { it.first == editorKey }?.second

    /** What tells the draft on the device now from any other, for the screen's saved state to hold beside its own text. */
    val storedDraftMark get() = draftStore.mark

    /** See [RecoveredEditorField.fieldFor]. */
    fun recoveredEditorField(editorKey: String, savedMark: Int? = null) = recoveredEditorField?.fieldFor(editorKey, savedMark)

    /** Reported by the editor when it came back from a saved state that could not hold its unsaved text. */
    fun onEditorDraftLost() = messageSink.sendMessage(Message.EditorDraftLost)

    /**
     * The unsaved text as the file would hold it, or null when nothing is unsaved. Stored as the file would hold it rather than
     * as the field shows it, so that it means the same chords whatever the notation is by the time it is reopened.
     */
    private fun unsavedDraft() = _editorDraft.value?.takeIf(::isUnsaved)?.let {
        EditorDraft(fileName = it.fileName, text = fileTextOf(it.text), startingTextHash = songWriter.startingTextHash(editorKeyOf(it.fileName)))
    }

    /**
     * Brings the draft on the device in line with the editor now, rather than once typing rests: what a pause and the way out
     * do, and anything else that may end the process. Nothing before the draft a previous run left has been read, or it would
     * be written over.
     */
    suspend fun storeEditorDraft() {
        if (!_isEditorDraftRecoveryPending.value) draftStore.store()
    }

    /**
     * Reopens the editor on the draft a previous run left, answering whether it did. Not over a stack that already has an
     * editor - an Android process restored on the editor has its text from the saved state, or for a long document from
     * [recoveredEditorField] - and not for a draft the file already holds. A file that is gone is reopened all the same: the
     * draft is all there is, and saving puts the file back, which is what an editor whose file goes while it is open does too.
     */
    private suspend fun recoverEditorDraft(): Boolean {
        val draft = useCases.readableEditorDraft()
        draftStore.adopt(draft)
        if (draft == null) return false
        val isNewSong = draft.fileName == NEW_SONG_FILE_NAME
        if (backStack.any { it is CampfireDestination.SongEditor }) {
            // An Android process restored on the editor. Its own saved state decides what the field holds, but the draft is
            // reported as the editor's text before the editor composes, so that the collector below does not take the
            // stored draft for a stale one and delete the only copy of a long document's text.
            openEditors.firstOrNull { it.fileName == draft.fileName }?.let { editor ->
                arePreferencesLoaded.first { it }
                val text = editorTextOf(draft.text)
                songWriter.onRecovered(editor.contentKey, draft.startingTextHash)
                _editorDraft.value = SongContent(fileName = draft.fileName, text = text)
                recoveredEditorField = RecoveredEditorField(editor.contentKey, TextFieldState(initialText = text), draftStore.markOf(draft))
            }
            return false
        }
        val fileText = if (isNewSong) null else songTextStore.readSongText(draft.fileName)
        // The draft is in the file's notation and the field shows the reader's, which only the preferences can say.
        arePreferencesLoaded.first { it }
        val text = editorTextOf(draft.text)
        if (fileText != null && editorTextOf(fileText) == text) {
            draftStore.store()
            return false
        }
        fileText?.let { songTextStore.updateSongTexts { texts -> texts + (draft.fileName to it) } }
        // The draft is the editor's before the editor exists, so that nothing asking whether there is unsaved text in
        // the moments before it composes - a pause, the update gate - hears "no".
        _editorDraft.value = SongContent(fileName = draft.fileName, text = text)
        val editor = if (isNewSong) CampfireDestination.SongEditor.newSong() else CampfireDestination.SongEditor(fileName = draft.fileName)
        songWriter.onRecovered(editor.contentKey, draft.startingTextHash)
        pushEditor(editor)
        // Taken by the editor as its field, see LoadedSongEditor, the same way a field it retained across a rotation is.
        retainedEditorField = editor.contentKey to TextFieldState(initialText = text)
        messageSink.sendMessage(Message.EditorDraftRestored)
        if (fileText == null && !isNewSong) messageSink.sendMessage(Message.EditedSongFileGone)
        return true
    }

    /**
     * The "Save" answer of the unsaved changes dialog. The editor holds the only copy of the text until the file does, so
     * leaving (and the exit the dialog was asked by, see [requestExit]) is what a write that succeeded earns, not what follows
     * one that was started. The dialog stays up while the file is written. A write that fails takes it away and leaves the
     * editor as it was, as behind its own Save button; a dialog dismissed meanwhile still means staying, with the text saved.
     */
    fun saveEditorChangesAndLeave() {
        if (editorLeaveJob?.isActive == true) return
        if (_editorDraft.value == null) return leaveEditorWithoutSaving()
        val runningSave = currentSaveJob
        editorLeaveJob = scope.launch {
            val isSaved = writeUnsavedAfter(runningSave)
            when {
                !isSaved -> dialogHost.dismissDialog()
                dialogHost.visibleDialog.value == DialogType.UnsavedChanges -> leaveEditor()
            }
        }.also { currentSaveJob = it }
    }

    /** The "Discard" answer of the unsaved changes dialog, and the only way typed text is ever thrown away. */
    fun leaveEditorWithoutSaving() {
        editorReturn.onDiscarded()
        leaveEditor()
    }

    /**
     * The confirmed "Revert" action of the editor: its text goes back to the file as last read or written, as one more step
     * of its undo history.
     */
    fun revertEditorChanges() {
        dialogHost.dismissDialog()
        val editor = openEditors.lastOrNull() ?: return
        requests.ask(
            EditorTextEdit(editorKey = editor.contentKey, isSelectionMapped = false) { current ->
                songTextStore.songTexts.value[editor.fileName]?.let(::editorTextOf) ?: current
            },
        )
    }

    private fun leaveEditor() {
        // Taken before the dialog is dismissed, which would otherwise report this exit as cancelled. Asked again, for what
        // else an exit may have to ask about (an import still being read).
        val exit = takePendingExit()
        // The draft goes first: with it still there, popping the editor would only ask the same question again.
        _editorDraft.update { null }
        dialogHost.dismissDialog()
        popBackStack()
        exit?.let { requestExit(it.exit, it.onCancelled) }
    }

    /** The editor's Save action, which alone says that it saved: leaving with Save says so by leaving. */
    fun saveSongContent(editorKey: String, text: String) {
        val fileName = fileNameOf(editorKey) ?: return
        println("Library: save the editor's text")
        val firstSave = currentSaveJob?.takeIf { fileName == NEW_SONG_FILE_NAME && it.isActive }
        currentSaveJob = scope.launch {
            if (!(firstSave?.let { writeUnsavedAfter(it) } ?: writeEditorText(fileName, text))) return@launch
            messageSink.sendMessageOnce(Message.SongSaved)
            // A back during the write asked about the text just written (which the file may spell another way), so it leaves now.
            val isAllSaved = _editorDraft.value?.text == text || !hasUnsavedEditorText()
            if (isAllSaved && dialogHost.visibleDialog.value == DialogType.UnsavedChanges) leaveEditor()
        }
    }

    /** Writes what is still unsaved once [runningSave] is over, since only that names a new song's file: saved twice as new, it is two files. */
    private suspend fun writeUnsavedAfter(runningSave: Job?): Boolean {
        runningSave?.join()
        return _editorDraft.value?.takeIf { hasUnsavedEditorText() }?.let { writeEditorText(fileName = it.fileName, text = it.text) } ?: true
    }

    /**
     * Writes the edited text, keeps the copy the viewer renders from in step, and answers whether the file now holds it. A
     * failure is reported from here as [Message.SaveFailed], so that every way of saving says the same thing. [NonCancellable]
     * because the last save of an editing session can be started as the screen is going away, which cancels its scope.
     */
    private suspend fun writeEditorText(fileName: String, text: String) = if (fileName == NEW_SONG_FILE_NAME) writeNewSong(text) else try {
        _isSavingSong.update { true }
        val editorKey = editorKeyOf(fileName)
        val startingTextHash = songWriter.startingTextHash(editorKey)
        val fileText = songRenderer.fileTextOf(text, editorNotation, replacedFileText = songTextStore.songTexts.value[fileName])
        val writtenFileText = withContext(NonCancellable) {
            images.trackSave {
                songTextStore.songWriteMutex.withLock {
                    useCases.saveWithDraftImages(fileText) { kept -> kept.also { songWriter.write(editorKey, SongContent(fileName = fileName, text = it), startingTextHash) } }
                }
            }
        }
        // A chord typed in a second spelling (a German Bb, a ♭) is written the one way the file holds it, and a picture
        // may take another name, so the field is brought to what was written, or it would never stop being unsaved.
        editorReturn.onSaved(fileName)
        bringEditorTo(writtenText = editorTextOf(writtenFileText), fileName = fileName, text = text)
        true
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        println("Could not save the song \"$fileName\": ${exception.message}")
        messageSink.sendFailure(exception, Message.SaveFailed)
        false
    } finally {
        _isSavingSong.update { false }
    }

    /**
     * The first Save of a song that has no file yet: the text written as it is, named by its header, and the editor going on
     * under the file's name in place, with the song's details screen put under it. A song with no title is not written, since
     * its title names the file. The draft follows the file before the editor does, so that nothing asking in between hears it lost.
     */
    private suspend fun writeNewSong(text: String): Boolean {
        val fileText = fileTextOf(text)
        if (ChordProParser.parseMetadata(fileText).title.isNullOrBlank()) {
            messageSink.sendMessage(Message.NewSongUntitled)
            return false
        }
        return try {
            _isSavingSong.update { true }
            val (fileName, writtenFileText) = withContext(NonCancellable) {
                songTextStore.songWriteMutex.withLock {
                    useCases.saveWithDraftImages(fileText) { kept ->
                        useCases.createSongFromText(kept).fileName.also { fileName -> songTextStore.updateSongTexts { it + (fileName to kept) } } to kept
                    }
                }
            }
            bringEditorTo(writtenText = editorTextOf(writtenFileText), fileName = NEW_SONG_FILE_NAME, text = text)
            _editorDraft.update { draft -> if (draft?.fileName == NEW_SONG_FILE_NAME) draft.copy(fileName = fileName) else draft }
            followNewSongCreated(fileName)
            editorKeyOf(fileName)?.let { songWriter.onWritten(it, writtenFileText) }
            // What was typed meanwhile is the file's from here on: a copy still of a new song would be saved as a second one.
            scope.launch { draftStore.store() }
            editorReturn.onSaved(fileName)
            true
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            println("Could not save the new song: ${exception.message}")
            messageSink.sendFailure(exception, Message.SaveFailed)
            false
        } finally {
            _isSavingSong.update { false }
        }
    }

    /** Puts [writtenText] in the editor of [fileName] in place of the saved [text], unless it was typed over meanwhile. */
    private fun bringEditorTo(writtenText: String, fileName: String, text: String) {
        val editor = openEditors.firstOrNull { it.fileName == fileName } ?: return
        if (writtenText != text) requests.ask(EditorTextEdit(editor.contentKey) { current -> if (current == text) writtenText else current })
    }

    /** [hasUnsavedEditorChanges] as of this moment, for a decision taken right after a write rather than drawn. */
    fun hasUnsavedEditorText() = _editorDraft.value?.let(::isUnsaved) == true

    private fun isUnsaved(draft: SongContent) = draft.text != songTextStore.songTexts.value[draft.fileName]?.let(::editorTextOf)

    /** The text of a file as the editor shows it, see [SongRenderer.editorTextOf]. */
    private fun editorTextOf(fileText: String) = songRenderer.editorTextOf(fileText, editorNotation)

    /** The editor's text as the file is to hold it, in the standard notation. */
    private fun fileTextOf(editorText: String) = songRenderer.fileTextOf(editorText, editorNotation)

    /**
     * The editor's unsaved text as a previous run left it, when the process ended without its way out. Once that
     * is settled, whatever leaves the editor with nothing unsaved takes the stored draft with it - a save, a discard, a revert,
     * the song deleted - so a crash after a save never brings back text that was saved, and what is typed is kept there while
     * it is being typed.
     */
    fun startRecovery() = scope.launch {
        try {
            editorDraftRecovery.complete(recoverEditorDraft())
        } finally {
            editorDraftRecovery.complete(false)
            _isEditorDraftRecoveryPending.value = false
        }
        images.followEditorText(_editorDraft.map { it?.text })
        launch { draftStore.follow(merge(_editorDraft, songTextStore.songTexts).map {}) }
        hasUnsavedEditorChanges.collect { if (!it) draftStore.store() }
    }

    /** Drops the fields kept for an editor, and its draft pictures (see [EditorImages.onEditorsChanged]), once no editor is left. */
    fun onBackStackChanged(previousTop: CampfireDestination?) {
        val hasEditor = openEditors.isNotEmpty()
        requests.onEditorsChanged(openEditors.mapTo(mutableSetOf()) { it.contentKey })
        images.onEditorsChanged(hasEditor = hasEditor, wasEditorOnTop = previousTop is CampfireDestination.SongEditor, isUnsaved = ::hasUnsavedEditorText)
        editorReturn.onBackStackChanged((previousTop as? CampfireDestination.SongEditor)?.fileName?.takeIf { !hasEditor && isSongShownOnTop(it) }, retainedEditorField?.second, hasEditor)
        if (!hasEditor) {
            retainedEditorField = null
            recoveredEditorField = null
        }
    }

    /** Lets go of the editor's text of [fileName] alone (a song just deleted, which nobody is asked to save): another song's may be open by then. */
    fun clearEditorDraft(fileName: String) = _editorDraft.update { draft -> draft?.takeUnless { it.fileName == fileName } }
}
