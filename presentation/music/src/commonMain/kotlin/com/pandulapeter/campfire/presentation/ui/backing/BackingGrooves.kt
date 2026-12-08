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
import com.pandulapeter.campfire.data.model.groove.Groove
import com.pandulapeter.campfire.data.model.groove.GrooveOrigin
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.state.LibraryUseCases
import com.pandulapeter.campfire.presentation.ui.state.asState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * The Backing screen's groove and the library: what the groove picker offers ([choices]), and Save, Save as new…, Save
 * as song…, and Start over, each written through the [draft] and heard through the [player] (New groove is any
 * session's, `BackingSession.newGroove`). A question a save asks (a name, a name taken, a file changed meanwhile) is
 * [saving], which the screen draws and answers here.
 *
 * @param openSong Opens a song Save as song wrote in song details.
 */
class BackingGrooves(
    private val scope: CoroutineScope,
    private val draft: BackingDraft,
    private val player: BackingPlayer,
    songs: StateFlow<Map<String, Song>>,
    private val useCases: LibraryUseCases,
    private val messageSink: MessageSink,
    private val openSong: (Song) -> Unit,
) {

    /** Every built-in that reads, by id, in the picker's order; null until they are read, once. */
    val builtIns: StateFlow<List<Pair<String, BackingStyle>>?> = flow { emit(readBuiltIns()) }.asState(scope, null)

    /** The library's grooves, null until they are read. */
    val grooves: StateFlow<List<Groove>?> = useCases.getGrooves().map { it.data }.asState(scope, null)

    /**
     * The picker's three lists, null until the built-ins are read. Worked out off the main thread, since the songs' own
     * styles are parsed from what the scan read of them (`Song.backingStyles`), never by reading a file again.
     */
    val choices: StateFlow<GrooveChoices?> = combine(builtIns, grooves, songs) { builtIns, grooves, songs ->
        builtIns?.let { grooveChoicesOf(builtIns = it, grooves = grooves.orEmpty(), songs = songs.values) }
    }.flowOn(Dispatchers.Default).asState(scope, null)

    private val _saving = MutableStateFlow<GrooveSaving?>(null)

    /** The question a save is waiting on, or null. */
    val saving: StateFlow<GrooveSaving?> = _saving.asStateFlow()

    /** The draft the question in [saving] was asked for: the groovebox's, or a song's on Edit backing ([saveAsNew]). */
    private var askedFor: BackingDraft = draft

    /**
     * Save: over the library groove the draft came from, only where its file still holds what it was opened with
     * ([GrooveSaving.Changed] where it changed meanwhile); a built-in, none, or a groove sync deleted or renamed is
     * Save as new… instead.
     */
    fun save() {
        askedFor = draft
        val style = draft.current?.let { draft.readingOf(it).style } ?: return
        val target = saveTargetOf(draft.origin.value, grooves.value) ?: return saveAsNew()
        messageSink.launchLibraryChange("Groove saved") {
            println("Backing groove saved")
            val saved = useCases.saveGroove(style = style, fileName = target.fileName, expectedText = target.text)
            when {
                saved != null -> onSaved(saved)
                useCases.getGroove(target.fileName) == null -> _saving.value = GrooveSaving.Naming(isSong = false, name = style.name)
                else -> {
                    println("Backing groove changed meanwhile: asked")
                    _saving.value = GrooveSaving.Changed(fileName = target.fileName, name = style.name)
                }
            }
        }
    }

    /**
     * Save as new…: asks the groove a name, its own offered. [from] is the groovebox's draft, or Edit backing's on a song
     * (the song's style kept as a library groove for other songs), whose style is saved as it is, its name in the song
     * and its origin untouched; one playing no style of its own has nothing to save.
     */
    fun saveAsNew(from: BackingDraft = draft) {
        val style = from.current?.let { from.readingOf(it).style } ?: return
        askedFor = from
        _saving.value = GrooveSaving.Naming(isSong = false, name = style.name)
    }

    /** Save as song…: asks the song a title. */
    fun saveAsSong() {
        askedFor = draft
        _saving.value = GrooveSaving.Naming(isSong = true, name = "")
    }

    /**
     * The name a [GrooveSaving.Naming] was answered with: a song's title, written as a new song and opened; or a new
     * groove's, asked about first where a groove of the library takes the name ([GrooveSaving.NameTaken]).
     */
    fun named(name: String) {
        val naming = _saving.value as? GrooveSaving.Naming ?: return
        _saving.value = null
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        if (naming.isSong) return saveAsSongTitled(trimmed)
        val taken = grooveNamed(trimmed, grooves.value)
        if (taken == null) {
            writeNamed(name = trimmed, fileName = null, breadcrumb = "Backing groove saved as new")
        } else {
            println("Backing groove name taken: asked")
            _saving.value = GrooveSaving.NameTaken(name = trimmed, groove = taken)
        }
    }

    /** Replace, the answer to a name taken: the groove written over the one that has the name. */
    fun replace() {
        val taken = _saving.value as? GrooveSaving.NameTaken ?: return
        _saving.value = null
        writeNamed(name = taken.name, fileName = taken.groove.fileName, breadcrumb = "Backing groove saved as new: replaced")
    }

    /** Another name, the other answer to a name taken: the name asked again, the one taken offered to edit. */
    fun renameTaken() {
        val taken = _saving.value as? GrooveSaving.NameTaken ?: return
        _saving.value = GrooveSaving.Naming(isSong = false, name = taken.name)
    }

    /** Save over it, the answer to a file changed meanwhile: written over whatever the file holds now. */
    fun overwrite() {
        val changed = _saving.value as? GrooveSaving.Changed ?: return
        _saving.value = null
        val style = draft.current?.let { draft.readingOf(it).style } ?: return
        messageSink.launchLibraryChange("Groove saved over a changed file") {
            println("Backing groove saved over a changed file")
            useCases.saveGroove(style = style, fileName = changed.fileName, expectedText = null)?.let { onSaved(it) }
        }
    }

    /** [question] put away unanswered, nothing written; nothing where another question has taken its place. */
    fun dismiss(question: GrooveSaving) {
        if (_saving.value == question) _saving.value = null
    }

    /** Start over: the starting draft, one undo step, the session's mix cleared with the style it was set for. */
    fun startOver() {
        scope.launch {
            val start = draft.starting()
            println("Backing started over")
            draft.pick(start.origin) { start.text }?.let { text ->
                player.updateTrackMix { BackingTrackMix() }
                player.update(text)
            }
        }
    }

    private fun writeNamed(name: String, fileName: String?, breadcrumb: String) {
        val source = askedFor
        val style = source.current?.let { source.readingOf(it).style } ?: return
        val named = style.copy(name = name).normalized()
        messageSink.launchLibraryChange("Groove saved as new") {
            println(if (source === draft) breadcrumb else "$breadcrumb from a song")
            val saved = useCases.saveGroove(style = named, fileName = fileName, expectedText = null) ?: return@launchLibraryChange
            if (source === draft) {
                // The draft takes the name it was saved under, so that it reads as the groove it now is; an undo puts the
                // old name back with the origin it had.
                draft.update { BackingDraftText.withStyle(it, named) }?.let(player::update)
                onSaved(saved)
            } else {
                messageSink.sendMessage(Message.GrooveSaved)
            }
        }
    }

    private fun onSaved(groove: Groove) {
        draft.saved(GrooveOrigin.Library(fileName = groove.fileName, text = groove.text))
        messageSink.sendMessage(Message.GrooveSaved)
    }

    private fun saveAsSongTitled(title: String) {
        val text = draft.current ?: return
        val style = draft.readingOf(text).style
        val builtInId = builtIns.value?.firstOrNull { (_, builtIn) -> style != null && builtIn.normalized() == style.normalized() }?.first
        messageSink.launchLibraryChange("Groove saved as song") {
            println(if (builtInId == null) "Backing saved as song: own style" else "Backing saved as song: built-in style")
            openSong(useCases.createSongFromText(BackingDraftText.asSong(text, title, builtInId)))
        }
    }

    private suspend fun readBuiltIns() = BuiltInBackingStyles.ids.mapNotNull { id ->
        try {
            BuiltInBackingStyles.read(id)?.let { id to it }
        } catch (exception: CancellationException) {
            throw exception
        } catch (_: Exception) {
            null
        }
    }
}
