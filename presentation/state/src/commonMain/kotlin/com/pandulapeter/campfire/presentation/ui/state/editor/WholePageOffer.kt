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

import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.state.asState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * **Use the whole page**: a new song's editor opened on a page's text whose clutter the import cropped
 * (`ImportPlan.SongEntry.wholePageText`) offers the text the whole page converts to instead, since the crop may have
 * left out a line of the song. The editor may have no room to show the offer while the song is typed into, so it stands
 * through typing and saving until it is used or dismissed, or the editor is left. Nothing of it is written or kept past the
 * process; the field takes the whole page through its own editing, one undo step. It takes the place of all the editor
 * holds, so it is asked about where that is not what the page was read as any more ([isAsRead]).
 *
 * @param emitEdit Hands an edit to the open editor, see `EditorSession.requests`.
 */
class WholePageOffer(
    scope: CoroutineScope,
    private val emitEdit: (EditorTextEdit) -> Unit,
) {
    private val offered = MutableStateFlow<Offer?>(null)
    private val _cutAfterLines = MutableStateFlow<Int?>(null)

    /**
     * Of the page last offered: the lines the page model read where it left the rest of the page out unread
     * (`ImportPlan.SongEntry.cutAfterLines`), null where it cut nothing. Set by [offer] and kept once the offer is gone,
     * so the banner's sentence holds while it slides away; read only while [wholePageDraft] stands.
     */
    val cutAfterLines: StateFlow<Int?> = _cutAfterLines.asStateFlow()

    /** The whole page as the editor's text, while it is offered; null otherwise. */
    val wholePageDraft: StateFlow<String?> = offered.map { it?.wholePageDraft }.asState(scope, null)

    /**
     * Offers [wholePageDraft] to the new song's editor of [editorKey] that has been given [draft], or withdraws any offer where it is
     * null. Called once that editor is open. [cutAfterLines] is the page's [WholePageOffer.cutAfterLines].
     */
    fun offer(editorKey: String, draft: String, wholePageDraft: String?, cutAfterLines: Int?) {
        _cutAfterLines.value = cutAfterLines
        offered.value = wholePageDraft?.takeIf { it != draft }?.let { Offer(editorKey = editorKey, draft = draft, wholePageDraft = it) }
    }

    /** Whether [text], which the editor holds, is still what the cropped page was read as, so that using the whole one loses nothing. */
    fun isAsRead(text: String) = offered.value?.draft == text

    /** A save wrote the text [from] as [to], which is no change of the user's. */
    internal fun onRespelled(from: String, to: String) = offered.update { offer -> if (offer?.draft == from) Offer(offer.editorKey, to, offer.wholePageDraft) else offer }

    /** Puts the whole page in the editor in place of the text. */
    fun use() {
        val offer = offered.value ?: return
        offered.value = null
        emitEdit(EditorTextEdit(offer.editorKey) { offer.wholePageDraft })
    }

    /** What the first save says after it where the editor stays open with the offer standing, which may never have had the room to say so. */
    internal fun messageAtSave() = offered.value?.let { Message.PageCropped(cutAfterLines = _cutAfterLines.value) }

    fun dismiss() {
        offered.value = null
    }

    /** Withdraws the offer once its editor is not among the [openEditorKeys]. */
    internal fun onEditorsChanged(openEditorKeys: Set<String>) = offered.update { offer -> offer?.takeIf { it.editorKey in openEditorKeys } }

    private class Offer(val editorKey: String, val draft: String, val wholePageDraft: String)
}
