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
import com.pandulapeter.campfire.data.model.groove.StoredBackingDraft
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.ui.playing.SongPlayback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Song details' groove sheet over the song [fileName], whose file held [fileText] as it opened: a [session] of its own
 * over the song's text, a built-in the song or a section names by its id alone read as a copy, as the song editor opens it
 * ([SongBackingText.openedTextOf]), with a history of its own and nothing written while it is open but when the app is
 * paused or left, a write the pause or exit awaits ([start], [close]). It plays through [player] at the song's [playback] (its pitch and per-device tempo,
 * [SongBackingPlayback.sourceOf]), looping only the plays of the groove edited ([OnlyGroove]), with a track mix of its own
 * (the player's is put back as it closes, so that what the sheet mutes never reaches the Backing screen's or the editor's
 * grooves of the same name). It opens editing [groove], a groove of the song by its name, the song's where null, or,
 * where [startingPoint] is given (New groove), a new groove made from it for [target], the section it was opened for
 * ([create]), as the first step of its history. Opened over the song's backing playing, it takes the backing over
 * ([BackingPlayer.takeOver]): the sheet's loop from the next bar line.
 *
 * Built in composition and started from an effect ([start]): building it does nothing.
 */
class SongGrooveEditing(
    private val scope: CoroutineScope,
    val fileName: String,
    private var fileText: String,
    playback: SongPlayback,
    private val builtIns: List<Pair<String, BackingStyle>>,
    private val player: BackingPlayer,
    private val groove: String?,
    val target: SongGrooveTarget,
    private val startingPoint: GrooveStart?,
    private val sectionGrooveName: String?,
) {
    private val copies = SongBackingText.builtInCopiesOf(fileText, builtIns)
    private var openedText = SongBackingText.openedTextOf(fileText, builtIns, startingChart = emptyList())
    private var heldMix: BackingTrackMixes? = null
    private var stopFlushing: (() -> Unit)? = null
    private val writing = Mutex()
    private val _naming = MutableStateFlow<String?>(null)
    private var namingStep: Any? = null

    /** The groove just created ([create]), whose name the sheet asks for next ([named]); null while none is. */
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
            // The edited groove by the name the loop knows it by: the song's own where none is named, the automatic style
            // where the song has none.
            SongBackingPlayback.sourceOf(text, playback).copy(onlyGroove = OnlyGroove(draft.readingOf(text).grooveNamed(edited)?.name, over = target.over))
        },
        keepsGrooves = true,
    )

    /**
     * Opens the sheet's session: the player's track mix held and an empty one of the sheet's own heard instead, the groove
     * it opened on edited, a new groove made where it was opened for one, and its write registered for the app's pause
     * ([SongGrooveWriter.whileOpen]).
     */
    fun start(writer: SongGrooveWriter) {
        heldMix = player.trackMix.value
        player.updateTrackMix { BackingTrackMixes() }
        val songs = BackingDraftReading(openedText).style?.name
        session.edit(groove?.takeUnless { it == songs })
        // Only a song's backing handed over can be playing as the sheet opens: opening it stopped anything else.
        val isHandedOver = player.isPlaying.value
        if (isHandedOver || startingPoint != null) {
            scope.launch {
                draft.text.first { it != null }
                // The song's backing handed over plays the groove edited from the next bar line ([BackingPlayer.takeOver]).
                if (isHandedOver) draft.current?.let(session::heard)
                startingPoint?.let(::create)
            }
        }
        stopFlushing = writer.whileOpen { write(writer) }
    }
    /**
     * New groove, one undo step with the name it is given next ([named]): a copy of [start] (a starting point picked, or a blank
     * groove), the song's own, made the groove of [target], or the song's groove where the song has none and the section
     * plays the automatic style; the groove edited becomes the new one. It is named for its section ([sectionGrooveName],
     * "Chorus groove"), or where the section has no label or the groove becomes the song's, as its starting point (a blank
     * one "New groove"), apart from every groove the song holds ([numberedGrooveName]); the sheet then asks for its name,
     * that one offered ([naming]).
     */
    fun create(start: GrooveStart) {
        val text = draft.current ?: return
        val reading = draft.readingOf(text)
        val taken = reading.heldGrooves.map { it.name } + reading.referencedGrooves
        val tab = (start as? GrooveStart.StartingPoint)?.tab
        println("Song groove created: ${tab?.name?.lowercase() ?: "blank"}")
        val isSongs = reading.style == null && target.isAutomatic && reading.timeSignature == target.timeSignature
        val startName = when (start) {
            is GrooveStart.Blank -> start.name
            is GrooveStart.StartingPoint -> start.choice.style.normalized().name
        }
        val name = numberedGrooveName(sectionGrooveName?.takeUnless { isSongs } ?: startName, taken)
        val style = when (start) {
            is GrooveStart.Blank -> BackingStyle(name = name, tracks = emptyList(), beats = target.timeSignature.beats, unit = target.timeSignature.unit)
            is GrooveStart.StartingPoint -> start.choice.style.normalized().copy(name = name)
        }
        val choice = GrooveChoice(style = style, origin = (start as? GrooveStart.StartingPoint)?.choice?.origin, description = null)
        val step = Any()
        when {
            isSongs -> {
                session.edit(null)
                if (tab == null) session.newGroove(style.name, merge = step) else session.pick(choice, tab, merge = step)
            }
            target.sung != null -> session.pickForSung(target.sung, choice, tab, merge = step)
            else -> session.pickForSections(target.environments, choice, tab, merge = step)
        }
        namingStep = step
        _naming.value = style.name
    }

    /**
     * The name the groove just created is given ([naming]): renamed in the same undo step as its creation where [name]
     * differs and is free ([canRename]), else kept as it was named; null where the sheet asking was dismissed.
     */
    fun named(name: String?) {
        val created = _naming.value ?: return
        _naming.value = null
        if (name != null) rename(from = created, name = name, merge = namingStep)
        namingStep = null
    }

    /** Whether the groove edited, named [from], may be named [name] in the song ([isGrooveNameFree]). */
    fun canRename(from: String, name: String) = draft.current?.let { isGrooveNameFree(draft.readingOf(it), from, name, builtIns) } == true

    /**
     * The groove named [from] named [name] wherever the song names it ([withGrooveRenamed]), one undo step, still the
     * groove edited where it was; nothing where [canRename] says no.
     */
    fun rename(from: String, name: String, merge: Any? = null) {
        if (!canRename(from, name)) return
        session.rename(from = from, to = BackingStyle(name = name, tracks = emptyList()).normalized().name, merge = merge) { text ->
            withGrooveRenamed(text, from, name, builtIns)
        }
    }

    /**
     * Stops the sheet's loop, puts the player's track mix back, and writes the grooves edited into the song's file through
     * [writer], once, and only where they changed ([songGrooveWriteOf]), launched where the write outlives the sheet
     * ([SongGrooveWriter.launch]) after any write of the app's pause still running.
     */
    fun close(writer: SongGrooveWriter) {
        if (player.isPlaying.value) player.stop()
        heldMix?.let { held -> player.updateTrackMix { held } }
        val stop = stopFlushing
        stopFlushing = null
        // Registered until the close's write has run: a view model cleared before it starts (its scope cancelled, so the
        // launched write never runs) still writes it through onCleared's own scope; a second write finds nothing to do.
        writer.launch {
            write(writer)
            stop?.invoke()
        }
    }

    /**
     * Writes the draft as it is now, where it changed since the file was last written; the text written becomes what the
     * next write compares with, so that a write on the app's pause is not taken for a change made underneath at the close.
     * Writes run one at a time, each edit built after the one before moved that baseline. Never run on [scope], which ends
     * with the sheet.
     */
    private suspend fun write(writer: SongGrooveWriter) = writing.withLock {
        val edit = SongGrooveEdit(fileName, fileText, openedText, draft.current ?: openedText, builtIns, copies)
        writer.writeEdited(edit)?.let { written ->
            fileText = written
            openedText = edit.draft
        }
    }
}

/**
 * The section a song's groove sheet was opened for, which a groove created there is given: its grids' [environments], or
 * the lyric section sung over a grid whose directive is [sung]; it plays in [timeSignature], and the automatic style where
 * [isAutomatic]. A target naming neither grids nor a lyric section is the song itself ([isSong]): the song editor's
 * groove pill opens the sheet on the song's groove.
 */
data class SongGrooveTarget(val environments: List<Int>, val sung: Int?, val timeSignature: TimeSignature, val isAutomatic: Boolean) {

    /** Whether the sheet was opened for the song rather than a section, so that a groove made there names no section. */
    val isSong get() = environments.isEmpty() && sung == null

    /** The plays of the section, which a groove no section plays is heard over ([OnlyGroove.over]). */
    val over get() = GrooveOver(environments = environments, sung = sung)
}

/** What a new groove of a song starts from: a blank one named [Blank.name], or a copy of a starting point picked. */
sealed interface GrooveStart {

    data class Blank(val name: String) : GrooveStart

    data class StartingPoint(val choice: GrooveChoice, val tab: GroovePickerTab) : GrooveStart
}
