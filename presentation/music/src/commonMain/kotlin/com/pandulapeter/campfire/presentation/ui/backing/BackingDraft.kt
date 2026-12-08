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
import com.pandulapeter.campfire.data.model.groove.GrooveOrigin
import com.pandulapeter.campfire.data.model.groove.StoredBackingDraft
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/**
 * The Backing screen's draft ([BackingDraftText]), kept on the device in a file of its own (`SaveBackingDraftUseCase`)
 * so that it survives a restart, written once it holds still ([storedWrite]), and never synced or written into the
 * library. Before anything is changed on the screen it is the first built-in style of 4/4 over the starting grid,
 * written nowhere. Where its groove came from ([origin]) is kept with it, since the text cannot say.
 *
 * Its edits can be undone and redone ([undo], [redo]): the last [MAX_UNDO_STEPS] texts before them are kept in memory
 * only, so that they survive switching tabs and leaving the screen, not a restart, after which the stored draft is the
 * start of an empty history.
 *
 * @param loadStored Reads the draft and its origin a previous run left, null where there is none (`GetBackingDraftUseCase`).
 * @param storedWrite What writes the draft and its origin once they hold still, and on the way out (`PendingWrites.write`).
 * @param readBuiltInStyle Reads a built-in style by id, [BuiltInBackingStyles.read] outside the tests.
 * @param namesKey Whether an edit names the key its chords tell where the text names none ([update]): the groovebox's
 *   draft does; Edit backing's working text, a song's own file, does not, since the groovebox writes nothing but its
 *   grids, its style, and `{time}` into a song.
 */
