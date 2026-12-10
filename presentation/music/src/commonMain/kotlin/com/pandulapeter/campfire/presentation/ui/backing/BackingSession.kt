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

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * A text the workbench edits and plays: the Backing screen's groovebox draft, or a song's whole file on the song
 * editor's Backing pane. Each is a [draft] played by the one [player]. Each edits one groove at a time ([editedGroove]):
 * the song's, or one a section plays.
 */
class BackingSession(
    val draft: BackingDraft,
    val player: BackingPlayer,
) {

    private val _editedGroove = MutableStateFlow<String?>(null)

    /**
     * The groove the step grid edits and the saves act on, by the name the draft names it: null for the song's, which a
     * name the draft no longer plays falls back to ([BackingDraftReading.grooveNamed]).
     */
    val editedGroove: StateFlow<String?> = _editedGroove.asStateFlow()

    private val _moves = MutableStateFlow(0)

    /**
     * How many times the draft has been moved other than by an edit of its own: an undo, a redo, or a text its field came
     * to hold otherwise ([follow]). What names a part or a line by its place in the text (an open sheet, a line typed
     * into) may name another after one, so it is let go; an edit of the draft's own, whichever control wrote it, never
     * counts, as a text followed that the draft already holds is no move.
     */
    val moves: StateFlow<Int> = _moves.asStateFlow()

    /** Makes the groove named [groove] (the song's where null) the one edited. */
    fun edit(groove: String?) {
        if (_editedGroove.value != groove) println(if (groove == null) "Backing song's groove edited" else "Backing section's groove edited")
        _editedGroove.value = groove
    }

    /** The groove edited, renamed from [from] to [to] (a save under another name), still the one edited. */
    fun renamed(from: String, to: String) {
        if (_editedGroove.value == from) _editedGroove.value = to
    }

    /** The style of the groove edited, as the draft holds it now. */
    fun editedStyle() = draft.current?.let { draft.readingOf(it).grooveNamed(_editedGroove.value) }

    /** The name of the groove edited where it is a section's, null where it is the song's, in [text]. */
    private fun editedSectionGroove(text: String): String? {
        val reading = draft.readingOf(text)
        return reading.grooveNamed(_editedGroove.value)?.name?.takeUnless { it == reading.style?.name }
    }

    /**
     * Picks [choice] for the groove edited, in place of it wherever it plays (the song and every section naming it), its
     * origin the choice's, one undo step; the session's mix of the groove replaced is cleared. Breadcrumb: the [tab].
     */
    fun pick(choice: GrooveChoice, tab: GroovePickerTab) {
        println("Backing style picked: ${tab.name.lowercase()}")
        val text = draft.current ?: return
        val replaced = editedSectionGroove(text)
        val before = draft.readingOf(text).grooveNamed(replaced)?.name
        draft.pick(choice.origin, groove = choice.style.name) { BackingDraftText.withGrooveReplaced(it, replaced, choice.style) }?.let { written ->
            player.updateTrackMix { without(before) }
            heard(written)
        }
        if (replaced != null) _editedGroove.value = choice.style.normalized().name
    }

    /**
     * Gives the section of the grid [environment] a copy of [choice]'s groove, or the song's where that is null, its
     * origin the choice's, one undo step; the groove edited becomes the one picked. Breadcrumb: the [tab], or that the
     * section's groove was cleared.
     */
    fun pickForSection(environment: Int, choice: GrooveChoice?, tab: GroovePickerTab?) {
        println(if (choice == null) "Backing section's groove cleared" else "Backing section's groove picked: ${tab?.name?.lowercase()}")
        pickFor(choice) { text -> BackingDraftText.withSectionGroove(text, environment, choice?.style) }
    }

    /**
     * Gives the lyric section whose `{x_campfire_over}` is [ordinal] a copy of [choice]'s groove, or its grid's where that
     * is null, as [pickForSection] gives a grid's section one. Breadcrumb: the [tab], or that its groove was cleared.
     */
    fun pickForSung(ordinal: Int, choice: GrooveChoice?, tab: GroovePickerTab?) {
        println(if (choice == null) "Backing part's groove cleared" else "Backing part's groove picked: ${tab?.name?.lowercase()}")
        pickFor(choice) { text -> BackingDraftText.withSungSectionGroove(text, ordinal, choice?.style) }
    }

    private fun pickFor(choice: GrooveChoice?, change: (String) -> String) {
        val written = if (choice == null) draft.update(change = change) else draft.pick(choice.origin, groove = choice.style.normalized().name, change = change)
        written?.let(::heard)
        _editedGroove.value = choice?.style?.normalized()?.name
    }

    /** Hands [text], a text the draft wrote, to the player, heard from the next beat as every edit is. */
    fun heard(text: String) = player.update(text)

    /** Plays the draft as it is settled, or stops the backing playing. */
    fun toggle() {
        if (player.isPlaying.value) player.stop() else draft.settled.value?.let { player.start(it) }
    }

    /**
     * New groove: a blank groove named [name] in place of the groove edited ([BackingDraftText.withNewGroove]),
     * everything else of the draft kept, with no origin, so that Save asks a name; one undo step, never confirmed, the
     * session's mix cleared with the style it was set for. Unlike Start over, which puts back the whole starting draft.
     */
    fun newGroove(name: String) {
        println("Backing new groove")
        val text = draft.current ?: return
        val replaced = editedSectionGroove(text)
        val before = draft.readingOf(text).grooveNamed(replaced)?.name
        draft.pick(origin = null, groove = name) { BackingDraftText.withNewGroove(it, name, replaced) }?.let { written ->
            player.updateTrackMix { without(before) }
            heard(written)
        }
        if (replaced != null) _editedGroove.value = name
    }

    /** Undoes the last edit, from its button or its keys; answers whether there was one. */
    fun undo() = move(move = draft::undo, breadcrumb = "Backing edit undone", alignsMix = true)

    /** Makes the last undone edit again, from its button or its keys; answers whether there was one. */
    fun redo() = move(move = draft::redo, breadcrumb = "Backing edit redone", alignsMix = true)

    /**
     * Makes the draft [text], a text its field came to hold otherwise (the song editor's undo or redo, or typing on its Text
     * pane), kept in step as [undo] keeps it; nothing where it holds that already. Only a step of the field's history
     * ([isHistoryMove]) keeps the session's mix in step with the tracks: typing passes through half-typed groove names and
     * track lines (`name="Roc`), which would otherwise drop a groove's mutes and solos for good.
     */
    fun follow(text: String, isHistoryMove: Boolean) {
        move(move = { draft.follow(text) }, breadcrumb = null, alignsMix = isHistoryMove)
    }

    /**
     * Moves the draft through its history, keeping the session's mix in step with the tracks it then has where [alignsMix]
     * ([BackingTrackMixes.alignedTo]), and hands it to the player.
     */
    private fun move(move: () -> String?, breadcrumb: String?, alignsMix: Boolean): Boolean {
        val before = draft.current
        val after = move() ?: return false
        _moves.value++
        breadcrumb?.let(::println)
        if (alignsMix) player.updateTrackMix { alignedTo(before = before, after = after) }
        heard(after)
        return true
    }
}
