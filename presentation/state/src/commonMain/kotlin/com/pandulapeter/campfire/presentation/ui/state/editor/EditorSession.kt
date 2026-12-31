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
import com.pandulapeter.campfire.presentation.ui.navigation.keyedApartFrom
import com.pandulapeter.campfire.presentation.ui.navigation.openAsOnlyEditor
import com.pandulapeter.campfire.presentation.ui.platform.UncaughtErrorWatch
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.rendering.writtenKeyOfText
import com.pandulapeter.campfire.presentation.ui.state.PendingExit
import com.pandulapeter.campfire.presentation.ui.state.songText.SongTextStore
import com.pandulapeter.campfire.presentation.ui.state.asState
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
 * @param notation What the field is typed in, told of every change of the stack from here.
 * @param updateBackStack Changes the back stack, see `Navigator.updateBackStack`.
 * @param isSongShownOnTop Whether the screen on top is a details screen showing the song, see `Navigator.isSongShownOnTop`.
 * @param popBackStack Leaves the screen on top, see `Navigator.popBackStack`.
 * @param takePendingExit Takes the exit the unsaved changes question was asked for, see `AppExitController.takePendingExit`.
 * @param requestExit Closes the application, see `CampfireViewModel.requestExit`.
 * @param followNewSongCreated Puts the song the new song's first Save wrote under its editor, see
 *   `Navigator.followNewSongCreated`.
 * @param computation Where the draft is made ready for the disk, see [EditorDraftStore].
 * @param errors What tells whether an editor failed on the draft it was reopened on, see [EditorReopening].
 * @param images The pictures the editor's text names that are not in the library yet, let go of once no editor is left.
 */
