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
import com.pandulapeter.campfire.chordpro.edit.ChordProTabBacking
import com.pandulapeter.campfire.chordpro.grid.ChordProTunes
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * A text the workbench edits and plays: the Backing screen's groovebox draft, a song's whole file on the song editor's
 * Visual pane, or a song's styles in its style sheet. Each is a [draft] played by the one [player]. Each
 * edits one style at a time ([editedStyleName]): the song's, or one a section plays.
 *
 * @param sourceOf What the player hears of a text of the draft while [editedStyleName] is the style edited: the style
 *   sheet's, the song's pitch and tempo on this device and only the plays of the style edited, so that picking another
 *   style moves the loop to it ([edit]). Null for a text heard as it is (the groovebox, the song editor).
 * @param keepsStyles Whether the draft is a song's file (the song editor's, its style sheet), which keeps
 *   every style it holds when a section is given another, only [remove] taking one out; the groovebox drops a style
 *   nothing plays any more.
 * @param isClickHeard Whether a click may sound under its backing (`BackingPlayer.start`): never in the song editor.
 * @param tabsOf The reader a text heard as it is has its tabs read for ([BackingSource.tabs]): the song editor's,
 *   `TabReading.player`, read as the text is heard ([heard]); null for none (the groovebox).
 * @param tunesOf The ABC tunes a text heard as it is plays ([BackingSource.tunes]): the song editor's, as
 *   `rememberPlayableTunes` heard them, read as [tabsOf] is; none for the groovebox.
 */
