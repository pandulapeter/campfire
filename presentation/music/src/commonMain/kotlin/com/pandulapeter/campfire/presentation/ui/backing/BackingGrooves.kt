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
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.data.model.groove.Groove
import com.pandulapeter.campfire.data.model.groove.GrooveOrigin
import com.pandulapeter.campfire.data.model.library.LibraryFiles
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
 * The Backing screen's grooves and the library: what the groove picker offers ([choices]), and Save, Save as new…, Save
 * as song…, and Start over, each acting on the groovebox's [session] and the groove it edits
 * ([BackingSession.editedGroove]; picking a groove and New groove are any session's). A question a save asks (a name, a
 * name taken, a file changed meanwhile) is [saving], which the screen draws and answers here. A library groove is renamed
 * ([rename]) and deleted ([delete]) here too, from any picker's Yours rows.
 *
 * @param openSong Opens a song Save as song wrote in song details.
 * @param normalizeForSearch The app's search normalization, which the picker's search compares the choices with.
 * @param isLibraryReadOnly Whether read only mode is in effect, which hides every library write this offers: the saves,
 *   and the picker's Rename and Delete. The draft, the device's, stays editable.
 */
class BackingGrooves(
    private val scope: CoroutineScope,
    private val session: BackingSession,
    songs: StateFlow<Map<String, Song>>,
    private val useCases: LibraryUseCases,
    private val messageSink: MessageSink,
    private val openSong: (Song) -> Unit,
    val normalizeForSearch: (String) -> String,
    val isLibraryReadOnly: StateFlow<Boolean>,
) {

    private val draft = session.draft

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

    /**
     * The songs whose chart From a song… offers ([chartSongsOf]), by title, null until worked out, off the main thread,
     * from what the scan read of them (`Song.backingChart`), never by reading a file again.
     */
    val chartSongs: StateFlow<List<ChartSong>?> = songs.map { chartSongsOf(it.values, normalizeForSearch) }.flowOn(Dispatchers.Default).asState(scope, null)

    /**
     * From a song…'s pick: the [sections] of [song]'s chart ([chartWithSectionsOf], all of them where it has one) in place
     * of the draft's, as a copy ([BackingDraftText.withChart]), one undo step, heard from the next beat. A section's groove
     * edited that the chart took away leaves the song's edited.
     */
    fun takeChart(song: ChartSong, sections: Set<Int>) {
        val chart = chartWithSectionsOf(song.chart, sections)
        val written = draft.update { BackingDraftText.withChart(it, chart) } ?: return
        println("Backing chart taken from a song: ${sections.size} of ${song.sectionCount} sections")
        session.heard(written)
        session.editedGroove.value?.let { edited -> if (edited !in draft.readingOf(written).referencedGrooves) session.edit(null) }
    }

    private val _saving = MutableStateFlow<GrooveSaving?>(null)

    /** The question a save is waiting on, or null. */
    val saving: StateFlow<GrooveSaving?> = _saving.asStateFlow()

    /** The session the question in [saving] was asked for: the groovebox's, or a song's on the editor's Backing pane ([saveAsNew]). */
    private var askedFor: BackingSession = session

    /**
     * Save: over the library groove the draft came from, only where its file still holds what it was opened with
     * ([GrooveSaving.Changed] where it changed meanwhile); a built-in, none, or a groove sync deleted or renamed is
     * Save as new… instead.
     */
    fun save() {
        askedFor = session
        val style = session.editedStyle() ?: return
        val target = saveTargetOf(draft.originOf(style.name), grooves.value) ?: return saveAsNew()
        messageSink.launchLibraryChange("Groove saved") {
            println("Backing groove saved")
            val saved = useCases.saveGroove(style = style, fileName = target.fileName, expectedText = target.text)
            when {
                saved != null -> onSaved(saved, style.name)
                useCases.getGroove(target.fileName) == null -> _saving.value = GrooveSaving.Naming(isSong = false, name = style.name)
                else -> {
                    println("Backing groove changed meanwhile: asked")
                    _saving.value = GrooveSaving.Changed(fileName = target.fileName, name = style.name)
                }
            }
        }
    }

    /**
     * Save as new…: asks the groove edited a name, its own offered. [from] is the groovebox's session, or the editor's Backing
     * pane's on a song (the song's groove kept as a library groove for other songs), whose groove is saved as it is, its name in the
     * song and its origin untouched; one playing no style of its own has nothing to save.
     */
    fun saveAsNew(from: BackingSession = session) {
        val style = from.editedStyle() ?: return
        askedFor = from
        _saving.value = GrooveSaving.Naming(isSong = false, name = style.name)
    }

    /** Save as song…: asks the song a title. */
    fun saveAsSong() {
        askedFor = session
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
        val style = session.editedStyle() ?: return
        messageSink.launchLibraryChange("Groove saved over a changed file") {
            println("Backing groove saved over a changed file")
            useCases.saveGroove(style = style, fileName = changed.fileName, expectedText = null)?.let { onSaved(it, style.name) }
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
                session.player.updateTrackMix { BackingTrackMixes() }
                session.heard(text)
            }
            session.edit(null)
        }
    }

    /**
     * Whether the library groove in [exceptFileName] may be named [name]: never a blank or reserved name
     * ([ChordProBacking.isReservedName]), nor one another library groove has as the file compares names; its own in
     * another case is free.
     */
    fun isLibraryNameFree(name: String, exceptFileName: String): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || ChordProBacking.isReservedName(trimmed)) return false
        return grooves.value.orEmpty().none { it.fileName != exceptFileName && LibraryFiles.isSameLibraryName(it.name, trimmed) }
    }

    /**
     * Names the library groove in [fileName] [name]. The draft's grooves from that file follow it where they still have
     * its old name and the new one is free in the draft ([followRename]), their tracks untouched; elsewhere the draft
     * keeps its own, whose Save is then Save as new….
     */
    fun rename(fileName: String, name: String) {
        val old = grooves.value?.firstOrNull { it.fileName == fileName }?.name
        messageSink.launchLibraryChange("Groove renamed") {
            val renamed = useCases.renameGroove(fileName, name.trim())
            if (renamed == null) {
                println("Backing library groove rename: not found")
                return@launchLibraryChange
            }
            println("Backing library groove renamed")
            if (old != null && followRename(fileName = fileName, old = old, renamed = renamed)) println("Backing library groove renamed: draft followed")
        }
    }

    /**
     * The draft's grooves from the library file [fileName] named [old] renamed as [renamed], one undo step each, the origin
     * moving to the renamed file; whether any did. Never one the draft names otherwise, nor where another groove of the
     * draft has the new name, which would make two grooves one.
     */
    private fun followRename(fileName: String, old: String, renamed: Groove): Boolean {
        val text = draft.current ?: return false
        val reading = draft.readingOf(text)
        val builtIns = builtIns.value.orEmpty()
        val follows = (listOfNotNull(reading.style?.name) + reading.grooves.map { it.name }).distinct().any { name ->
            name == old && (draft.originOf(name) as? GrooveOrigin.Library)?.fileName == fileName
        }
        if (!follows || !isGrooveNameFree(reading, from = old, name = renamed.name, builtIns = builtIns)) return false
        session.rename(from = old, to = renamed.name) { withGrooveRenamed(it, old, renamed.name, builtIns) }
        draft.saved(GrooveOrigin.Library(fileName = renamed.fileName, text = renamed.text), groove = renamed.name)
        return true
    }

    /**
     * Deletes the library groove in [fileName]. A draft that came from it plays on, its Save then Save as new…; a song
     * holds its own copy.
     */
    fun delete(fileName: String) {
        messageSink.launchLibraryChange("Groove deleted") {
            useCases.deleteGroove(fileName)
            println("Backing library groove deleted")
        }
    }

    private fun writeNamed(name: String, fileName: String?, breadcrumb: String) {
        val source = askedFor
        val style = source.editedStyle() ?: return
        val named = style.copy(name = name).normalized()
        messageSink.launchLibraryChange("Groove saved as new") {
            println(if (source === session) breadcrumb else "$breadcrumb from a song")
            val saved = useCases.saveGroove(style = named, fileName = fileName, expectedText = null) ?: return@launchLibraryChange
            if (source === session) {
                // The draft takes the name it was saved under, wherever the groove plays, so that it reads as the groove it
                // now is; an undo puts the old name back with the origin it had.
                draft.update { BackingDraftText.withGrooveReplaced(it, style.name, named) }?.let(session::heard)
                session.renamed(from = style.name, to = named.name)
                onSaved(saved, named.name)
            } else {
                messageSink.sendMessage(Message.GrooveSaved)
            }
        }
    }

    private fun onSaved(groove: Groove, name: String) {
        draft.saved(GrooveOrigin.Library(fileName = groove.fileName, text = groove.text), groove = name)
        messageSink.sendMessage(Message.GrooveSaved)
    }

    private fun saveAsSongTitled(title: String) {
        val text = draft.current ?: return
        val builtIns = builtIns.value.orEmpty()
        val builtInIdOf = { style: BackingStyle ->
            builtIns.firstOrNull { (_, builtIn) -> style.isFullyRead && builtIn.normalized() == style.normalized() }?.first
        }
        val song = BackingDraftText.asSong(text, title, builtInIdOf)
        val isBuiltIn = draft.readingOf(text).style?.let(builtInIdOf) != null
        messageSink.launchLibraryChange("Groove saved as song") {
            println(if (isBuiltIn) "Backing saved as song: built-in style" else "Backing saved as song: own style")
            openSong(useCases.createSongFromText(song))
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
