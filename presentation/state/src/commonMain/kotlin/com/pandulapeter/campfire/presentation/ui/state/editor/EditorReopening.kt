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

import com.pandulapeter.campfire.data.model.song.EditorDraft
import com.pandulapeter.campfire.presentation.ui.platform.UncaughtErrorWatch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Keeps a text that breaks the editor it is reopened in from doing so at every start. A start reopens the editor on the stored
 * draft, watched by [errors] for as long as that editor is open; once an error nothing caught was seen meanwhile, whether the app
 * went on after it or not, the next start leaves the draft [setAside], and only the user opens or deletes it. An ending
 * without such an error says nothing against the text, so it is reopened again however soon the app ended.
 *
 * @param store Brings the draft on the device in line, answering why it is not, null where it is, see [EditorDraftStore.store].
 */
class EditorReopening internal constructor(
    private val scope: CoroutineScope,
    private val errors: UncaughtErrorWatch,
    private val store: suspend () -> Exception?,
) {
    private val _setAside = MutableStateFlow<EditorDraft?>(null)

    /** The draft waiting for the user's answer, null for none. */
    val setAside: StateFlow<EditorDraft?> = _setAside.asStateFlow()

    /** The editor [errors] watches. */
    private var watchedKey: String? = null

    /**
     * Whether this start may reopen the editor on [draft], the one on the device; one it may not is [setAside], as one is where
     * the stack Android brought back has another song's editor ([isEditorOpen]) in the only place for it. The error is
     * forgotten only once the device holds the draft as set aside, so that a full disk does not lose the answer.
     */
    internal suspend fun mayReopen(draft: EditorDraft?, isEditorOpen: Boolean): Boolean {
        errors.isOn = false
        if (draft == null) {
            errors.forget()
            return false
        }
        if (!draft.isSetAside && !errors.hasSeenError && !isEditorOpen) return true
        println("Editor: the unsaved text is set aside, not reopened")
        hold(draft)
        if (store() == null) errors.forget()
        return false
    }

    /**
     * Called before anything reads the text of [draft], any part of which may be what fails: until [onReopened], the draft stays
     * [setAside], where nothing writes over it.
     */
    internal fun onReopening(draft: EditorDraft) {
        errors.isOn = true
        hold(draft)
    }

    private fun hold(draft: EditorDraft) {
        _setAside.value = draft.copy(isSetAside = true)
    }

    /** The editor of [editorKey] takes over [draft], or nothing has to where it is null. What was set aside under it is next. */
    internal fun onReopened(draft: EditorDraft, editorKey: String?) {
        watchedKey = editorKey
        errors.isOn = editorKey != null
        _setAside.value = draft.setAside
    }

    /** The draft of [onReopening] stays [setAside] after all. */
    internal fun onReopeningCalledOff() {
        errors.isOn = watchedKey != null
    }

    internal fun onEditorsChanged(openEditorKeys: Set<String>) {
        if (watchedKey == null || watchedKey in openEditorKeys) return
        watchedKey = null
        errors.isOn = false
    }

    /**
     * Whether a text of [fileName] is set aside, which then is the one asked about: its editor would show the file, older than
     * the text, as if that were all there is.
     */
    internal fun isHolding(fileName: String): Boolean {
        if (_setAside.value?.all.orEmpty().none { it.fileName == fileName }) return false
        changeHeld { held -> held.sortedByDescending { it.fileName == fileName } }
        return true
    }

    /** [draft], which no editor is left to hold, waits beside what is [setAside], stored with the text of the editor that takes its place. */
    internal fun setAside(draft: EditorDraft) {
        println("Editor: the text of a song whose file is gone is set aside")
        changeHeld { held -> held + draft.copy(isSetAside = true) }
    }

    /** The texts [setAside] of the song file [from] go on under the name it is renamed [to]. */
    fun followSongRename(from: String, to: String) {
        changeHeld { held -> held.map { if (it.fileName == from) it.copy(fileName = to) else it } }
        scope.launch { val _ = store() }
    }

    /** The texts [setAside] of a song just deleted go with it, as the open editor's does: its deletion keeps them ([unsavedTextsOf]). */
    fun onSongDeleted(fileName: String) {
        changeHeld { held -> held.filter { it.fileName != fileName } }
        scope.launch { val _ = store() }
    }

    /**
     * The unsaved [texts] of a deleted song that is back wait beside what is [setAside], throwing where the device cannot keep them. One
     * that is there already is not taken twice.
     */
    suspend fun takeBack(texts: List<EditorDraft>) {
        println("Editor: the unsaved text of a restored song is back, set aside")
        changeHeld { held -> held + texts.filter { text -> held.none { it.fileName == text.fileName && it.text == text.text } }.map { it.copy(isSetAside = true) } }
        store()?.let { throw it }
    }

    private fun changeHeld(change: (List<EditorDraft>) -> List<EditorDraft>) = _setAside.update { setAside ->
        change(setAside?.all.orEmpty().toList()).stacked()
    }

    /** What the device is to hold: [unsaved], the open editor's text, with what is [setAside] kept beside it. */
    internal fun draftToStore(unsaved: EditorDraft?) = unsaved?.copy(setAside = _setAside.value) ?: _setAside.value

    /** [text] with every text [setAside], whose pictures are kept as the open editor's are; null for neither. */
    internal fun withTextsSetAside(text: Flow<String?>) = combine(text, _setAside) { open, setAside ->
        (listOfNotNull(open) + setAside?.all.orEmpty().map { it.text }).ifEmpty { null }?.joinToString("\n")
    }

    /** The user's answer to delete the draft [setAside]. Its pictures go with the next start's tidying. */
    fun delete() {
        println("Editor: the unsaved text set aside is deleted")
        _setAside.value = _setAside.value?.setAside
        scope.launch { val _ = store() }
    }

    /** Every text [setAside] goes with the library they were typed in. */
    suspend fun deleteAll() {
        _setAside.value = null
        val _ = store()
    }
}

/** What was typed in the song [fileName] and never saved, in its editor or set aside, each text alone: what its deletion is to keep. */
fun EditorSession.unsavedTextsOf(fileName: String): List<EditorDraft> =
    unsavedDraft()?.all.orEmpty().filter { it.fileName == fileName }.map { it.copy(setAside = null) }.toList()

/** These as one draft, each [EditorDraft.setAside] under the one before it; null for none. */
internal fun List<EditorDraft>.stacked() = foldRight(null as EditorDraft?) { draft, under -> draft.copy(setAside = under) }
