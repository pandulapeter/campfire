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
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.ui.state.DebouncedPreference
import com.pandulapeter.campfire.presentation.ui.state.asState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/**
 * The Backing screen's draft ([BackingDraftText]), kept on the device as `UserPreferences.backingDraft` so that it
 * survives a restart, written once it holds still like every dragged preference ([preference]), and never synced or
 * written into the library. Before anything is changed on the screen it is the first built-in style of 4/4 over the
 * starting grid, written nowhere.
 *
 * Its edits can be undone and redone ([undo], [redo]): the last [MAX_UNDO_STEPS] texts before them are kept in memory
 * only, so that they survive switching tabs and leaving the screen, not a restart, after which the stored draft is the
 * start of an empty history.
 *
 * @param readBuiltInStyle Reads a built-in style by id, [BuiltInBackingStyles.read] outside the tests.
 */
class BackingDraft(
    scope: CoroutineScope,
    userPreferences: StateFlow<UserPreferences?>,
    private val preference: DebouncedPreference<String>,
    readBuiltInStyle: suspend (String) -> BackingStyle?,
) {
    private val startingText = MutableStateFlow<String?>(null)

    /** The draft's text, or null until the preferences are read and the starting style with them. */
    val text: StateFlow<String?> = combine(userPreferences, preference.pending, startingText) { preferences, pending, starting ->
        pending ?: preferences?.backingDraft ?: starting.takeIf { preferences != null }
    }.asState(scope, null)

    private val undoTexts = ArrayDeque<String>()
    private val redoTexts = ArrayDeque<String>()
    private var lastMerge: Any? = null
    private val _canUndo = MutableStateFlow(false)
    private val _canRedo = MutableStateFlow(false)

    /** Whether an edit can be undone. */
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    /** Whether an undone edit can be made again, until the next edit. */
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    /** The draft as it is now: the edit not written yet, else [text]. */
    val current get() = preference.pending.value ?: text.value

    /**
     * Changes the draft as it is now, not as a screen last drew it, so that two edits handled before the screen draws
     * again both reach it; returns the text written, or null where nothing changed (or there is no draft yet). The text
     * is written once it has held still, naming its key where it names none ([BackingDraftText.withKeyNamed]): every
     * edit of a draft kept from before it had one writes it. Called on the main thread only, which makes the
     * read-modify-write atomic for its callers; [change] must be pure.
     *
     * @param merge What makes this edit one with the edit before it for [undo], where both name it: the steps of a
     *   tempo or a key, the picks of one opening of the time signature sheet. Null for an edit of its own.
     */
    fun update(merge: Any? = null, change: (String) -> String): String? {
        val current = current ?: return null
        val changed = BackingDraftText.withKeyNamed(readingOf(change(current)))
        if (changed == current) return null
        if (merge == null || merge != lastMerge) undoTexts.push(current)
        lastMerge = merge
        redoTexts.clear()
        return write(changed)
    }

    /** Puts the draft back as it was before the last edit; returns the text, or null where there is nothing to undo. */
    fun undo() = move(from = undoTexts, to = redoTexts)

    /** Makes the last edit undone again; returns the text, or null where there is nothing to redo. */
    fun redo() = move(from = redoTexts, to = undoTexts)

    private fun move(from: ArrayDeque<String>, to: ArrayDeque<String>): String? {
        val current = current ?: return null
        val text = from.removeLastOrNull() ?: return null
        to.push(current)
        // An undo ends a merge, so that a tempo step after one is an edit of its own.
        lastMerge = null
        return write(text)
    }

    private fun ArrayDeque<String>.push(text: String) {
        addLast(text)
        if (size > MAX_UNDO_STEPS) removeFirstOrNull()
    }

    private fun write(text: String): String {
        preference.set(text)
        _canUndo.value = undoTexts.isNotEmpty()
        _canRedo.value = redoTexts.isNotEmpty()
        readingOf(text)
        return text
    }

    private var lastReading: BackingDraftReading? = null

    /**
     * The reading of [text]: the one kept where [text] is the last text read, which every text the draft writes is
     * ([write]), so that the screen drawing it and the next edit's own reading of it parse nothing; a new one, kept,
     * otherwise. Only the last text's is kept: an undo writing an older text again costs one parse, never a growing
     * cache. A memo of a pure function, so composition may call it: calling it twice, or from a composition thrown away,
     * changes no answer. Called on the main thread only, as [update] is.
     */
    fun readingOf(text: String): BackingDraftReading =
        lastReading?.takeIf { it.text == text } ?: BackingDraftReading(text).also { lastReading = it }

    init {
        scope.launch {
            // A missing or unreadable file only costs the starting style: the draft then plays the automatic one.
            val style = BuiltInBackingStyles.ids.firstNotNullOfOrNull { id ->
                try {
                    readBuiltInStyle(id)?.takeIf { it.fits(TimeSignature.COMMON_TIME) }
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    null
                }
            }
            startingText.value = BackingDraftText.of(bpm = MetronomePattern.DEFAULT_BPM, style = style)
        }
    }

    companion object {

        /** How many edits back an undo reaches, the oldest let go of first. */
        const val MAX_UNDO_STEPS = 50
    }
}
