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

import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * A text the workbench edits and plays: the Backing screen's groovebox draft, a song's whole file on the song editor's
 * Backing pane, or a song's grooves in its groove sheet. Each is a [draft] played by the one [player]. Each
 * edits one groove at a time ([editedGroove]): the song's, or one a section plays.
 *
 * @param sourceOf What the player hears of a text of the draft while [editedGroove] is the groove edited: the groove
 *   sheet's, the song's pitch and tempo on this device and only the plays of the groove edited, so that picking another
 *   groove moves the loop to it ([edit]). Null for a text heard as it is (the groovebox, the song editor).
 * @param keepsGrooves Whether the draft is a song's file (the song editor's, its groove sheet), which keeps
 *   every groove it holds when a section is given another, only [remove] taking one out; the groovebox drops a groove
 *   nothing plays any more.
 */
class BackingSession(
    val draft: BackingDraft,
    val player: BackingPlayer,
    private val sourceOf: ((text: String, editedGroove: String?) -> BackingSource)? = null,
    private val keepsGrooves: Boolean = false,
) {

    private val _editedGroove = MutableStateFlow<String?>(null)

    /**
     * The groove the step grid edits and the saves act on, by the name the draft names it: null for the song's, which a
     * name the draft no longer plays falls back to ([BackingDraftReading.grooveNamed]).
     */
    val editedGroove: StateFlow<String?> = _editedGroove.asStateFlow()

    private val _isEditedLooped = MutableStateFlow(false)

    /**
     * Whether the backing plays only the groove edited ([loopEdited]): the song editor's Visual pane's "Loop this groove
     * only", for its session alone, which otherwise plays the whole song. Never written: it lasts until switched off, the
     * groove removed, or the pane's side panel leaving.
     */
    val isEditedLooped: StateFlow<Boolean> = _isEditedLooped.asStateFlow()

    private val _moves = MutableStateFlow(0)

    /**
     * How many times the draft has been moved other than by an edit of its own: an undo, a redo, or a text its field came
     * to hold otherwise ([follow]). What names a part or a line by its place in the text (an open sheet, a line typed
     * into) may name another after one, so it is let go; an edit of the draft's own, whichever control wrote it, never
     * counts, as a text followed that the draft already holds is no move.
     */
    val moves: StateFlow<Int> = _moves.asStateFlow()

    /**
     * Makes the groove named [groove] (the song's where null) the one edited; where the loop is limited to the groove
     * edited ([sourceOf]), a playing loop moves to its plays from the next beat.
     */
    fun edit(groove: String?) {
        if (_editedGroove.value == groove) return
        println(if (groove == null) "Backing song's groove edited" else "Backing section's groove edited")
        setEdited(groove)
        if (sourceOf != null || _isEditedLooped.value) draft.settled.value?.let(::heard)
    }

    /**
     * Limits the backing to the plays of the groove edited ([isLooped]), the loop following it as another is edited, or
     * lets it play the whole song again; a playing loop changes from the next beat. Nothing for a session whose loop is
     * always limited ([sourceOf]).
     */
    fun loopEdited(isLooped: Boolean) {
        if (sourceOf != null || _isEditedLooped.value == isLooped) return
        println(if (isLooped) "Backing groove looped alone" else "Backing groove loop ended")
        _isEditedLooped.value = isLooped
        draft.settled.value?.let(::heard)
    }

    /** The groove edited, renamed from [from] to [to] (a save under another name), still the one edited. */
    fun renamed(from: String, to: String) {
        if (_editedGroove.value == from) setEdited(to)
    }

    /**
     * The groove named [from] named [to] by [rename] (a pure function of the text naming it [to] wherever it named [from]),
     * one undo step: its origin and its mix in the session move with it, and it stays the groove edited where it was, before
     * the text is heard, so that a loop limited to it follows it.
     */
    fun rename(from: String, to: String, merge: Any? = null, rename: (String) -> String) {
        val written = draft.renamed(from = from, to = to, merge = merge, change = rename) ?: return
        println("Backing groove renamed")
        player.updateTrackMix { renamed(from = from, to = to) }
        renamed(from = from, to = to)
        heard(written)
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
    fun pick(choice: GrooveChoice, tab: GroovePickerTab, merge: Any? = null) {
        println("Backing style picked: ${tab.name.lowercase()}")
        val text = draft.current ?: return
        val replaced = editedSectionGroove(text)
        val before = draft.readingOf(text).grooveNamed(replaced)?.name
        // The groove edited is renamed before the text is heard, which a loop limited to it is made of.
        val written = draft.pick(choice.origin, groove = choice.style.name, merge = merge) { BackingDraftText.withGrooveReplaced(it, replaced, choice.style) }
        if (replaced != null) setEdited(choice.style.normalized().name)
        written?.let {
            player.updateTrackMix { without(before) }
            heard(it)
        }
    }

    /**
     * Gives the section of the grid [environment] a copy of [choice]'s groove, or the song's where that is null, its
     * origin the choice's, one undo step; the groove edited becomes the one picked. Breadcrumb: the [tab], or that the
     * section's groove was cleared.
     */
    fun pickForSection(environment: Int, choice: GrooveChoice?, tab: GroovePickerTab?) = pickForSections(listOf(environment), choice, tab)

    /** [pickForSection] for every grid of [environments] at once (a section's lone rows), one undo step. */
    fun pickForSections(environments: List<Int>, choice: GrooveChoice?, tab: GroovePickerTab?, merge: Any? = null) {
        println(if (choice == null) "Backing section's groove cleared" else "Backing section's groove picked: ${tab?.name?.lowercase() ?: "blank"}")
        pickFor(choice, merge) { text -> environments.fold(text) { written, environment -> BackingDraftText.withSectionGroove(written, environment, choice?.style, keepsGrooves) } }
    }

    /**
     * Gives the lyric section whose `{x_campfire_over}` is [ordinal] a copy of [choice]'s groove, or its grid's where that
     * is null, as [pickForSection] gives a grid's section one. Breadcrumb: the [tab], or that its groove was cleared.
     */
    fun pickForSung(ordinal: Int, choice: GrooveChoice?, tab: GroovePickerTab?, merge: Any? = null) {
        println(if (choice == null) "Backing part's groove cleared" else "Backing part's groove picked: ${tab?.name?.lowercase() ?: "blank"}")
        pickFor(choice, merge) { text -> BackingDraftText.withSungSectionGroove(text, ordinal, choice?.style, keepsGrooves) }
    }

    /**
     * Adds a copy of [choice]'s groove to the draft as a groove nothing plays yet, which a song's session keeps
     * ([keepsGrooves]) and a section's groove chip can then name; its origin the choice's, one undo step; the groove
     * edited becomes it. Breadcrumb: the [tab], or blank.
     */
    fun pickHeld(choice: GrooveChoice, tab: GroovePickerTab?, merge: Any? = null) {
        println("Backing groove added: ${tab?.name?.lowercase() ?: "blank"}")
        pickFor(choice, merge) { text -> BackingDraftText.withEditedStyle(text, choice.style) }
    }

    private fun pickFor(choice: GrooveChoice?, merge: Any?, change: (String) -> String) {
        val written = if (choice == null) draft.update(merge = merge, change = change) else draft.pick(choice.origin, groove = choice.style.normalized().name, merge = merge, change = change)
        setEdited(choice?.style?.normalized()?.name)
        written?.let(::heard)
    }

    /** Hands [text], a text the draft wrote, to the player, heard from the next beat as every edit is. */
    fun heard(text: String) {
        val sourceOf = sourceOf ?: return player.update(text, onlyGroove = loopedOf(text))
        player.update(sourceOf(text, _editedGroove.value))
    }

    /** What the player hears of [text]: as it is, or only the plays of the groove edited ([sourceOf], [isEditedLooped]). */
    private fun sourceOf(text: String) = sourceOf?.invoke(text, _editedGroove.value) ?: BackingSource(text = text, onlyGroove = loopedOf(text))

    /** The groove edited, by the name the loop knows it by, where the backing plays it alone ([isEditedLooped]). */
    private fun loopedOf(text: String) = OnlyGroove(draft.readingOf(text).grooveNamed(_editedGroove.value)?.name).takeIf { _isEditedLooped.value }

    /** Plays the draft as it is settled, or stops the backing playing. */
    fun toggle() {
        if (player.isPlaying.value) {
            player.stop()
        } else {
            val text = draft.settled.value ?: return
            player.start(sourceOf(text))
        }
    }

    /**
     * Plays the draft as it is settled from the loop's bar [startBar] (a song's section, its play button on the editor's
     * Visual pane), or moves the backing playing there from its next bar line.
     */
    fun playFrom(startBar: Int) {
        if (player.isPlaying.value) return player.moveTo(startBar)
        val text = draft.settled.value ?: return
        player.start(sourceOf(text), startBar = startBar)
    }

    /**
     * New groove: a blank groove named [name] in place of the groove edited ([BackingDraftText.withNewGroove]),
     * everything else of the draft kept, with no origin, so that Save asks a name; one undo step, never confirmed, the
     * session's mix cleared with the style it was set for. Unlike Start over, which puts back the whole starting draft. It
     * replaces the groove edited, so a song's session ([keepsGrooves]) calls it only where the song holds no groove of its
     * own (`SongGrooveEditing.create`).
     */
    fun newGroove(name: String, merge: Any? = null) {
        println("Backing new groove")
        val text = draft.current ?: return
        val replaced = editedSectionGroove(text)
        val before = draft.readingOf(text).grooveNamed(replaced)?.name
        val written = draft.pick(origin = null, groove = name, merge = merge) { BackingDraftText.withNewGroove(it, name, replaced) }
        if (replaced != null) setEdited(name)
        written?.let {
            player.updateTrackMix { without(before) }
            heard(it)
        }
    }

    /**
     * A starting point ([start]) poured into the groove edited, a song's way of starting a groove over: its tracks and
     * swing, keeping the groove's name and its place wherever it plays; From scratch ([GrooveStart.Blank]) empties it. A
     * song on the automatic style, which has no groove to keep the name of, takes the starting point's, numbered apart
     * from every name of the song ([numberedGrooveName]). One undo step. Breadcrumb: the tab poured from, or blank.
     */
    fun pour(start: GrooveStart) {
        val text = draft.current ?: return
        val reading = draft.readingOf(text)
        val startName = when (start) {
            is GrooveStart.Blank -> start.name
            is GrooveStart.StartingPoint -> start.choice.style.name
        }
        println("Backing starting point poured: ${(start as? GrooveStart.StartingPoint)?.tab?.name?.lowercase() ?: "blank"}")
        val name = editedStyle()?.name ?: numberedGrooveName(startName, reading.grooves.map { it.name } + reading.referencedGrooves)
        when (start) {
            is GrooveStart.Blank -> newGroove(name)
            is GrooveStart.StartingPoint -> pick(start.choice.copy(style = start.choice.style.normalized().copy(name = name)), start.tab)
        }
    }

    /**
     * The groove named [groove], one the song holds, made the song's own (its header's `{x_campfire_groove}`): a song on
     * the automatic style given a groove its sections play already, every part naming none playing it then. One undo
     * step; the song's groove is edited next.
     */
    fun nameSongGroove(groove: String) {
        println("Backing song's groove named")
        val written = draft.update { ChordProBacking.withStyleName(it, groove) } ?: return
        setEdited(null)
        heard(written)
    }

    /**
     * Remove: the groove named [groove] taken out of the draft ([BackingDraftText.withGrooveRemoved]), every section naming
     * it falling back to the song's groove, the song's own leaving the song on the automatic style; one undo step, never
     * confirmed. The song's groove is edited next, and the session's mix of the groove removed is cleared.
     */
    fun remove(groove: String) {
        println("Backing groove removed")
        val written = draft.update { BackingDraftText.withGrooveRemoved(it, groove) } ?: return
        setEdited(null)
        // Looping the song's groove instead would play on as if nothing had changed.
        _isEditedLooped.value = false
        player.updateTrackMix { without(groove) }
        heard(written)
    }

    /** Undoes the last edit, from its button or its keys; answers whether there was one. */
    fun undo() = move(move = draft::undo, breadcrumb = "Backing edit undone", alignsMix = true)

    /** Makes the last undone edit again, from its button or its keys; answers whether there was one. */
    fun redo() = move(move = draft::redo, breadcrumb = "Backing edit redone", alignsMix = true)

    /**
     * Makes the draft [text], a text its field came to hold otherwise (the song editor's undo or redo, or typing on its Text
     * pane), kept in step as [undo] keeps it; nothing where it holds that already. Only a step of the field's history
     * ([isHistoryMove]) keeps the session's mix in step with the tracks: typing passes through half-typed groove names and
     * track lines (`label="Roc`), which would otherwise drop a groove's mutes and solos for good.
     */
    fun follow(text: String, isHistoryMove: Boolean) {
        move(move = { draft.follow(text) }, breadcrumb = null, alignsMix = isHistoryMove)
    }

    /**
     * Moves the draft through its history, the groove edited at the text it moves to edited again, keeping the session's
     * mix in step with the tracks it then has where [alignsMix] ([BackingTrackMixes.alignedTo]), a renamed groove's
     * following its name ([BackingTrackMixes.followingRename]), and hands it to the player.
     */
    private fun move(move: () -> String?, breadcrumb: String?, alignsMix: Boolean): Boolean {
        val before = draft.current
        val editedBefore = _editedGroove.value
        val after = move() ?: return false
        _moves.value++
        breadcrumb?.let(::println)
        val editedAfter = draft.editedGroove
        if (alignsMix) {
            player.updateTrackMix {
                // By the names the texts give them, the song's groove (edited as null) among them.
                val from = before?.let { draft.readingOf(it).grooveNamed(editedBefore)?.name }
                val to = draft.readingOf(after).grooveNamed(editedAfter)?.name
                followingRename(before = before, after = after, from = from, to = to) ?: alignedTo(before = before, after = after)
            }
        }
        _editedGroove.value = editedAfter
        heard(after)
        return true
    }

    /** Makes [groove] the one edited, kept by the draft with the text it is edited at. */
    private fun setEdited(groove: String?) {
        _editedGroove.value = groove
        draft.editedGroove = groove
    }
}
