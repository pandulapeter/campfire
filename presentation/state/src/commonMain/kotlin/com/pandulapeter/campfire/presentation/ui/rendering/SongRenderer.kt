/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.rendering

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.ChordProSummaryCache
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.chordpro.pictures.ChordProSvgPictures
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabs
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.edit.ChordProLanguages
import com.pandulapeter.campfire.chordpro.edit.ChordProChordLinesAbove
import com.pandulapeter.campfire.chordpro.edit.ChordProPrettifier
import com.pandulapeter.campfire.chordpro.grid.ChordProGridRowBreaks
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.scales.SongKeys
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineBreaks
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.domain.api.text.NormalizeSearchTextUseCase
import com.pandulapeter.campfire.domain.api.text.NormalizeTextUseCase
import com.pandulapeter.campfire.presentation.mapper.toChordNotation
import com.pandulapeter.campfire.presentation.mapper.toPreferFlats
import com.pandulapeter.campfire.presentation.ui.tabs.TabReading
import com.pandulapeter.campfire.presentation.ui.tabs.readerTextOf
import org.koin.core.annotation.Single
import kotlin.concurrent.Volatile

/**
 * What a song and its key look like on the screen, in the editor and in the PDF, and the folded text the pickers search:
 * pure functions of their arguments over `:libs:chordpro` and two text use cases, so that a screen needs this rather than
 * the whole view model to draw a key. Everything that depends on the notation the editor's field is written in takes it
 * as a parameter; the view model's `editorNotation` is where it comes from.
 *
 * Public because the public view model's constructor takes it.
 */