class BackingSession(
    val draft: BackingDraft,
    val player: BackingPlayer,
    private val sourceOf: ((text: String, editedStyleName: String?) -> BackingSource)? = null,
    private val keepsStyles: Boolean = false,
    private val isClickHeard: Boolean = true,
    private val tabsOf: () -> TabPlayer? = { null },
    private val tunesOf: () -> Map<Int, PlayableTune> = { emptyMap() },
) {

    /**
     * The reader the draft's tabs are heard for ([tabsOf]): whatever names the loop's bars by the plays (the chord lane,
     * the page's backing) reads them for it too. Read in composition, it follows the reader as it changes.
     */
    val tabs: TabPlayer? get() = tabsOf()

    /** The ABC tunes the draft's loop plays ([tunesOf]), which whatever names its bars by the plays is handed too, as [tabs]. */
    val tunes: Map<Int, PlayableTune> get() = tunesOf()

    private val _editedStyleName = MutableStateFlow<String?>(null)

    /**
     * The style the step grid edits and the saves act on, by the name the draft names it: null for the song's, which a
     * name the draft no longer plays falls back to ([BackingDraftReading.styleNamed]).
     */
    val editedStyleName: StateFlow<String?> = _editedStyleName.asStateFlow()

    private val _isEditedLooped = MutableStateFlow(false)

    /**
     * Whether the backing plays only the style edited ([loopEdited]): the song editor's Visual pane's "Play this style on repeat",
     * for its session alone, which otherwise plays the whole song. Never written: it lasts until switched off (the backing
     * stopping too), the style removed, or the pane's side panel leaving.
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
     * Makes the style named [styleName] (the song's where null) the one edited; where the loop is limited to the style
     * edited ([sourceOf]), a playing loop moves to its plays from the next beat.
     */
    fun edit(styleName: String?) {
        if (_editedStyleName.value == styleName) return
        println(if (styleName == null) "Backing song's style edited" else "Backing section's style edited")
        setEdited(styleName)
        if (sourceOf != null || _isEditedLooped.value) draft.text.value?.let(::heard)
    }

    /**
     * Limits the backing to the plays of the style edited ([isLooped]), the loop following it as another is edited, or
     * lets it play the whole song again; a playing loop changes from the next beat, a tab looping alone ([playTab]) giving
     * way to it too, without the count-in [playFrom] gives. Nothing for a session whose loop is always limited ([sourceOf]).
     */
    fun loopEdited(isLooped: Boolean) {
        if (sourceOf != null || _isEditedLooped.value == isLooped) return
        println(if (isLooped) "Backing style looped alone" else "Backing style loop ended")
        _isEditedLooped.value = isLooped
        draft.text.value?.let { player.update(sourceOf(it, onlyTab = null)) }
    }

    /** The style named [from] named [to] (a save under another name), its mix with it, still the one edited where it was. */
    fun renamed(from: String, to: String) {
        updateTrackMix { renamed(from = from, to = to) }
        if (_editedStyleName.value == from) setEdited(to)
    }

    /**
     * The style named [from] named [to] by [rename] (a pure function of the text naming it [to] wherever it named [from]),
     * one undo step: its origin and its mix in the session move with it, and it stays the style edited where it was, before
     * the text is heard, so that a loop limited to it follows it.
     */
    fun rename(from: String, to: String, merge: Any? = null, rename: (String) -> String) {
        val written = draft.renamed(from = from, to = to, merge = merge, change = rename) ?: return
        println("Backing style renamed")
        renamed(from = from, to = to)
        heard(written)
    }

    /**
     * Changes the mix the draft's tracks are heard in ([BackingPlayer.trackMix]), the volumes of its styles kept with it: a
     * mute and a solo are for listening, and end with the session, while a level is how the style was left sounding.
     */
    fun updateTrackMix(change: BackingTrackMixes.() -> BackingTrackMixes) {
        player.updateTrackMix(change)
        val styles = draft.current?.let { text -> draft.readingOf(text).styles.mapTo(HashSet()) { it.name } } ?: return
        draft.keepTrackVolumes(player.trackMix.value.volumes.filterKeys { it in styles })
    }

    /** The style edited ([editedStyleName]), as the draft holds it now. */
    fun editedStyle() = draft.current?.let { draft.readingOf(it).styleNamed(_editedStyleName.value) }

    /** The name of the style edited where it is a section's, null where it is the song's, in [text]. */
    private fun editedSectionStyle(text: String): String? {
        val reading = draft.readingOf(text)
        return reading.styleNamed(_editedStyleName.value)?.name?.takeUnless { it == reading.style?.name }
    }

    /**
     * Picks [choice] for the style edited, in place of it wherever it plays (the song and every section naming it), its
     * origin the choice's, one undo step; the session's mix of the style replaced is cleared. Breadcrumb: the [tab].
     */
    fun pick(choice: StyleChoice, tab: StylePickerTab, merge: Any? = null) {
        println("Backing style picked: ${tab.name.lowercase()}")
        val text = draft.current ?: return
        val replaced = editedSectionStyle(text)
        val before = draft.readingOf(text).styleNamed(replaced)?.name
        // The style edited is renamed before the text is heard, which a loop limited to it is made of.
        val written = draft.pick(choice.origin, styleName = choice.style.name, merge = merge) { BackingDraftText.withStyleReplaced(it, replaced, choice.style) }
        if (replaced != null) setEdited(choice.style.normalized().name)
        written?.let {
            updateTrackMix { without(before) }
            heard(it)
        }
    }

    /**
     * Gives the sections of the grids [environments] a copy of [choice]'s style, or the song's where that is null, its
     * origin the choice's, one undo step; the style edited becomes the one picked. Breadcrumb: the [tab], or that the
     * section's style was cleared.
     */
    fun pickForSections(environments: List<Int>, choice: StyleChoice?, tab: StylePickerTab?, merge: Any? = null) {
        println(if (choice == null) "Backing section's style cleared" else "Backing section's style picked: ${tab?.name?.lowercase() ?: "blank"}")
        pickFor(choice, merge) { text -> environments.fold(text) { written, environment -> BackingDraftText.withSectionStyle(written, environment, choice?.style, keepsStyles) } }
    }

    /**
     * Gives the lyric section whose `{x_campfire_over}` is [ordinal] a copy of [choice]'s style, or its grid's where that
     * is null, as [pickForSections] gives a grid's section one. Breadcrumb: the [tab], or that its style was cleared.
     */
    fun pickForSung(ordinal: Int, choice: StyleChoice?, tab: StylePickerTab?, merge: Any? = null) {
        println(if (choice == null) "Backing part's style cleared" else "Backing part's style picked: ${tab?.name?.lowercase() ?: "blank"}")
        pickFor(choice, merge) { text -> BackingDraftText.withSungSectionStyle(text, ordinal, choice?.style, keepsStyles) }
    }

    /**
     * Gives the ABC tune [environment] a copy of [choice]'s style (its own style line), or the song's where that is null,
     * as [pickForSections] gives a grid's section one; only a song's session, which keeps every style, has tunes.
     */
    fun pickForTune(environment: Int, choice: StyleChoice?, tab: StylePickerTab?, merge: Any? = null) {
        println(if (choice == null) "Backing tune's style cleared" else "Backing tune's style picked: ${tab?.name?.lowercase() ?: "blank"}")
        pickFor(choice, merge) { text ->
            val style = choice?.style?.normalized()
            ChordProTunes.withTuneStyle(style?.let { ChordProBacking.withStyle(text, it) } ?: text, environment, style?.name)
        }
    }

    /**
     * Gives the tabs [environments] a copy of [choice]'s style (their own style lines), or none where that is null: a tab naming
     * no style plays nothing under it. Only a song's session, which keeps every style, has tabs.
     */
    fun pickForTabs(environments: List<Int>, choice: StyleChoice?, tab: StylePickerTab?, merge: Any? = null) {
        println(if (choice == null) "Backing tab's style cleared" else "Backing tab's style picked: ${tab?.name?.lowercase() ?: "blank"}")
        pickFor(choice, merge) { text ->
            val style = choice?.style?.normalized()
            environments.fold(style?.let { ChordProBacking.withStyle(text, it) } ?: text) { written, environment -> ChordProTabBacking.withTabStyle(written, environment, style?.name) }
        }
    }

    /**
     * Adds a copy of [choice]'s style to the draft as a style nothing plays yet, which a song's session keeps
     * ([keepsStyles]) and a section's style chip can then name; its origin the choice's, one undo step; the style
     * edited becomes it. The caller leaves the breadcrumb, knowing whether the style was made or duplicated.
     */
    fun pickHeld(choice: StyleChoice, merge: Any? = null) = pickFor(choice, merge) { text -> BackingDraftText.withEditedStyle(text, choice.style) }

    private fun pickFor(choice: StyleChoice?, merge: Any?, change: (String) -> String) {
        val written = if (choice == null) draft.update(merge = merge, change = change) else draft.pick(choice.origin, styleName = choice.style.normalized().name, merge = merge, change = change)
        setEdited(choice?.style?.normalized()?.name)
        written?.let(::heard)
    }

    /**
     * Hands [text], a text the draft wrote or holds, to the player, heard from the next beat as every edit is, with the
     * [tabs] and [tunes] read now: whoever keeps those calls this too as they change, since a tune is heard after its text.
     */
    fun heard(text: String) = player.update(sourceOf(text))

    /**
     * What the player hears of [text]: as it is, or only the plays of the style edited ([sourceOf], [isEditedLooped]), a
     * tab looping alone ([playTab]) looping on as [onlyTab].
     */
    private fun sourceOf(text: String, onlyTab: Int? = player.source?.onlyTab) = sourceOf?.invoke(text, _editedStyleName.value)
        ?: BackingSource(text = text, onlyStyle = loopedOf(text), tabs = tabsOf(), onlyTab = onlyTab, tunes = tunesOf())

    /** The style edited, by the name the loop knows it by, where the backing plays it alone ([isEditedLooped]). */
    private fun loopedOf(text: String) = OnlyStyle(draft.readingOf(text).styleNamed(_editedStyleName.value)?.name).takeIf { _isEditedLooped.value }

    /** Plays the draft, or stops the backing playing. */
    fun toggle() {
        if (player.isPlaying.value) {
            player.stop()
        } else {
            val text = draft.text.value ?: return
            player.start(sourceOf(text), isClickHeard = isClickHeard)
        }
    }

    /**
     * Plays the draft from the loop's bar [startBar] (a song's section, its play button on the editor's
     * Visual pane), or moves the backing playing there from its next bar line; a tab looping alone ([playTab]), whose bars
     * are none of the song's, gives way to the song started there.
     */
    fun playFrom(startBar: Int) {
        // The source rather than the loop, which is not there yet while the tab is still being arranged.
        if (player.isPlaying.value && player.source?.onlyTab != null) player.stop()
        if (player.isPlaying.value) return player.moveTo(startBar)
        val text = draft.text.value ?: return
        player.start(sourceOf(text), startBar = startBar, isClickHeard = isClickHeard)
    }

    /**
     * Loops the tab [environment] of the draft alone, round and round in its own style or none, from its
     * first bar after the count-in (a tab's chip on the editor's Visual pane where the song does not play it at its place),
     * in place of whatever plays; an edit keeps it looping ([BackingPlayer.update]) until the song is played again.
     */
    fun playTab(environment: Int) {
        val text = draft.text.value ?: return
        val tabs = tabsOf() ?: return
        if (player.isPlaying.value) player.stop()
        _isEditedLooped.value = false
        println("Backing played a tab alone")
        player.start(sourceOf(text).copy(onlyTab = environment, tabs = tabs), isClickHeard = isClickHeard)
    }

    /**
     * New style: a blank style named [name] in place of the style edited ([BackingDraftText.withNewStyle]),
     * everything else of the draft kept, with no origin, so that Save asks a name; one undo step, never confirmed, the
     * session's mix cleared with the style it was set for. Unlike Start over, which puts back the whole starting draft. It
     * replaces the style edited, so a song's session ([keepsStyles]) calls it only where the song holds no style of its
     * own (`SongStyleEditing.create`).
     */
    fun newStyle(name: String, merge: Any? = null) {
        println("Backing new style")
        val text = draft.current ?: return
        val replaced = editedSectionStyle(text)
        val before = draft.readingOf(text).styleNamed(replaced)?.name
        val written = draft.pick(origin = null, styleName = name, merge = merge) { BackingDraftText.withNewStyle(it, name, replaced) }
        if (replaced != null) setEdited(name)
        written?.let {
            updateTrackMix { without(before) }
            heard(it)
        }
    }

    /**
     * A starting point ([start]) poured into the style edited, a song's way of starting a style over: its tracks and
     * swing, keeping the style's name and its place wherever it plays; From scratch ([StyleStart.Blank]) empties it. A
     * song on the automatic style, which has no style to keep the name of, is given its own, [mainName] ("Main style",
     * [NewStyleNames.main]), numbered apart from every name of the song ([numberedStyleName]). One undo step. Breadcrumb:
     * the tab poured from, or blank.
     */
    fun pour(start: StyleStart, mainName: String) {
        val text = draft.current ?: return
        val reading = draft.readingOf(text)
        println("Backing starting point poured: ${(start as? StyleStart.StartingPoint)?.tab?.name?.lowercase() ?: "blank"}")
        val name = editedStyle()?.name ?: numberedStyleName(mainName, reading.styles.map { it.name } + reading.referencedStyles)
        when (start) {
            is StyleStart.Blank -> newStyle(name)
            is StyleStart.StartingPoint -> pick(start.choice.copy(style = start.choice.style.normalized().copy(name = name)), start.tab)
        }
    }

    /**
     * The style named [styleName], one the song holds, made the song's own (its header's `{x_campfire_style}`), every
     * part naming none playing it then; the style the song had stays in it, so it is never confirmed. One undo
     * step; the song's style is edited next.
     */
    fun nameSongStyle(styleName: String) {
        println("Backing song's style named")
        val written = draft.update { ChordProBacking.withStyleName(it, styleName) } ?: return
        setEdited(null)
        heard(written)
    }

    /**
     * The song left with no style of its own (its header's `{x_campfire_style}` taken out), every part naming none
     * playing the automatic style then; the style it had stays in it and stays the one edited. One undo step.
     */
    fun clearSongStyle() {
        val name = draft.current?.let(draft::readingOf)?.style?.name ?: return
        println("Backing song's style cleared")
        val written = draft.update { ChordProBacking.withStyleName(it, name = null) } ?: return
        setEdited(name)
        heard(written)
    }

    /**
     * Remove: the style named [styleName] taken out of the draft ([BackingDraftText.withStyleRemoved]), every section naming
     * it falling back to the song's style, the song's own leaving the song on the automatic style; one undo step, never
     * confirmed. The song's style is edited next, and the session's mix of the style removed is cleared.
     */
    fun remove(styleName: String) {
        println("Backing style removed")
        val written = draft.update { BackingDraftText.withStyleRemoved(it, styleName) } ?: return
        setEdited(null)
        // Looping the song's style instead would play on as if nothing had changed.
        _isEditedLooped.value = false
        updateTrackMix { without(styleName) }
        heard(written)
    }

    /** Undoes the last edit, from its button or its keys; answers whether there was one. */
    fun undo() = move(move = draft::undo, breadcrumb = "Backing edit undone", alignsMix = true)

    /** Makes the last undone edit again, from its button or its keys; answers whether there was one. */
    fun redo() = move(move = draft::redo, breadcrumb = "Backing edit redone", alignsMix = true)

    /**
     * Makes the draft [text], a text its field came to hold otherwise (the song editor's undo or redo, or typing on its Text
     * pane), kept in step as [undo] keeps it; nothing where it holds that already. Only a step of the field's history
     * ([isHistoryMove]) keeps the session's mix in step with the tracks: typing passes through half-typed style names and
     * track lines (`label="Roc`), which would otherwise drop a style's mutes and solos for good.
     */
    fun follow(text: String, isHistoryMove: Boolean) {
        move(move = { draft.follow(text) }, breadcrumb = null, alignsMix = isHistoryMove)
    }

    /**
     * Moves the draft through its history, the style edited at the text it moves to edited again, keeping the session's
     * mix in step with the tracks it then has where [alignsMix] ([BackingTrackMixes.alignedTo]), a renamed style's
     * following its name ([BackingTrackMixes.followingRename]), and hands it to the player.
     */
    private fun move(move: () -> String?, breadcrumb: String?, alignsMix: Boolean): Boolean {
        val before = draft.current
        val editedBefore = _editedStyleName.value
        val after = move() ?: return false
        _moves.value++
        breadcrumb?.let(::println)
        val editedAfter = draft.editedStyleName
        if (alignsMix) {
            updateTrackMix {
                // By the names the texts give them, the song's style (edited as null) among them.
                val from = before?.let { draft.readingOf(it).styleNamed(editedBefore)?.name }
                val to = draft.readingOf(after).styleNamed(editedAfter)?.name
                followingRename(before = before, after = after, from = from, to = to) ?: alignedTo(before = before, after = after)
            }
        }
        _editedStyleName.value = editedAfter
        heard(after)
        return true
    }

    /** Makes [styleName] the one edited, kept by the draft with the text it is edited at. */
    private fun setEdited(styleName: String?) {
        _editedStyleName.value = styleName
        draft.editedStyleName = styleName
    }
}
