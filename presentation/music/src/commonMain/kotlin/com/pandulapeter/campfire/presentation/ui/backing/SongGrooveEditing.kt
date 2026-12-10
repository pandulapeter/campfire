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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Song details' groove sheet over the song [fileName], whose file held [fileText] as it opened: a [session] of its own
 * over the song's text, a built-in the song or a section names by its id alone read as a copy, as the song editor opens it
 * ([SongBackingText.openedTextOf]), with a history of its own and nothing written while it is open ([close] writes).
 * It plays through [player] at the song's [playback] (its pitch and per-device tempo, [SongBackingPlayback.sourceOf]),
 * looping only the plays of the groove edited ([OnlyGroove]), the session's track mix heard. It opens editing [groove],
 * a groove of the song by its name, the song's where null, or, where [start] is given (New groove), a new groove made
 * from it for [target], the section it was opened for ([create]), as the first step of its history.
 */
class SongGrooveEditing(
    scope: CoroutineScope,
    val fileName: String,
    private val fileText: String,
    playback: SongPlayback,
    private val builtIns: List<Pair<String, BackingStyle>>,
    private val player: BackingPlayer,
    groove: String?,
    val target: SongGrooveTarget,
    start: GrooveStart?,
) {
    private val openedText = SongBackingText.openedTextOf(fileText, builtIns, startingChart = emptyList())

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
            SongBackingPlayback.sourceOf(text, playback).copy(onlyGroove = OnlyGroove(draft.readingOf(text).grooveNamed(edited)?.name))
        },
    )

    init {
        val songs = BackingDraftReading(openedText).style?.name
        session.edit(groove?.takeUnless { it == songs })
        if (start != null) {
            scope.launch {
                draft.text.first { it != null }
                create(start)
            }
        }
    }

    /**
     * New groove, one undo step: a copy of [start] (a preset picked, or a blank groove), the song's own, named apart from
     * every groove the song holds ([numberedGrooveName]), made the groove of [target], or the song's groove where the song
     * has none and the section plays the automatic style; the groove edited becomes the new one.
     */
    fun create(start: GrooveStart) {
        val text = draft.current ?: return
        val reading = draft.readingOf(text)
        val taken = reading.grooves.map { it.name } + reading.referencedGrooves
        val tab = (start as? GrooveStart.Preset)?.tab
        println("Song groove created: ${tab?.name?.lowercase() ?: "blank"}")
        val style = when (start) {
            is GrooveStart.Blank -> BackingStyle(
                name = numberedGrooveName(start.name, taken),
                tracks = emptyList(),
                beats = target.timeSignature.beats,
                unit = target.timeSignature.unit,
            )
            is GrooveStart.Preset -> start.choice.style.normalized().let { it.copy(name = numberedGrooveName(it.name, taken)) }
        }
        val choice = GrooveChoice(style = style, origin = (start as? GrooveStart.Preset)?.choice?.origin, description = null)
        when {
            reading.style == null && target.isAutomatic && reading.timeSignature == target.timeSignature -> {
                session.edit(null)
                if (tab == null) session.newGroove(style.name) else session.pick(choice, tab)
            }
            target.sung != null -> session.pickForSung(target.sung, choice, tab)
            else -> session.pickForSections(target.environments, choice, tab)
        }
    }

    /**
     * A starting point poured into the groove edited (Start over): its content replaced by a copy of [start] that keeps the
     * groove's name (the song's sections naming it keep playing it), one undo step, From scratch emptying it to a blank
     * groove of its meter; where the song plays the automatic style, a groove of the starting point's name becomes the
     * song's.
     */
    fun pour(start: GrooveStart) {
        val text = draft.current ?: return
        val reading = draft.readingOf(text)
        val startName = when (start) {
            is GrooveStart.Blank -> start.name
            is GrooveStart.Preset -> start.choice.style.name
        }
        val name = session.editedStyle()?.name ?: numberedGrooveName(startName, reading.grooves.map { it.name } + reading.referencedGrooves)
        when (start) {
            is GrooveStart.Blank -> session.newGroove(name)
            is GrooveStart.Preset -> session.pick(start.choice.copy(style = start.choice.style.normalized().copy(name = name)), start.tab)
        }
    }

    /** Whether the groove edited, named [from], may be named [name] in the song ([isGrooveNameFree]). */
    fun canRename(from: String, name: String) = draft.current?.let { isGrooveNameFree(it, from, name) } == true

    /**
     * The groove named [from] named [name] wherever the song names it ([withGrooveRenamed]), one undo step, still the
     * groove edited where it was; nothing where [canRename] says no.
     */
    fun rename(from: String, name: String) {
        if (!canRename(from, name)) return
        session.rename(from = from, to = BackingStyle(name = name, tracks = emptyList()).normalized().name) { text ->
            withGrooveRenamed(text, from, name, builtIns)
        }
    }

    /**
     * Stops the sheet's loop and writes the grooves edited into the song's file through [sectionGrooves], once, and only
     * where they changed ([songGrooveWriteOf]).
     */
    fun close(sectionGrooves: SongSectionGrooves) {
        if (player.isPlaying.value) player.stop()
        sectionGrooves.writeEdited(fileName = fileName, fileText = fileText, openedText = openedText, draft = draft.current ?: openedText, builtIns = builtIns)
    }
}

/**
 * The section a song's groove sheet was opened for, which a groove created there is given: its grids' [environments], or
 * the lyric section sung over a grid whose directive is [sung]; it plays in [timeSignature], and the automatic style where
 * [isAutomatic].
 */
data class SongGrooveTarget(val environments: List<Int>, val sung: Int?, val timeSignature: TimeSignature, val isAutomatic: Boolean)

/** What a new groove of a song starts from: a blank one named [Blank.name], or a copy of a preset picked. */
sealed interface GrooveStart {

    data class Blank(val name: String) : GrooveStart

    data class Preset(val choice: GrooveChoice, val tab: GroovePickerTab) : GrooveStart
}