class EditorSession(
    private val scope: CoroutineScope,
    private val dialogHost: DialogHost,
    private val messageSink: MessageSink,
    private val songTextStore: SongTextStore,
    private val songRenderer: SongRenderer,
    private val backStack: SnapshotStateList<CampfireDestination>,
    private val notation: EditorNotation,
    private val useCases: EditorUseCases,
    errors: UncaughtErrorWatch,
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

    val wholePage = WholePageOffer(scope = scope, emitEdit = { requests.ask(it) })

    /** The line song details shows the song at once the editor that saved it is left, see [EditorReturn]. */
    val editorReturn = EditorReturn()

    private val songWriter = EditorSongWriter(songTextStore = songTextStore, saveEditedSong = useCases.saveEditedSong, messageSink = messageSink)
    private val fileComparison = EditorFileComparison(songTextStore.songTexts, songWriter, editorKeyOf = ::editorKeyOf, fileNameOf = ::fileNameOf, editorTextOf = ::editorTextOf)
    private val draftStore = EditorDraftStore(saveEditorDraft = useCases.saveEditorDraft, unsavedDraft = { drawing.under(unsavedDraft()) }, computation = computation)
    val reopening = EditorReopening(scope = scope, errors = errors, store = draftStore::store)
    val drawing = DrawingDraft(songText = { songTextStore.songTexts.value[it] }, store = ::storeEditorDraft)
    val fields = EditorFields(isOpen = { fileNameOf(it) != null }, isUnsaved = { key, text -> fileNameOf(key)?.let { fileComparison.isUnsaved(SongContent(it, text)) } != false })

    /** True while the editor's text differs from what is on disk, which is what [navigateBack] asks before it leaves. */
    val hasUnsavedEditorChanges = combine(_editorDraft, songTextStore.songTexts) { draft, songTexts ->
        draft != null && fileComparison.isUnsaved(draft, songTexts)
    }.asState(scope, false)

    /** The last write of the editor's text (its Save action's or the `UnsavedChanges` dialog's), which closing the app waits for. */
    var currentSaveJob: Job? = null
        private set

    /** The save the `UnsavedChanges` dialog is waiting for, so that a second press of its Save does not start another. */
    private var editorLeaveJob: Job? = null

    /** True while the editor's text is being written, which it shows in place of its "Saved" label. */
    val isSavingSong get() = songWriter.isSaving

    /**
     * The notation the editor's field is written in, the reader's own: the file is converted out of the standard one
     * as it is opened ([SongRenderer.editorTextOf]) and back into it as it is saved ([SongRenderer.fileTextOf]). See [EditorNotation].
     */
    val editorNotation get() = notation.current

    /** Opens the editor over the song's details screen (put under it first where not on top), or asks about its text set aside ([reopening]). */
    fun openEditor(fileName: String, shouldStartInsideFirstSection: Boolean = false, addsBacking: Boolean = false, startLine: Int? = null) {
        if (backStack.lastOrNull() is CampfireDestination.SongEditor) return
        if (reopening.isHolding(fileName)) return dialogHost.showDialog(DialogType.SetAsideDraft)
        letGoOfCovered()
        pushEditor(CampfireDestination.SongEditor(fileName, shouldStartInsideFirstSection, addsBacking = addsBacking, startLine = startLine))
    }

    /**
     * Opens the editor on [song], a pasted, dropped or shared text that is one song the library does not hold, or pictures that
     * arrived alone ([ImportPlan.SongEntry.images], titled by the first one's name, kept as draft pictures; a text's own
     * pictures, which its import downloaded from the addresses it names, are kept as draft pictures too), with no file until its
     * first Save ([CampfireDestination.SongEditor.NEW_SONG_FILE_NAME]): shaped like a new song, with the [suggestion]'s title and
     * artist, or placeholders, for what it does not declare, the title selected to be typed over. It replaces an editor on top
     * (nothing unsaved: the import queue waits that out) or the import screen it was read under. The draft goes to disk at once, as
     * the only copy of a share the iOS share extension's inbox lets go of. False, opening nothing, where every picture was refused. A
     * cropped page offers its whole one ([WholePageOffer]), which keeps the header lines the crop's song is named by ([ImportPlan.SongEntry.pageTitle]).
     */
    suspend fun openNewSongEditor(song: ImportPlan.SongEntry, suggestion: PageTitle?): Boolean {
        val isPictureSong = song.isPictureSong
        val text = if (isPictureSong) images.pictureSongText(song.images) ?: return false else song.text.also { images.keepBrought(song.images) }
        val suggestion = suggestion ?: PageTitle(title = song.title, artist = null).takeIf { isPictureSong }
        // The lines the page heads its song with name it more surely than the share's subject, which may name the site.
        val pageSuggestion = song.pageHeaderOver(suggestion)
        notation.awaitPreferences()
        val placeholderTitle = LocalizedStrings.get(Res.string.new_song_placeholder_title)
        val fileDraft = useCases.newSongDraft(text, pageSuggestion, songRenderer::writtenKeyOfText)
        val wholePageFileDraft = song.wholePageText?.let { useCases.newSongDraft(it, suggestion, songRenderer::writtenKeyOfText) }
        // Nothing suspends from here to the stack's change, which holds the notation these are converted into.
        val draft = editorTextOf(fileDraft)
        val editor = CampfireDestination.SongEditor.newSong()
        letGoOfCovered()
        _editorDraft.value = SongContent(fileName = NEW_SONG_FILE_NAME, text = draft)
        updateBackStack {
            removeAll { it is CampfireDestination.SongEditor }
            if (lastOrNull() == CampfireDestination.ImportReport) removeAt(lastIndex)
            add(editor)
        }
        wholePage.offer(editorKey = editor.contentKey, draft = draft, wholePageDraft = wholePageFileDraft?.let(::editorTextOf), cutAfterLines = song.cutAfterLines)
        fields.retain(editor.contentKey, TextFieldState(initialText = draft, initialSelection = placeholderTitleSelection(draft, pageSuggestion?.title?.ifBlank { null } ?: placeholderTitle)))
        draftStore.store()
        return true
    }

    private fun pushEditor(editor: CampfireDestination.SongEditor) = updateBackStack { openAsOnlyEditor(editor, isSongShownOnTop = isSongShownOnTop(editor.fileName)) }

    /**
     * Lets go of the text of a covered editor another is about to take the place of. It is only ever unsaved where its file
     * has gone since, and then waits [reopening] as the only copy of the song.
     */
    private fun letGoOfCovered() {
        _editorDraft.value?.takeIf(fileComparison::isUnsaved)?.let { reopening.setAside(draftOf(it)) }
        _editorDraft.value = null
    }

    /** Of the stack as it is at one moment, since [unsavedDraft] is asked off the main thread: walking the list itself throws where it changes meanwhile. */
    private val openEditors get() = backStack.toList().filterIsInstance<CampfireDestination.SongEditor>()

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
        songWriter.onTextChanged(editorKey = editorKey, fileName = draft.fileName, isInFile = listOfNotNull(_editorDraft.value, draft).any(fileComparison::isInFile))
        _editorDraft.value = draft
        followFile()
    }

    /**
     * Reported by an editor once it is gone, whatever became of the text it had: a draft no editor is on goes with it. An
     * editor that is still on the stack is only being composed again (a rotation, a new theme), and its draft stands until
     * the new composition reports it: dropped in between, the moment would read as "nothing unsaved" to everything that
     * asks, the way out of the editor included.
     */
    fun onEditorClosed() = _editorDraft.update { draft -> draft?.takeIf { openEditors.any { editor -> editor.fileName == it.fileName } } }

    /** What tells the draft on the device now from any other, for the screen's saved state to hold beside its own text. */
    val storedDraftMark get() = draftStore.mark

    /** Whether the song's file is there to show in place of [text], saved with the screen beside [savedMark]: nothing was typed in it, or it was saved or discarded since ([EditorDraftStore.hasLetGoOf]). */
    fun isSettled(editorKey: String, text: String, savedMark: Int?, wasUnsaved: Boolean) = fileNameOf(editorKey)?.takeIf { it in songTextStore.songTexts.value }
        ?.let { !wasUnsaved || draftStore.hasLetGoOf(SongContent(fileName = it, text = fileTextOf(text)), savedMark) } == true

    /** Reported by the editor when it came back from a saved state that could not hold its unsaved text. */
    fun onEditorDraftLost() = messageSink.sendMessage(Message.EditorDraftLost)

    /**
     * The unsaved text, else what is set aside ([reopening]). Stored as the file would hold it rather than as the field
     * shows it, so that it means the same chords whatever the notation is by the time it is reopened.
     */
    internal fun unsavedDraft(): EditorDraft? = reopening.draftToStore(unsaved = _editorDraft.value?.takeIf(fileComparison::isUnsaved)?.let(::draftOf))

    private fun draftOf(content: SongContent) =
        EditorDraft(content.fileName, text = fileTextOf(fileComparison.textToKeep(content)), startingTextHash = songWriter.startOf(editorKeyOf(content.fileName))?.hash)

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
     * editor (an Android process restored on the draft's own has its text from the saved state, or for a long document from
     * [fields], and one restored on another song's has the draft set aside), not for a draft the file already holds, and not for one the editor failed on ([EditorReopening]). A file that is
     * gone is reopened all the same: the draft is all there is, and saving puts the file back, which is what an editor whose file
     * goes while it is open does too.
     */
    private suspend fun recoverEditorDraft(): Boolean {
        val stored = draftStore.adopt(useCases.readableEditorDraft())
        val draft = stored?.withDrawingsWritten(songTextStore, messageSink)
        // An editor restored on the draft's file is live with its text, which may be newer: it is never set aside under it.
        val restored = draft?.takeUnless { it.isDrawing }?.let { openEditors.firstOrNull { editor -> editor.fileName == it.fileName } }
        if (restored == null) return reopening.mayReopen(draft, isEditorOpen = openEditors.isNotEmpty()) && draft != null && reopen(draft)
        // Its saved state decides what the restored editor's field holds, but the draft is reported as its text before it composes,
        // so that the collector below does not take the stored draft for a stale one and delete a long document's only copy.
        reopening.onReopening(draft)
        notation.awaitPreferences()
        val text = editorTextOf(draft.text)
        songWriter.onRecovered(restored.contentKey, draft.startingTextHash)
        _editorDraft.value = SongContent(fileName = draft.fileName, text = text)
        fields.recovered = RecoveredEditorField(restored.contentKey, TextFieldState(initialText = text), draftStore.markOf(draft))
        reopening.onReopened(draft, restored.contentKey)
        return false
    }

    /** Opens the draft set aside, its question up until then: what waits for that to close (a shared song) opens an editor too. */
    fun openSetAsideDraft() {
        val draft = reopening.setAside.value ?: return dialogHost.dismissSheet(DialogType.SetAsideDraft)
        scope.launch {
            if (!reopen(draft) { dialogHost.visibleDialog.value == DialogType.SetAsideDraft && backStack.lastOrNull() !is CampfireDestination.SongEditor }) openEditor(draft.fileName)
            dialogHost.dismissSheet(DialogType.SetAsideDraft)
        }
    }

    /** Opens the editor on [draft] while it [isWanted], answering false only where the file already holds it. */
    private suspend fun reopen(draft: EditorDraft, isWanted: () -> Boolean = { true }): Boolean {
        reopening.onReopening(draft)
        val isNewSong = draft.fileName == NEW_SONG_FILE_NAME
        val fileText = if (isNewSong) null else songTextStore.readSongText(draft.fileName)
        // The draft is in the file's notation and the field shows the reader's, which only the preferences can say.
        notation.awaitPreferences()
        if (!isWanted()) return true.also { reopening.onReopeningCalledOff() }
        val text = editorTextOf(draft.text)
        if (fileText != null && editorTextOf(fileText) == text) {
            reopening.onReopened(draft, editorKey = null)
            draftStore.store()
            return false
        }
        fileText?.let { songTextStore.updateSongTexts { texts -> texts + (draft.fileName to it) } }
        // The draft is the editor's before the editor exists, so that nothing asking whether there is unsaved text in
        // the moments before it composes - a pause, the update gate - hears "no".
        val editor = if (isNewSong) CampfireDestination.SongEditor.newSong() else CampfireDestination.SongEditor(fileName = draft.fileName).keyedApartFrom(openEditors)
        songWriter.onRecovered(editor.contentKey, draft.startingTextHash)
        reopening.onReopened(draft, editor.contentKey)
        letGoOfCovered()
        _editorDraft.value = SongContent(fileName = draft.fileName, text = text)
        pushEditor(editor)
        // Taken by the editor as its field, see LoadedSongEditor, the same way a field it retained across a rotation is.
        fields.retain(editor.contentKey, TextFieldState(initialText = text))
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
        val fileName = (_editorDraft.value ?: return leaveEditorWithoutSaving()).fileName
        val runningSave = currentSaveJob
        editorLeaveJob = scope.launch {
            val isSaved = writeUnsavedAfter(runningSave)
            when {
                !isSaved -> dialogHost.dismissSheet(DialogType.UnsavedChanges)
                dialogHost.visibleDialog.value == DialogType.UnsavedChanges -> leaveEditor()
                fileName == NEW_SONG_FILE_NAME -> wholePage.messageAtSave()?.let { listOf(Message.SongSaved, it).forEach(messageSink::sendMessageOnce) }
            }
        }.also { currentSaveJob = it }
    }

    /** The "Discard" answer of the unsaved changes dialog, and the only way typed text is ever thrown away. */
    fun leaveEditorWithoutSaving() {
        editorReturn.onDiscarded()
        leaveEditor()
    }

    /** The confirmed "Revert" action of the editor: its text goes back to the file as last read or written, as one more undo step. */
    fun revertEditorChanges() {
        dialogHost.dismissDialog()
        val editor = openEditors.lastOrNull() ?: return
        requests.ask(
            EditorTextEdit(editorKey = editor.contentKey, isSelectionMapped = false) { current -> songTextStore.songTexts.value[editor.fileName]?.let(::editorTextOf) ?: current },
        )
    }

    private fun leaveEditor() {
        // Taken before the dialog is dismissed, which would otherwise report this exit as cancelled. Closing the app is asked
        // for again, for what else it may have to ask about (an import still being read).
        val exit = takePendingExit()
        // The draft goes first: with it still there, popping the editor would only ask the same question again.
        _editorDraft.update { null }
        dialogHost.dismissDialog()
        popBackStack()
        exit?.let { if (it.isClosingApp) requestExit(it.exit, it.onCancelled) else it.exit() }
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
            if (isAllSaved && dialogHost.visibleDialog.value == DialogType.UnsavedChanges) return@launch leaveEditor()
            if (fileName == NEW_SONG_FILE_NAME) wholePage.messageAtSave()?.let(messageSink::sendMessageOnce)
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
    private suspend fun writeEditorText(fileName: String, text: String) = if (fileName == NEW_SONG_FILE_NAME) writeNewSong(text) else songWriter.saving(fileName) {
        val start = songWriter.startOf(editorKeyOf(fileName))
        val fileText = songRenderer.fileTextOf(text, editorNotation, replacedFileText = songTextStore.songTexts.value[fileName])
        val written = withContext(NonCancellable) {
            val write: suspend (String) -> SongContent = { name -> useCases.saveWithDraftImages(fileText) { kept -> SongContent(name, kept).also { songWriter.write(start, it) } } }
            images.trackSave { songTextStore.inTurn(songTextStore.following(fileName)) { name -> name?.let { write(it) } } }
        }
        // A chord typed in a second spelling (a German Bb, a ♭) is written the one way the file holds it, and a picture
        // may take another name, so the field is brought to what was written, or it would never stop being unsaved.
        written?.let {
            editorReturn.onSaved(it.fileName)
            bringEditorTo(writtenText = editorTextOf(it.text), fileName = it.fileName, text = text)
        }
        written != null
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
        return songWriter.saving(NEW_SONG_FILE_NAME) {
            val (fileName, writtenFileText) = withContext(NonCancellable) {
                songTextStore.songWriteMutex.withLock {
                    useCases.saveWithDraftImages(fileText) { kept ->
                        useCases.createSongFromText(kept).fileName.also { fileName -> songTextStore.updateSongTexts { it + (fileName to kept) } } to kept
                    }
                }
            }
            bringEditorTo(writtenText = editorTextOf(writtenFileText), fileName = NEW_SONG_FILE_NAME, text = text)
            followSongRename(from = NEW_SONG_FILE_NAME, to = fileName)
            followNewSongCreated(fileName)
            editorKeyOf(fileName)?.let { songWriter.onWritten(it, writtenFileText) }
            // What was typed meanwhile is the file's from here on: a copy still of a new song would be saved as a second one.
            scope.launch { draftStore.store() }
            editorReturn.onSaved(fileName)
            true
        }
    }

    /** What is typed in the song file [from], a new song with no file included, goes on under the name [to]. */
    fun followSongRename(from: String, to: String) = _editorDraft.update { draft -> if (draft?.fileName == from) draft.copy(fileName = to) else draft }

    /** Puts [writtenText] in the editor of [fileName] in place of the saved [text], unless it was typed over meanwhile. */
    private fun bringEditorTo(writtenText: String, fileName: String, text: String) {
        val editor = openEditors.firstOrNull { it.fileName == fileName } ?: return
        if (writtenText == text) return
        wholePage.onRespelled(from = text, to = writtenText)
        requests.ask(EditorTextEdit(editor.contentKey) { current -> if (current == text) writtenText else current })
    }

    /** Has the open editor, a covered one once it is shown again, take the text its file has now where nothing was typed in it. */
    private fun followFile() {
        _editorDraft.value?.let(fileComparison::followingEdit)?.let(requests::ask)
    }

    /** [hasUnsavedEditorChanges] as of this moment, for a decision taken right after a write rather than drawn. */
    fun hasUnsavedEditorText() = _editorDraft.value?.let(fileComparison::isUnsaved) == true

    /** The text of a file as the editor shows it, see [SongRenderer.editorTextOf]. */
    private fun editorTextOf(fileText: String) = songRenderer.editorTextOf(fileText, editorNotation)

    /** The editor's text as the file is to hold it, in the standard notation. */
    private fun fileTextOf(editorText: String) = songRenderer.fileTextOf(editorText, editorNotation)

    /**
     * The editor's unsaved text as a previous run left it, when the process ended without its way out. Once that
     * is settled, whatever leaves the editor with nothing unsaved takes the stored draft with it - a save, a discard, a revert,
     * the song deleted - so no crash brings back text that was saved, and what is typed is kept there as it is typed.
     */
    fun startRecovery() = scope.launch {
        try {
            editorDraftRecovery.complete(recoverEditorDraft())
        } finally {
            editorDraftRecovery.complete(false)
            _isEditorDraftRecoveryPending.value = false
        }
        launch { songTextStore.songTexts.collect { followFile() } }
        images.followEditorText(reopening.withTextsSetAside(_editorDraft.map { it?.text }))
        launch { draftStore.follow(merge(_editorDraft, songTextStore.songTexts, drawing.current).map {}) }
        hasUnsavedEditorChanges.collect { if (!it) draftStore.store() }
    }

    /** Holds [notation] while an editor is open, and drops the fields and draft pictures ([images]) kept for one once none is left. */
    fun onBackStackChanged(previousTop: CampfireDestination?) {
        notation.take()
        val editorKeys = openEditors.mapTo(mutableSetOf()) { it.contentKey }
        val hasEditor = editorKeys.isNotEmpty()
        onEditorClosed() // Which nobody reports of one gone from under another screen.
        requests.onEditorsChanged(editorKeys)
        wholePage.onEditorsChanged(editorKeys)
        songWriter.onEditorsChanged(editorKeys)
        reopening.onEditorsChanged(editorKeys)
        images.onEditorsChanged(hasEditor = hasEditor, wasEditorOnTop = previousTop is CampfireDestination.SongEditor) { hasUnsavedEditorText() || reopening.setAside.value != null }
        editorReturn.onBackStackChanged((previousTop as? CampfireDestination.SongEditor)?.fileName?.takeIf { !hasEditor && isSongShownOnTop(it) }, fields.retained, hasEditor)
        if (!hasEditor) fields.clear()
        notation.release()
    }

    /** Lets go of the editor's text of [fileName] alone (a song just deleted, which nobody is asked to save): another song's may be open by then. */
    fun clearEditorDraft(fileName: String) = _editorDraft.update { draft -> draft?.takeUnless { it.fileName == fileName } }
}