@Single
class SongRenderer(
    private val normalizeText: NormalizeTextUseCase,
    private val normalizeSearchText: NormalizeSearchTextUseCase,
) {

    /**
     * Parses a song file and applies the file's own `{transpose}` — the one it opens with and the ones further down
     * it — the transposition the user picked and the spelling they prefer, which is what the viewer renders. Build it
     * once for each set of the three rather than on every recomposition, which for a long song would be wasteful. It
     * touches nothing but its arguments and stateless functions, so it may run on a background thread, and it does:
     * see `rememberSongLyricsModel`. The song is read as written, its `{key}` included, as the editor's Visual pane shows it;
     * in a numbering, one that names no key is counted from the key its chords suggest ([inferredKeyOf]), as the song
     * details screen counts it.
     */
    fun renderSong(
        text: String,
        transposition: Int,
        spelling: UserPreferences.ChordSpelling,
        tabs: TabReading? = null,
    ) = transposedSong(text, transposition, spelling, tabs, readsKeyOfChords = false).let { song ->
        // Only a numbering asks for the key a song naming none is in, which is a walk over the whole song.
        notatedSong(song, spelling, inferredKey = if (spelling.notation.isNumbering) inferredKeyOf(song) else null)
    }

    /**
     * [renderSong] up to its last step: the song moved and spelled as the viewer shows it, but still in the standard
     * notation, which is what its chords are read from for their diagrams — in a numbering the page names a chord by a
     * step of the key, which says nothing about the notes without the stretch of the song it stands in.
     *
     * @param tabs Who the song is shown to: the directives, sections, tabs, and notation (`{start_of_abc-piano}`) written
     *   for another instrument are left out (`readerTextOf`), every tab is moved to their strings along with the
     *   transposition, and what was decided for them is written above it (see `ChordProTabs`). Null leaves every tab and
     *   tune as written and the transposition alone moves them, which is all a reader of the chords alone needs.
     * @param readsKeyOfChords Whether a capo chart's `{key}` is read as the key its chords are in before it is moved
     *   (`SongKeys.withKeyOfChords`), so that a page in the sounding key names the key it sounds in, whichever key the
     *   file wrote. Only [renderSong], which the editor's Visual pane shows the file as written by, reads it as written.
     * @param capo How many semitones of [transposition] a tab's frets are not moved by, see
     *   `SongPlayback.tabCapoFor`: a tab's frets are counted from the capo played, so they move by the rest alone.
     */
    fun transposedSong(
        text: String,
        transposition: Int,
        spelling: UserPreferences.ChordSpelling,
        tabs: TabReading? = null,
        readsKeyOfChords: Boolean = true,
        capo: Int = 0,
    ): ChordProSong {
        val parsed = ChordProParser.parse(tabs?.readerTextOf(text) ?: text).let { if (readsKeyOfChords) SongKeys.withKeyOfChords(it) else it }
        // The file's own {transpose} (the one it opens with), the reader's, and the modulations further down: all
        // three are the transposition's to apply, and it leaves a song none of them and no capo move exactly as it is.
        // The tabs of an instrument they are hidden from are not worth moving.
        val transposed = ChordProTransposer.transpose(parsed, parsed.metadata.transpose + transposition, spelling.accidentals.toPreferFlats(), tabs?.player?.takeUnless { it.hidesTabs }, capo)
        return tabs?.let { reading ->
            ChordProSvgPictures.withNotices(ChordProTabs.withNotices(transposed, reading.player, reading.labels::describe), reading.labels.svgNotShown)
        } ?: transposed
    }

    /**
     * The last step of [renderSong], and on the model only: the file stays in the standard notation, which the
     * transposition works in, and in the ASCII `#` and `b` the chords are drawn with `♯` and `♭` in place of.
     *
     * @param inferredKey The key a song whose file names none is in, in the standard notation and in the frame of [song]'s
     *   chords ([movedKey]): what a numbering counts it from, the song itself still naming no key.
     */
    fun notatedSong(song: ChordProSong, spelling: UserPreferences.ChordSpelling, inferredKey: String? = null) =
        ChordProNotation.withAccidentalSigns(ChordProNotation.toNotation(song, spelling.notation.toChordNotation(), fallbackKey = inferredKey))

    /**
     * The key the song's chords were found in when its text was read (`InferredSongKeys`), after the file's own
     * `{transpose}`, moved by [transposition] alone into the frame of the chords [transposedSong] gives for it, still in
     * the standard notation: what [notatedSong] counts a numbering from, and what [renderKey] names.
     */
    fun movedKey(inferredKey: String, transposition: Int, spelling: UserPreferences.ChordSpelling) =
        ChordProTransposer.transpose(keyOnly(inferredKey), transposition, spelling.accidentals.toPreferFlats(), null).metadata.key

    /**
     * The key a song sounds in once everything that moves it has been applied: the file's own `{transpose}`, the
     * [transposition] that takes its chords to the ones that sound (the reader's and the capo played,
     * `SongPlayback.soundingTransposition`) and the spelling they read chords in, from the key its chords are written in
     * ([Song.chordsKey], one reading of a capo chart's `{key}`). Null for a file that declares no `{key}`, which the lists
     * then say nothing about.
     *
     * It is what [renderSong] arrives at, worked out without the song's text: the library's metadata is read at
     * startup and its lyrics are not, so a list that had to parse a file to name its key would be reading the whole
     * library a second time to fill in one line of each row. Both steps rewrite the key of whatever song they
     * are handed, so what they are handed here is a song that is nothing but that key.
     *
     * @param inferredKey The key the song's chords were found in when its text was read (`InferredSongKeys`), which names
     *   a file that declares none. It was found after the file's own `{transpose}`, so it is moved by the [transposition]
     *   alone.
     */
    fun renderKey(song: Song, transposition: Int, spelling: UserPreferences.ChordSpelling, inferredKey: String? = null) =
        renderKey(key = song.chordsKey, transpose = song.transpose, transposition = transposition, spelling = spelling)
            ?: inferredKey?.takeIf { song.key.isNullOrBlank() }?.let { renderKey(key = it, transpose = 0, transposition = transposition, spelling = spelling) }

    /**
     * [renderKey] for a song known only by the two things it depends on: the [key] its chords are written in, read by its
     * name alone (`SongKeys.nameOf`), and the [transpose] it opens with.
     */
    fun renderKey(key: String?, transpose: Int, transposition: Int, spelling: UserPreferences.ChordSpelling) = key?.let {
        notatedSong(ChordProTransposer.transpose(keyOnly(SongKeys.nameOf(it)), transpose + transposition, spelling.accidentals.toPreferFlats(), null), spelling).metadata.key
    }

    private fun keyOnly(key: String) = ChordProSong(metadata = ChordProMetadata(key = key), blocks = emptyList())

    /**
     * Formats the current editor draft without saving it or changing its chord notation, its chords written on a line
     * above a lyric set into it (`ChordProChordLinesAbove`): the editor's Prettify is where they are moved once the
     * card offering it was closed. Only this asked-for formatting moves them, never the one after a paste, since such a
     * line may be an instrumental bar. Its grids' lines are broken as the app writes them (`ChordProGridRowBreaks`), here
     * alone too: a paste, an import, and a draft keep their source's breaks.
     */
    fun prettifyText(text: String) = ChordProGridRowBreaks.withStandardRows(ChordProPrettifier.prettify(ChordProChordLinesAbove.merged(text) ?: text))

    /**
     * Transposes the chords of the editor's text in place, leaving everything else exactly as it was. Unlike the
     * viewer's transposition this rewrites the file: it is what the editor's "transpose text" does. The text is in the
     * editor's [notation], and is transposed in the standard one, which is the only one a semitone means anything in.
     */
    fun transposeText(text: String, semitones: Int, accidentals: UserPreferences.Accidentals, notation: UserPreferences.Notation) =
        ChordProNotation.convertText(
            ChordProTransposer.transposeText(fileTextOf(text, notation), semitones, accidentals.toPreferFlats()),
            UserPreferences.Notation.STANDARD.toChordNotation(),
            notation.toChordNotation(),
        )

    /**
     * The text of a file as the editor shows it: in [notation], a file written before every file was in the standard
     * notation brought into it on the way, and with plain line breaks ([ChordProLineBreaks]), the only ones the field's
     * own typing and the toolbar write. The last answer is kept, since the view model's `hasUnsavedEditorChanges`
     * asks again about the same file on every keystroke, and the stored draft off the main thread. The entry is an
     * immutable [EditorText] replaced whole, so a read sees an old or a new entry, never half of one.
     */
    fun editorTextOf(fileText: String, notation: UserPreferences.Notation): String {
        lastEditorText?.takeIf { it.fileText == fileText && it.notation == notation }?.let { return it.text }
        return ChordProNotation.convertText(ChordProLineBreaks.plain(fileText), UserPreferences.Notation.STANDARD.toChordNotation(), notation.toChordNotation()).also { text ->
            lastEditorText = EditorText(fileText = fileText, notation = notation, text = text)
        }
    }

    @Volatile
    private var lastEditorText: EditorText? = null

    /** Follows the editor's text as it is typed, see `ChordProSummaryCache`; its key comes out in the standard notation. */
    fun editorSummaryCache(notation: UserPreferences.Notation) = ChordProSummaryCache(notation.toChordNotation())

    /** A key in the standard notation, as the editor's field written in [notation] would write it. */
    fun editorKeyOf(key: String, notation: UserPreferences.Notation) = ChordProNotation.toNotation(song = keyOnly(key), notation = notation.toChordNotation()).metadata.key

    /**
     * The editor's text, written in [notation], as the file is to hold it: in the standard notation, and with the line
     * breaks of [replacedFileText], what the file holds until then, and the strokes on it still on their words and
     * notes, where it is about to be written. The last answer in
     * the standard notation is kept as [editorTextOf]'s is: an edit on the Visual pane reads the field's text that the
     * draft followed a moment before, and each reading parses the whole song.
     */
    fun fileTextOf(editorText: String, notation: UserPreferences.Notation, replacedFileText: String? = null): String {
        val text = lastFileText?.takeIf { it.text == editorText && it.notation == notation }?.fileText
            ?: ChordProNotation.convertText(editorText, notation.toChordNotation(), UserPreferences.Notation.STANDARD.toChordNotation()).also { fileText ->
                lastFileText = EditorText(fileText = fileText, notation = notation, text = editorText)
            }
        return if (replacedFileText == null) text else writtenDrawings.write(replaced = replacedFileText, text = text)
    }

    @Volatile
    private var lastFileText: EditorText? = null
    private val writtenDrawings = WrittenDrawings()

    /**
     * Accent and case insensitive text, for a screen that has to sort or search through something the library did
     * not put in order for it - the picker of every language there is, which is ordered by a name that depends on
     * the language the app is set to and so cannot be ordered anywhere below the UI.
     */
    fun normalize(text: String) = normalizeText(text)

    /** What the pickers' search fields and the tag suggestions compare, the same key the two list screens search by. */
    fun normalizeForSearch(text: String) = normalizeSearchText(text)

    /**
     * The language a piece of text names, for the picker's search field: a reader who knows a song is in Hungarian
     * may well type `hun` or `HU` rather than the word the app would show them, and either has to find the one row
     * the library files that language under.
     */
    fun languageCode(value: String) = ChordProLanguages.code(value)

    /** [text] is [fileText] as an editor showing [notation] shows it, see [editorTextOf]. */
    private class EditorText(val fileText: String, val notation: UserPreferences.Notation, val text: String)
}
