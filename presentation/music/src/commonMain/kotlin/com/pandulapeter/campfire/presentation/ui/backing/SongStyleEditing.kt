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
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.data.model.style.StoredBackingDraft
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.ui.playing.SongPlayback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * A song's style sheet over the song [fileName], whose file held [fileText] as it opened: a [session] of its own
 * over the song's text, a built-in the song or a section names by its id alone read as a copy, as the song editor opens it
 * ([SongBackingText.openedTextOf]), with a history of its own and nothing written while it is open ([close]). It plays through [player] at the song's [playback] (its pitch and per-device tempo,
 * [SongBackingPlayback.sourceOf]), looping only the plays of the style edited ([OnlyStyle]), with a track mix of its own
 * (the player's is put back as it closes, so that what the sheet mutes never reaches the Backing screen's or the editor's
 * styles of the same name). It opens editing [styleName], a style of the song by its name, the song's where null, or,
 * where [startingPoint] is given (New style), a new style made from it for [target], the section it was opened for
 * ([create]), as the first step of its history. Its tabs are heard as [tabs] reads them, the editor's reader, and its
 * ABC tunes as [tunes] heard them (`rememberPlayableTunes`, the editor's).
 *
 * Built in composition and started from an effect ([start]): building it does nothing.
 */
class SongStyleEditing(
    private val scope: CoroutineScope,
    val fileName: String,
    private val fileText: String,
    playback: SongPlayback,
    private val builtIns: List<Pair<String, BackingStyle>>,
    private val player: BackingPlayer,
    private val styleName: String?,
    val target: SongStyleTarget,
    private val startingPoint: StyleStart?,
    private val names: NewStyleNames,
    private val tabs: TabPlayer?,
    private val tunes: Map<Int, PlayableTune>,
) {
    private val copies = SongBackingText.builtInCopiesOf(fileText, builtIns)
    private val openedText = SongBackingText.openedTextOf(fileText, builtIns)
    private var heldMix: BackingTrackMixes? = null
    private val _naming = MutableStateFlow<String?>(null)
    private var namingStep: Any? = null

    /** The style just created ([create]), whose name the sheet asks for next ([named]); null while none is. */
    val naming: StateFlow<String?> = _naming.asStateFlow()

    private val draft = BackingDraft(
        scope = scope,
        loadStored = { StoredBackingDraft(text = openedText, origin = null) },
        storedWrite = {},
        readBuiltInStyle = BuiltInBackingStyles::read,
        namesKey = false,
    )

    val session = BackingSession(
        draft = draft,
        player = player,
        sourceOf = { text, edited ->
            // The edited style by the name the loop knows it by: the song's own where none is named, the automatic style
            // where the song has none.
            SongBackingPlayback.sourceOf(text, playback, tabs, tunes).copy(onlyStyle = OnlyStyle(draft.readingOf(text).styleNamed(edited)?.name, over = target.over))
        },
        keepsStyles = true,
        isClickHeard = false,
    )

    /**
     * Opens the sheet's session: the player's track mix held and an empty one of the sheet's own heard instead, the style
     * it opened on edited, a new style made where it was opened for one.
     */
    fun start() {
        heldMix = player.trackMix.value
        player.updateTrackMix { BackingTrackMixes() }
        val songs = BackingDraftReading(openedText).style?.name
        session.edit(styleName?.takeUnless { it == songs })
        if (startingPoint != null) {
            scope.launch {
                draft.text.first { it != null }
                create(startingPoint)
            }
        }
    }
    /**
     * New style, one undo step with the name it is given next ([named]): a copy of [start] (a starting point picked, or a blank
     * style), the song's own, made the style of [target], or the song's style where the song has none and the section
     * plays the automatic style; the style edited becomes the new one. It is named by [names] ([NewStyleNames.of]), apart
     * from every style the song holds ([numberedStyleName]); the sheet then asks for its name, that one offered ([naming]).
     */
    fun create(start: StyleStart) {
        val step = Any()
        val name = session.createSongStyle(start, target, names, merge = step) ?: return
        namingStep = step
        _naming.value = name
    }

    /**
     * Duplicate, one undo step with the name it is given next ([named]), as [create] is: a copy of the song's style named
     * [styleName] ([duplicateSongStyle]), held by the song with nothing playing it, edited next; the sheet then asks for
     * its name, the numbered one offered ([naming]).
     */
    fun duplicate(styleName: String) {
        val step = Any()
        val name = session.duplicateSongStyle(styleName, merge = step) ?: return
        namingStep = step
        _naming.value = name
    }

    /**
     * The name the style just created is given ([naming]): renamed in the same undo step as its creation where [name]
     * differs and is free ([canRename]), else kept as it was named; null where the sheet asking was dismissed.
     */
    fun named(name: String?) {
        val created = _naming.value ?: return
        _naming.value = null
        if (name != null) rename(from = created, name = name, merge = namingStep)
        namingStep = null
    }

    /** Whether the style edited, named [from], may be named [name] in the song ([isStyleNameFree]). */
    fun canRename(from: String, name: String) = draft.current?.let { isStyleNameFree(draft.readingOf(it), from, name, builtIns) } == true

    /**
     * The style named [from] named [name] wherever the song names it ([withStyleRenamed]), one undo step, still the
     * style edited where it was; nothing where [canRename] says no.
     */
    fun rename(from: String, name: String, merge: Any? = null) = session.renameSongStyle(from, name, builtIns, merge)

    /**
     * Stops the sheet's loop, puts the player's track mix back, and writes the styles edited into the song's file through
     * [writer], once, and only where they changed ([songStyleWriteOf]), launched where the write outlives the sheet
     * ([SongStyleWriter.launch]), never on [scope], which ends with the sheet; [onWritten] once the song holds them.
     */
    fun close(writer: SongStyleWriter, onWritten: () -> Unit = {}) {
        if (player.isPlaying.value) player.stop()
        heldMix?.let { held -> player.updateTrackMix { held } }
        val edit = SongStyleEdit(fileName, fileText, openedText, draft.current ?: openedText, builtIns, copies)
        writer.launch {
            writer.writeEdited(edit)
            onWritten()
        }
    }
}

/**
 * The section a song's style sheet was opened for, which a style created there is given: its grids' [environments], or
 * the lyric section sung over a grid whose directive is [sung], the ABC tune [tune] (`PlayableTune.environment`), or the
 * tabs [tabs] (`ChordProLine.Tab.environment`); it plays in [timeSignature], and the automatic style where [isAutomatic]. A
 * target naming none of them is the song itself ([isSong]): the song editor's style pill opens the sheet on the song's
 * style.
 */
data class SongStyleTarget(val environments: List<Int>, val sung: Int?, val timeSignature: TimeSignature, val isAutomatic: Boolean, val tune: Int? = null, val tabs: List<Int> = emptyList()) {

    /** Whether the sheet was opened for the song rather than a section, so that a style made there names no section. */
    val isSong get() = environments.isEmpty() && sung == null && tune == null && tabs.isEmpty()

    /** The plays of the section, which a style no section plays is heard over ([OnlyStyle.over]). */
    val over get() = StyleOver(environments = environments, sung = sung)
}

/** What a new style of a song starts from: a blank one, or a copy of a starting point picked. */
sealed interface StyleStart {

    data object Blank : StyleStart

    data class StartingPoint(val choice: StyleChoice, val tab: StylePickerTab) : StyleStart
}
