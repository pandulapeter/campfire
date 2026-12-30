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

import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.chordpro.grid.ChordProChartCopy
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.data.model.style.LibraryStyle
import com.pandulapeter.campfire.data.model.style.StyleOrigin
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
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
 * The Backing screen's styles and the library: what the style picker offers ([choices]), and Save, Save as new…, Save
 * as song…, and Start over, each acting on the groovebox's [session] and the style it edits
 * ([BackingSession.editedStyle]; picking a style and New style are any session's). A question a save asks (a name, a
 * name taken, a file changed meanwhile) is [saving], which the screen draws and answers here. A library style is renamed
 * ([rename]) and deleted ([delete]) here too, from any picker's Yours rows.
 *
 * @param openSong Opens a song Save as song wrote in song details.
 * @param songRenderer Folds the names the pickers sort and search by, as the songs list does.
 * @param isReadOnly Whether read only mode is in effect, which hides every library write this offers (the saves, and the
 *   picker's Rename and Delete) and locks the Backing screen's draft but for a style or a chart picked to play.
 */
class BackingStyles(
    private val scope: CoroutineScope,
    private val session: BackingSession,
    songs: StateFlow<Map<String, Song>>,
    private val useCases: LibraryUseCases,
    private val messageSink: MessageSink,
    private val openSong: (Song) -> Unit,
    private val songRenderer: SongRenderer,
    val isReadOnly: StateFlow<Boolean>,
) {

    private val draft = session.draft

    /** The app's search normalization, which the picker's search compares the choices with. */
    val normalizeForSearch: (String) -> String = songRenderer::normalizeForSearch

    /**
     * Every built-in that reads, by id, in the picker's order; null until they are read, once, off the main thread: they
     * are read while the view model is built, before the app's first frame.
     */
    val builtIns: StateFlow<List<Pair<String, BackingStyle>>?> = flow { emit(readBuiltIns()) }.flowOn(Dispatchers.Default).asState(scope, null)

    /** The library's styles, null until they are read. */
    val styles: StateFlow<List<LibraryStyle>?> = useCases.getStyles().map { it.data }.asState(scope, null)

    /**
     * The picker's three lists, null until the built-ins are read. Worked out off the main thread, since the songs' own
     * styles are parsed from what the scan read of them (`Song.backingStyles`), never by reading a file again.
     */
    val choices: StateFlow<StyleChoices?> = combine(builtIns, styles, songs) { builtIns, styles, songs ->
        builtIns?.let { styleChoicesOf(builtIns = it, styles = styles.orEmpty(), songs = songs.values) }
    }.flowOn(Dispatchers.Default).asState(scope, null)

    /**
     * The progressions Replace… offers ([BuiltInCharts]), in their reference keys, null until they are read; the sheet
     * moves them to the draft's key ([chartSongInKeyOf]). Parsed off the main thread, like [builtIns].
     */
    val chartPresets: StateFlow<List<ChartSong>?> = flow { emit(BuiltInCharts.readAll()) }.flowOn(Dispatchers.Default).asState(scope, null)

    /**
     * The songs whose chart Replace… offers ([chartSongsOf]), by title, null until worked out, off the main thread,
     * from what the scan read of them (`Song.backingChart`), never by reading a file again.
     */
    val chartSongs: StateFlow<List<ChartSong>?> = songs.map { chartSongsOf(it.values, songRenderer::normalize) }.flowOn(Dispatchers.Default).asState(scope, null)

    /**
     * Replace…'s pick, a progression ([isProgression]) or a song: the [sections] of [song]'s chart ([chartWithSectionsOf], all of them where it has one) in place
     * of the draft's, as a copy ([BackingDraftText.withChart]), its key, tempo, and meter included, one undo step, heard from the next beat. A section's style
     * edited that the chart took away leaves the song's edited.
     */
    fun takeChart(song: ChartSong, sections: Set<Int>, isProgression: Boolean) {
        val chart = chartWithSectionsOf(song.chart, sections)
        val written = draft.update { BackingDraftText.withChart(it, chart) }
        draft.keepTakenChart(chartCopy())
        if (written == null) return
        if (isProgression) {
            println("Backing chart taken from a progression: ${song.fileName}")
        } else {
            println("Backing chart taken from a song: ${sections.size} of ${song.sectionCount} sections")
        }
        session.heard(written)
        session.editedStyleName.value?.let { edited -> if (edited !in draft.readingOf(written).referencedStyles) session.edit(null) }
    }

    /**
     * Whether taking another chart loses the player's own work: a chart neither as it was last taken nor the starting one,
     * or a style only its sections play, which goes with them ([isStyleOnlyInDraft]).
     */
    fun isChartEdited(): Boolean {
        val chart = chartCopy()
        val reading = draft.current?.let(draft::readingOf)
        if (reading != null && reading.styles.any { it.name != reading.style?.name && isStyleOnlyInDraft(it, choices.value) }) return true
        return chart != draft.takenChart && chart != chartCopyOf(BackingDraftText.of(bpm = MetronomePattern.DEFAULT_BPM, style = null))
    }

    private fun chartCopy() = draft.current?.let(::chartCopyOf)

    /** The chart of [text] with no style named, as a song's is copied. */
    private fun chartCopyOf(text: String) = ChordProChartCopy.chartOf(text, draft.readingOf(text).song.metadata)

    private val _saving = MutableStateFlow<StyleSaving?>(null)

    /** The question a save is waiting on, or null. */
    val saving: StateFlow<StyleSaving?> = _saving.asStateFlow()

    /** The session the question in [saving] was asked for: the groovebox's, or a song's on the editor's Visual pane ([saveAsNew]). */
    private var askedFor: BackingSession = session

    /**
     * Save: over the library style the draft came from, only where its file still holds what it was opened with
     * ([StyleSaving.Changed] where it changed meanwhile); a built-in, none, or a style sync deleted or renamed is
     * Save as new… instead.
     */
    fun save() {
        askedFor = session
        val style = session.editedStyle() ?: return
        val target = saveTargetOf(draft.originOf(style.name), styles.value) ?: return saveAsNew()
        messageSink.launchLibraryChange("Style saved") {
            println("Backing style saved")
            val saved = useCases.saveStyle(style = style, fileName = target.fileName, expectedText = target.text)
            when {
                saved != null -> onSaved(saved, style.name)
                useCases.getStyle(target.fileName) == null -> _saving.value = StyleSaving.Naming(isSong = false, name = style.name)
                else -> {
                    println("Backing style changed meanwhile: asked")
                    _saving.value = StyleSaving.Changed(fileName = target.fileName, name = style.name)
                }
            }
        }
    }

    /**
     * Save as new…: asks the style edited a name, its own offered, numbered apart from the library's
     * ([freeLibraryStyleName]). [from] is the groovebox's session, or the editor's Visual pane's on a song (the song's
     * style kept as a library style for other songs), whose style is saved as it is, its name in the song and its origin
     * untouched; one playing no style of its own has nothing to save.
     */
    fun saveAsNew(from: BackingSession = session) {
        val style = from.editedStyle() ?: return
        askedFor = from
        _saving.value = StyleSaving.Naming(isSong = false, name = freeLibraryStyleName(style.name, styles.value))
    }

    /** Save as song…: asks the song a title. */
    fun saveAsSong() {
        askedFor = session
        _saving.value = StyleSaving.Naming(isSong = true, name = "")
    }

    /**
     * The name a [StyleSaving.Naming] was answered with: a song's title, written as a new song and opened; or a new
     * style's, asked about first where a style of the library takes the name ([StyleSaving.NameTaken]).
     */
    fun named(name: String) {
        val naming = _saving.value as? StyleSaving.Naming ?: return
        _saving.value = null
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        if (naming.isSong) return saveAsSongTitled(trimmed)
        val taken = libraryStyleNamed(trimmed, styles.value)
        if (taken == null) {
            writeNamed(name = trimmed, fileName = null, breadcrumb = "Backing style saved as new")
        } else {
            println("Backing style name taken: asked")
            _saving.value = StyleSaving.NameTaken(name = trimmed, libraryStyle = taken)
        }
    }

    /** Replace, the answer to a name taken: the style written over the one that has the name. */
    fun replace() {
        val taken = _saving.value as? StyleSaving.NameTaken ?: return
        _saving.value = null
        writeNamed(name = taken.name, fileName = taken.libraryStyle.fileName, breadcrumb = "Backing style saved as new: replaced")
    }

    /** Another name, the other answer to a name taken: the name asked again, the one taken offered to edit. */
    fun renameTaken() {
        val taken = _saving.value as? StyleSaving.NameTaken ?: return
        _saving.value = StyleSaving.Naming(isSong = false, name = taken.name)
    }

    /** Save over it, the answer to a file changed meanwhile: written over whatever the file holds now. */
    fun overwrite() {
        val changed = _saving.value as? StyleSaving.Changed ?: return
        _saving.value = null
        val style = session.editedStyle() ?: return
        messageSink.launchLibraryChange("Style saved over a changed file") {
            println("Backing style saved over a changed file")
            useCases.saveStyle(style = style, fileName = changed.fileName, expectedText = null)?.let { onSaved(it, style.name) }
        }
    }

    /** [question] put away unanswered, nothing written; nothing where another question has taken its place. */
    fun dismiss(question: StyleSaving) {
        if (_saving.value == question) _saving.value = null
    }

    /** Start over: the starting draft, one undo step, the session's mix cleared with the style it was set for. */
    fun startOver() {
        scope.launch {
            val start = draft.starting()
            println("Backing started over")
            draft.pick(start.origin) { start.text }?.let { text ->
                session.updateTrackMix { BackingTrackMixes() }
                session.heard(text)
            }
            session.edit(null)
        }
    }

    /**
     * Whether the library style in [exceptFileName] may be named [name]: never a blank or reserved name
     * ([ChordProBacking.isReservedName]), nor one another library style has as the file compares names; its own in
     * another case is free.
     */
    fun isLibraryNameFree(name: String, exceptFileName: String): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || ChordProBacking.isReservedName(trimmed)) return false
        return styles.value.orEmpty().none { it.fileName != exceptFileName && LibraryFiles.isSameLibraryName(it.name, trimmed) }
    }

    /**
     * Names the library style in [fileName] [name]. The draft's styles from that file follow it where they still have
     * its old name and the new one is free in the draft ([followRename]), their tracks untouched; elsewhere the draft
     * keeps its own, whose Save is then Save as new….
     */
    fun rename(fileName: String, name: String) {
        val old = styles.value?.firstOrNull { it.fileName == fileName }?.name
        messageSink.launchLibraryChange("Style renamed") {
            val renamed = useCases.renameStyle(fileName, name.trim())
            if (renamed == null) {
                println("Backing library style rename: not found")
                return@launchLibraryChange
            }
            println("Backing library style renamed")
            if (old != null && followRename(fileName = fileName, old = old, renamed = renamed)) println("Backing library style renamed: draft followed")
        }
    }

    /**
     * The draft's styles from the library file [fileName] named [old] renamed as [renamed], one undo step each, the origin
     * moving to the renamed file; whether any did. Never one the draft names otherwise, nor where another style of the
     * draft has the new name, which would make two styles one.
     */
    private fun followRename(fileName: String, old: String, renamed: LibraryStyle): Boolean {
        val text = draft.current ?: return false
        val reading = draft.readingOf(text)
        val builtIns = builtIns.value.orEmpty()
        val follows = (listOfNotNull(reading.style?.name) + reading.styles.map { it.name }).distinct().any { name ->
            name == old && (draft.originOf(name) as? StyleOrigin.Library)?.fileName == fileName
        }
        if (!follows || !isStyleNameFree(reading, from = old, name = renamed.name, builtIns = builtIns)) return false
        session.rename(from = old, to = renamed.name) { withStyleRenamed(it, old, renamed.name, builtIns) }
        draft.saved(StyleOrigin.Library(fileName = renamed.fileName, text = renamed.text), styleName = renamed.name)
        return true
    }

    /**
     * Deletes the library style in [fileName]. A draft that came from it plays on, its Save then Save as new…; a song
     * holds its own copy.
     */
    fun delete(fileName: String) {
        messageSink.launchLibraryChange("Style deleted") {
            useCases.deleteStyle(fileName)
            println("Backing library style deleted")
        }
    }

    private fun writeNamed(name: String, fileName: String?, breadcrumb: String) {
        val source = askedFor
        val style = source.editedStyle() ?: return
        val named = style.copy(name = name).normalized()
        messageSink.launchLibraryChange("Style saved as new") {
            println(if (source === session) breadcrumb else "$breadcrumb from a song")
            val saved = useCases.saveStyle(style = named, fileName = fileName, expectedText = null) ?: return@launchLibraryChange
            if (source === session) {
                // The draft takes the name it was saved under, wherever the style plays, so that it reads as the style it
                // now is; an undo puts the old name back with the origin it had.
                draft.update { BackingDraftText.withStyleReplaced(it, style.name, named) }?.let(session::heard)
                session.renamed(from = style.name, to = named.name)
                onSaved(saved, named.name)
            } else {
                messageSink.sendMessage(Message.StyleSaved)
            }
        }
    }

    /** The song editor made the backing song details offered, which the player keeps only by saving the song. */
    fun onOfferedBackingMade() = messageSink.sendMessage(Message.BackingMade)

    private fun onSaved(libraryStyle: LibraryStyle, name: String) {
        draft.saved(StyleOrigin.Library(fileName = libraryStyle.fileName, text = libraryStyle.text), styleName = name)
        messageSink.sendMessage(Message.StyleSaved)
    }

    private fun saveAsSongTitled(title: String) {
        val text = draft.current ?: return
        val builtIns = builtIns.value.orEmpty()
        val builtInIdOf = { style: BackingStyle ->
            builtIns.firstOrNull { (_, builtIn) -> style.isFullyRead && builtIn.normalized() == style.normalized() }?.first
        }
        val song = BackingDraftText.asSong(text, title, builtInIdOf)
        val isBuiltIn = draft.readingOf(text).style?.let(builtInIdOf) != null
        messageSink.launchLibraryChange("Style saved as song") {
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
