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
import com.pandulapeter.campfire.data.model.style.StyleOrigin
import com.pandulapeter.campfire.data.model.style.StoredBackingDraft
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The Backing screen's draft ([BackingDraftText]), kept on the device in a file of its own (`SaveBackingDraftUseCase`)
 * so that it survives a restart, written once it holds still ([storedWrite]), and never synced or written into the
 * library. Before anything is changed on the screen it is the first built-in style of 4/4 over the starting grid,
 * written nowhere. Where its style came from ([origin]) is kept with it, since the text cannot say.
 *
 * Its edits can be undone and redone ([undo], [redo]): the last [MAX_UNDO_STEPS] texts before them are kept in memory
 * only, so that they survive switching tabs and leaving the screen, not a restart, after which the stored draft is the
 * start of an empty history.
 *
 * @param loadStored Reads the draft and its origin a previous run left, null where there is none (`GetBackingDraftUseCase`).
 *   Where it throws (a draft that could be neither read nor set aside), the draft starts as it does with none, and nothing
 *   is written for the rest of the run: the stored one is somebody's work that a later start may read, which an edit of
 *   the starting draft would write over.
 * @param storedWrite What writes the draft and its origin once they hold still, and on the way out (`PendingWrites.write`).
 * @param readBuiltInStyle Reads a built-in style by id, [BuiltInBackingStyles.read] outside the tests.
 * @param namesKey Whether an edit names the key its chords tell where the text names none ([update]): the groovebox's
 *   draft does; the editor's Backing pane's, a song's own file, does not, since the groovebox writes nothing but its
 *   grids, its style, and `{time}` into a song.
 * @param field Where the song editor's Backing page writes every edit, the field's own history being the text's one
 *   ([BackingDraftField]); none for the groovebox, whose history is the draft's own.
 */