class BackingDraft(
    private val scope: CoroutineScope,
    loadStored: suspend () -> StoredBackingDraft?,
    private val storedWrite: (StoredBackingDraft) -> Unit,
    private val readBuiltInStyle: suspend (String) -> BackingStyle?,
    private val namesKey: Boolean = true,
) {
    private val _text = MutableStateFlow<String?>(null)

    /** The draft's text, or null until the stored one is read (and, where there is none, the starting style). */
    val text: StateFlow<String?> = _text.asStateFlow()

    private val _settled = MutableStateFlow<String?>(null)

    /**
     * The text the readers and the player take: the draft's, except that typing reaches it only once it rests for
     * [TYPING_REST_MILLIS], so that a chord half typed is neither read nor heard, and the loop never stutters through one.
     */
    val settled: StateFlow<String?> = _settled.asStateFlow()

    private var settling: Job? = null

    private val _origin = MutableStateFlow<GrooveOrigin?>(null)

    /**
     * Where the draft's groove came from: a built-in's id or a library groove's file name, which the screen names it by
     * and compares it with, and which Save writes over. Set by a groove picked ([pick]) and by a save ([saved]); an undo
     * or a redo puts back the one its text had, so that undoing a pick names the groove before it again.
     */
    val origin: StateFlow<GrooveOrigin?> = _origin.asStateFlow()

    /**
     * Whether a run of typing may end by resting: always, but in a UI test, which holds it back around two edits meant
     * as one run, since a slow machine can take longer than [TYPING_REST_MILLIS] between them. A rest held back ends as
     * soon as it is let go of.
     */
    internal val isTypingRestAllowed = MutableStateFlow(true)

    private val undoTexts = ArrayDeque<Entry>()
    private val redoTexts = ArrayDeque<Entry>()
    private var lastMerge: Any? = null
    private val _canUndo = MutableStateFlow(false)
    private val _canRedo = MutableStateFlow(false)

    /** Whether an edit can be undone. */
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    /** Whether an undone edit can be made again, until the next edit. */
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    /** The draft as it is now, the last edit in it whether or not it is written yet. */
    val current get() = _text.value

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
    fun update(merge: Any? = null, change: (String) -> String): String? = update(merge = merge, origin = _origin.value, change = change)

    /**
     * Writes what [change] makes of the draft as a groove picked from [origin] (or one started over), an edit of its
     * own, the origin undone with it. A pick that leaves the text as it was (the groove the draft holds unchanged) still
     * takes its origin, which no undo step is needed for.
     */
    fun pick(origin: GrooveOrigin?, change: (String) -> String): String? {
        val written = update(merge = null, origin = origin, change = change)
        if (written == null && _origin.value != origin) saved(origin)
        return written
    }

    private fun update(merge: Any?, origin: GrooveOrigin?, change: (String) -> String): String? {
        val current = current ?: return null
        val changed = change(current).let { if (namesKey) BackingDraftText.withKeyNamed(readingOf(it)) else it }
        if (changed == current) return null
        if (merge == null || merge != lastMerge) undoTexts.push(Entry(current, _origin.value))
        lastMerge = merge
        redoTexts.clear()
        return write(changed, origin)
    }

    /** Makes [origin] the draft's, the text untouched and no undo step taken: what a save of the groove wrote it as. */
    fun saved(origin: GrooveOrigin?) {
        val current = current ?: return
        _origin.value = origin
        storedWrite(StoredBackingDraft(current, origin))
    }

    /** What the draft starts as with none stored, which Start over goes back to, and where its groove came from. */
    suspend fun starting(): StoredBackingDraft {
        // A missing or unreadable file only costs the starting style: the draft then plays the automatic one.
        val (id, style) = BuiltInBackingStyles.ids.firstNotNullOfOrNull { id ->
            try {
                readBuiltInStyle(id)?.takeIf { it.fits(TimeSignature.COMMON_TIME) }?.let { id to it }
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                null
            }
        } ?: (null to null)
        return StoredBackingDraft(text = BackingDraftText.of(bpm = MetronomePattern.DEFAULT_BPM, style = style), origin = id?.let(GrooveOrigin::BuiltIn))
    }

    /**
     * Makes [text], typed into the Text side, the draft at once (the field, the history, and the file), and [settled]
     * once typing rests, when [onSettled] gets it. A run of typing is one step of the history, ended by its rest, any
     * other edit, an undo, or a redo, each of which settles the draft at once, its typing included, and drops the
     * pending [onSettled]. Written as typed, never with a key named for it ([update] names one), which would put back a
     * line being typed over.
     */
    fun type(text: String, onSettled: (String) -> Unit) {
        val current = current ?: return
        if (text == current) return
        if (lastMerge != Typing) undoTexts.push(Entry(current, _origin.value))
        lastMerge = Typing
        redoTexts.clear()
        write(text, _origin.value, isTyped = true)
        settling = scope.launch {
            delay(TYPING_REST_MILLIS)
            isTypingRestAllowed.first { it }
            settling = null
            if (lastMerge == Typing) lastMerge = null
            settle(text)
            onSettled(text)
        }
    }

    /** What a run of typing merges by. */
    private data object Typing

    /** A step of the history: a text, and the origin it had. */
    private data class Entry(val text: String, val origin: GrooveOrigin?)

    /** Puts the draft back as it was before the last edit; returns the text, or null where there is nothing to undo. */
    fun undo() = move(from = undoTexts, to = redoTexts)

    /** Makes the last edit undone again; returns the text, or null where there is nothing to redo. */
    fun redo() = move(from = redoTexts, to = undoTexts)

    private fun move(from: ArrayDeque<Entry>, to: ArrayDeque<Entry>): String? {
        val current = current ?: return null
        val entry = from.removeLastOrNull() ?: return null
        to.push(Entry(current, _origin.value))
        // An undo ends a merge, so that a tempo step after one is an edit of its own.
        lastMerge = null
        return write(entry.text, entry.origin)
    }

    private fun ArrayDeque<Entry>.push(entry: Entry) {
        addLast(entry)
        if (size > MAX_UNDO_STEPS) removeFirstOrNull()
    }

    private fun write(text: String, origin: GrooveOrigin?, isTyped: Boolean = false): String {
        settling?.cancel()
        settling = null
        _text.value = text
        _origin.value = origin
        storedWrite(StoredBackingDraft(text, origin))
        _canUndo.value = undoTexts.isNotEmpty()
        _canRedo.value = redoTexts.isNotEmpty()
        if (!isTyped) settle(text)
        return text
    }

    private fun settle(text: String) {
        _settled.value = text
        readingOf(text)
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
            val start = loadStored() ?: starting()
            // The origin first, so that the text's first reader already knows where its groove came from.
            _origin.value = start.origin
            _text.value = start.text
            _settled.value = start.text
        }
    }

    companion object {

        /** How many edits back an undo reaches, the oldest let go of first. */
        const val MAX_UNDO_STEPS = 50

        /** How long typing rests before what it typed is read and heard: past a typist's pause between keys, short of a wait. */
        const val TYPING_REST_MILLIS = 400L
    }
}
