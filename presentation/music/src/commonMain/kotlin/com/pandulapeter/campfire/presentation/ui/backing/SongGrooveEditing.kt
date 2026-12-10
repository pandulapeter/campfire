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
import com.pandulapeter.campfire.presentation.ui.playing.SongPlayback
import kotlinx.coroutines.CoroutineScope

/**
 * Song details' groove sheet over the song [fileName], whose file held [fileText] as it opened: a [session] of its own
 * over the song's text, a built-in the song or a section names by its id alone read as a copy, as the song editor opens it
 * ([SongBackingText.openedTextOf]), with a history of its own and nothing written while it is open ([close] writes).
 * It plays through [player] at the song's [playback] (its pitch and per-device tempo, [SongBackingPlayback.sourceOf]),
 * looping only the plays of the groove edited ([OnlyGroove]), the session's track mix heard. It opens editing [groove],
 * the groove of the section it was opened for by its name, the song's where null.
 */
class SongGrooveEditing(
    scope: CoroutineScope,
    val fileName: String,
    private val fileText: String,
    playback: SongPlayback,
    private val builtIns: List<Pair<String, BackingStyle>>,
    private val player: BackingPlayer,
    groove: String?,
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