class BackingDraft(
    private val scope: CoroutineScope,
    loadStored: suspend () -> StoredBackingDraft?,
    private val storedWrite: (StoredBackingDraft) -> Unit,
    private val readBuiltInStyle: suspend (String) -> BackingStyle?,
    private val namesKey: Boolean = true,
    private val field: BackingDraftField? = null,
) {
    /** Set where the stored draft could not be read ([loadStored] threw), which holds every write back for the run. */
    private var isStoredUnread = false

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

    private val _origin = MutableStateFlow<StyleOrigin?>(null)

    /**
     * Where the draft's style came from: a built-in's id or a library style's file name, which the screen names it by
     * and compares it with, and which Save writes over. Set by a style picked ([pick]) and by a save ([saved]); an undo
     * or a redo puts back the one its text had, so that undoing a pick names the style before it again.
     */
    val origin: StateFlow<StyleOrigin?> = _origin.asStateFlow()

    private val _styleOrigins = MutableStateFlow<Map<String, StyleOrigin>>(emptyMap())

    /**
     * Where each style a section plays other than the song's came from, by the name the draft names it: kept, undone, and
     * written as [origin] is, and let go of once no section names the style.
     */
    val styleOrigins: StateFlow<Map<String, StyleOrigin>> = _styleOrigins.asStateFlow()

    /** Where the style named [styleName] came from: [origin] for the song's (or [styleName] null), else [styleOrigins]'. */
    fun originOf(styleName: String?): StyleOrigin? {
        val songs = current?.let { readingOf(it).style?.name }
        return if (styleName == null || styleName == songs) _origin.value else _styleOrigins.value[styleName]
    }

    /**
     * Whether a run of typing may end by resting: always, but in a UI test, which holds it back around two edits meant
     * as one run, since a slow machine can take longer than [TYPING_REST_MILLIS] between them. A rest held back ends as
     * soon as it is let go of.
     */
    internal val isTypingRestAllowed = MutableStateFlow(true)

    /**
     * The style its session edits at the current text (`BackingSession.editedStyle`), kept with each step of the history
     * as the origins are, so that an undo or a redo puts back the style that was edited at the text it puts back: a style
     * renamed or created, undone, is edited under the name the text holds again. Set by the session alone.
     */
    var editedStyleName: String? = null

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
    fun update(merge: Any? = null, change: (String) -> String): String? = update(merge = merge, origins = { origins }, change = change)

    /**
     * Writes what [change] makes of the draft as a style picked from [origin] (or one started over), an edit of its
     * own, the origin undone with it: the origin of the style named [styleName] in the text written, the song's where that
     * is null. A pick that leaves the text as it was (the style the draft holds unchanged) still takes its origin, which
     * no undo step is needed for. [merge] as [update] takes it: a new style and the name it is first given are one step.
     */
    fun pick(origin: StyleOrigin?, styleName: String? = null, merge: Any? = null, change: (String) -> String): String? {
        val written = update(merge = merge, origins = { text -> origins.with(readingOf(text), styleName, origin) }, change = change)
        if (written == null && originOf(styleName) != origin) saved(origin, styleName)
        return written
    }

    /**
     * Writes what [change] makes of the draft as the style named [from] renamed [to], an edit of its own: the origin of
     * the style moves to its new name, undone with it, or with the edit before it naming the same [merge].
     */
    fun renamed(from: String, to: String, merge: Any? = null, change: (String) -> String): String? =
        update(merge = merge, origins = { text -> origins.renamed(from, to).keptFor(readingOf(text)) }, change = change)

    /** Whether an edit naming [merge] would be one undo step with the last one ([update]), so that a run is logged once. */
    fun continues(merge: Any?) = merge != null && merge == lastMerge

    private fun update(merge: Any?, origins: (String) -> Origins, change: (String) -> String): String? {
        val current = current ?: return null
        val changed = change(current).let { if (namesKey) BackingDraftText.withKeyNamed(readingOf(it)) else it }
        if (changed == current) return null
        if (field != null) {
            field.write(changed, merge)
            return write(changed, origins(changed))
        }
        if (merge == null || merge != lastMerge) undoTexts.push(Entry(current, this.origins, editedStyleName))
        lastMerge = merge
        redoTexts.clear()
        return write(changed, origins(changed))
    }

    /**
     * Makes [origin] the origin of the style named [styleName] (the song's where that is null), the text untouched and no
     * undo step taken: what a save of the style wrote it as.
     */
    fun saved(origin: StyleOrigin?, styleName: String? = null) {
        val current = current ?: return
        setOrigins(origins.with(readingOf(current), styleName, origin))
        store(current)
    }

    /** The song's style's origin and the sections' styles', as one value an undo step keeps. */
    private data class Origins(val song: StyleOrigin?, val styles: Map<String, StyleOrigin>) {

        /**
         * These origins with the style named [styleName] in the text [reading] read (the song's where that is null) coming
         * from [origin], and none kept for a style no section of that text names.
         */
        fun with(reading: BackingDraftReading, styleName: String?, origin: StyleOrigin?): Origins {
            val songs = reading.style?.name
            val isSongs = styleName == null || styleName == songs
            val named = if (isSongs || origin == null) styles - styleName.orEmpty() else styles + (styleName to origin)
            return Origins(song = if (isSongs) origin else song, styles = named).keptFor(reading)
        }

        /** These origins with the one of the section's style [from] kept as [to]'s. */
        fun renamed(from: String, to: String) = styles[from]?.let { copy(styles = styles - from + (to to it)) } ?: this

        /** These origins without those of a style no section of the text [reading] read names, or the song's own. */
        fun keptFor(reading: BackingDraftReading) =
            copy(styles = styles.filterKeys { it != reading.style?.name && it in reading.playedSectionStyles })
    }

    private val origins get() = Origins(_origin.value, _styleOrigins.value)

    private fun setOrigins(origins: Origins) {
        _origin.value = origins.song
        _styleOrigins.value = origins.styles
    }

    private fun store(text: String) {
        if (!isStoredUnread) storedWrite(StoredBackingDraft(text, _origin.value, _styleOrigins.value))
    }

    /** What the draft starts as with none stored, which Start over goes back to, and where its style came from. */
    suspend fun starting(): StoredBackingDraft {
        // With no built-in read, the draft plays the automatic style.
        val (id, style) = BuiltInBackingStyles.firstOf(TimeSignature.COMMON_TIME, readBuiltInStyle) ?: (null to null)
        return StoredBackingDraft(text = BackingDraftText.of(bpm = MetronomePattern.DEFAULT_BPM, style = style), origin = id?.let(StyleOrigin::BuiltIn))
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
        if (lastMerge != Typing) undoTexts.push(Entry(current, origins, editedStyleName))
        lastMerge = Typing
        redoTexts.clear()
        write(text, origins, isTyped = true)
        settling = scope.launch {
            delay(TYPING_REST_MILLIS)
            isTypingRestAllowed.first { it }
            settling = null
            if (lastMerge == Typing) lastMerge = null
            settle(text)
            onSettled(text)
        }
    }

    /**
     * Makes [text], what the [field] holds after a change the draft did not make there (typing, an undo, a transposition),
     * the draft at once and settled, taking no step of a history of its own; null where it is the draft already.
     */
    fun follow(text: String): String? = if (text == current) null else write(text, origins)

    /** What a run of typing merges by. */
    private data object Typing

    /** A step of the history: a text, the origins it had, and the style edited at it ([editedStyleName]). */
    private data class Entry(val text: String, val origins: Origins, val editedStyleName: String?)

    /** Puts the draft back as it was before the last edit; returns the text, or null where there is nothing to undo. */
    fun undo() = move(from = undoTexts, to = redoTexts)

    /** Makes the last edit undone again; returns the text, or null where there is nothing to redo. */
    fun redo() = move(from = redoTexts, to = undoTexts)

    private fun move(from: ArrayDeque<Entry>, to: ArrayDeque<Entry>): String? {
        val current = current ?: return null
        val entry = from.removeLastOrNull() ?: return null
        to.push(Entry(current, origins, editedStyleName))
        // An undo ends a merge, so that a tempo step after one is an edit of its own.
        lastMerge = null
        editedStyleName = entry.editedStyleName
        return write(entry.text, entry.origins)
    }

    private fun ArrayDeque<Entry>.push(entry: Entry) {
        addLast(entry)
        if (size > MAX_UNDO_STEPS) removeFirstOrNull()
    }

    private fun write(text: String, origins: Origins, isTyped: Boolean = false): String {
        settling?.cancel()
        settling = null
        // A typed text is not read before it settles, so the origins of the styles it names are let go of at the next edit.
        setOrigins(if (isTyped) origins else origins.keptFor(readingOf(text)))
        _text.value = text
        store(text)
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
            val start = try {
                loadStored()
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                println("Backing draft: the stored one could be neither read nor set aside, so nothing is written this run")
                isStoredUnread = true
                null
            } ?: starting()
            // A field the draft follows may have been followed before the stored text was read, which it is newer than.
            if (_text.value != null) return@launch
            // The origin first, so that the text's first reader already knows where its style came from.
            _origin.value = start.origin
            _styleOrigins.value = start.styleOrigins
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
