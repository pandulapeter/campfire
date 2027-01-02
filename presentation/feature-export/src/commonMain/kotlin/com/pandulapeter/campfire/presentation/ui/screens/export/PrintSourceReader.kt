/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.export

import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.preferences.selectors
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.domain.api.export.IsExportedWithPicturesUseCase
import com.pandulapeter.campfire.domain.api.library.ScreenData
import com.pandulapeter.campfire.domain.api.songs.GetSongContentUseCase
import com.pandulapeter.campfire.presentation.mapper.toChordNotation
import com.pandulapeter.campfire.presentation.mapper.toPreferFlats
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.instrument.model.chordTuning
import com.pandulapeter.campfire.presentation.ui.instrument.model.storedChordShapes
import com.pandulapeter.campfire.presentation.ui.navigation.FeatureSwitches
import com.pandulapeter.campfire.presentation.ui.notation.NotationChordSpelling
import com.pandulapeter.campfire.presentation.ui.playing.EffectiveCapo
import com.pandulapeter.campfire.presentation.ui.playing.EffectiveTempo
import com.pandulapeter.campfire.presentation.ui.playing.SongPlayback
import com.pandulapeter.campfire.presentation.ui.playing.Transpositions
import com.pandulapeter.campfire.presentation.ui.playing.isCapoShownFor
import com.pandulapeter.campfire.presentation.ui.playing.shapeCapoFor
import com.pandulapeter.campfire.presentation.ui.playing.shapeNamesOf
import com.pandulapeter.campfire.presentation.ui.playing.shownSongOf
import com.pandulapeter.campfire.presentation.ui.playing.songAsPlayedOf
import com.pandulapeter.campfire.presentation.ui.playing.songReadingOf
import com.pandulapeter.campfire.presentation.ui.playing.soundingTransposition
import com.pandulapeter.campfire.presentation.ui.playing.tabCapoFor
import com.pandulapeter.campfire.presentation.ui.playing.withCapo
import com.pandulapeter.campfire.presentation.ui.playing.writtenSongOf
import com.pandulapeter.campfire.presentation.ui.print.PrintSong
import com.pandulapeter.campfire.presentation.ui.print.PrintSource
import com.pandulapeter.campfire.presentation.ui.print.printChordsOf
import com.pandulapeter.campfire.presentation.ui.print.printScaleAnalysisOf
import com.pandulapeter.campfire.presentation.ui.print.printScaleGroupsOf
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.rendering.inferredKeyOfText
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.songView.model.withSectionsNumbered
import com.pandulapeter.campfire.presentation.ui.tabs.TabNoticeLabels
import com.pandulapeter.campfire.presentation.ui.tabs.TabReading
import com.pandulapeter.campfire.presentation.ui.tabs.abcTablature
import com.pandulapeter.campfire.presentation.ui.tabs.tabReadingOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield

/**
 * Reads what the export screen exports, in two steps, since a whole library's chords and scales take seconds to work out
 * that only the PDF's pages need: [read] answers the options, the link, and the library's own files, and [analysed] adds
 * what is printed.
 *
 * @param awaitTranspositions Every song's transposition once the steps tapped just before the screen was opened are written,
 *   since what is exported is read once (`PlayingOverrides.awaitTranspositions`).
 * @param effectiveTempoOf The tempo a song plays at where it is opened, see `PlayingOverrides.effectiveTempoOf`.
 * @param effectiveCapoOf The fret a song is capoed at where it is opened, see `PlayingOverrides.effectiveCapoOf`.
 */
class PrintSourceReader(
    private val screenData: StateFlow<DataState<ScreenData>>,
    private val userPreferencesState: StateFlow<DataState<UserPreferences>>,
    private val awaitTranspositions: suspend () -> Transpositions,
    private val effectiveTempoOf: (songFileName: String, setlistFileName: String?, reading: Song?) -> EffectiveTempo,
    private val effectiveCapoOf: (songFileName: String, setlistFileName: String?, reading: Song?) -> EffectiveCapo,
    private val songRenderer: SongRenderer,
    private val getSongContent: GetSongContentUseCase,
    private val isExportedWithPictures: IsExportedWithPicturesUseCase,
) {

    /** The texts of the songs [dialog] exports and how each is played, not [PrintSource.isAnalysed] yet. */
    suspend fun read(dialog: DialogType.Export): PrintSource {
        val preferences = userPreferencesState.value.data
        val setlist = dialog.setlist
        val entries = when {
            setlist != null -> setlist.entries
            dialog.songs.isNotEmpty() -> dialog.songs.map { Setlist.Entry(it.fileName) }
            else -> listOf(Setlist.Entry(requireNotNull(dialog.song).fileName))
        }
        val songs = songsByFileName()
        val setlistFileName = dialog.playedSetlistFileName
        val transpositions = awaitTranspositions()
        val printSongs = entries.mapIndexed { index, entry ->
            val song = songs.songOf(entry.songFileName, dialog)
            PrintSong(
                fileName = entry.songFileName,
                title = song?.title ?: FollowedName.shownFileName(entry.songFileName).substringBeforeLast('.'),
                artist = song?.artist,
                filedArtist = song?.filedArtist,
                index = if (setlist == null) null else index + 1,
                note = entry.note,
                breaks = entry.breaks,
                transposition = transpositions[entry.songFileName, setlistFileName],
                song = null,
                text = getSongContent(entry.songFileName)?.text,
                asPlayed = songAsPlayedOf(playbackOf(entry.songFileName, setlistFileName, transpositions, preferences), preferences, isKeyShown = setlistFileName != null),
            )
        }
        // Several songs are titled by the screen, which counts them in the app's language.
        return PrintSource(
            title = setlist?.title ?: dialog.song?.title.orEmpty(),
            description = setlist?.description.orEmpty(),
            kind = if (setlist != null) PrintSource.Kind.SETLIST else if (dialog.songs.isNotEmpty()) PrintSource.Kind.SONGS else PrintSource.Kind.SONG,
            songs = printSongs,
            closingBreaks = setlist?.closingBreaks.orEmpty(),
            instrument = preferences?.instrument,
            areDrawingsShown = preferences?.areDrawingsEnabled != false,
            isAnalysed = false,
        ).withExtras(isExportedWithPictures)
    }

    /**
     * [source], which [read] made of [dialog], with its songs as they are printed for [player]: from the texts it holds, so
     * that the pages and the files are of the same songs.
     */
    internal suspend fun analysed(
        source: PrintSource,
        dialog: DialogType.Export,
        tabNoticeLabels: TabNoticeLabels,
        sectionLabels: DefaultSectionLabels,
        player: PrintPlayer = PrintPlayer(),
    ): PrintSource {
        val readerPreferences = userPreferencesState.value.data
        val preferences = readerPreferences?.of(player)
        // The tabs are printed for the reader as the screen shows them: theirs, moved to their strings. Asked for here,
        // since the readers of tabs are remembered on the main thread alone.
        val tabs = preferences?.let { tabReadingOf(preferences = it, labels = tabNoticeLabels) }
        return withContext(Dispatchers.Default) { analysed(source, dialog, sectionLabels, readerPreferences, preferences, tabs) }
    }

    /** [source] as [preferences] have it printed, whose tabs are read as [tabs], [readerPreferences] being the app's own. */
    private suspend fun analysed(
        source: PrintSource,
        dialog: DialogType.Export,
        sectionLabels: DefaultSectionLabels,
        readerPreferences: UserPreferences?,
        preferences: UserPreferences?,
        tabs: TabReading?,
    ): PrintSource {
        // The library lists each song as the reader's instrument reads it (`Song.readBy`), so for another its text is read again.
        val otherInstrument = preferences?.instrument?.takeIf { it != readerPreferences?.instrument }
        val songs = songsByFileName()
        val transpositions = awaitTranspositions()
        val spelling = preferences?.chordSpelling ?: UserPreferences.ChordSpelling.Default
        // Collected whether or not the export asks for the diagrams and their degrees, so that ticking them lays the pages out
        // again rather than reading the songs again.
        val chordTuning = preferences?.chordTuning()
        val storedChordShapes = chordTuning?.let { preferences.storedChordShapes(it) }.orEmpty()
        // Read whether or not the export asks for them, as the chords are, and only with the feature on, which is also where
        // the export offers them.
        val suggestsScales = FeatureSwitches.of(preferences).areScalesEnabled
        val printSongs = source.songs.map { printSong ->
            // Each is milliseconds of work, on the web's only thread.
            yield()
            val listed = songs.songOf(printSong.fileName, dialog)
            val songForPlayer = if (otherInstrument != null && listed != null) {
                printSong.text?.let { writtenSongOf(fileName = printSong.fileName, text = it, selectors = otherInstrument.selectors).applyTo(listed) }
            } else {
                null
            }
            val song = songForPlayer ?: listed
            val playback = playbackOf(printSong.fileName, dialog.playedSetlistFileName, transpositions, preferences, songForPlayer)
            // The pages name the chords as the screen does, what sounds or the shapes above the capo ([shapeNames]); the diagrams
            // are the shapes played above the capo, none on the keyboard, which prints the capo where the screen shows it.
            val transposition = playback.soundingTransposition
            val shapeCapo = playback.shapeCapoFor(preferences)
            val tabCapo = playback.tabCapoFor(preferences)
            // A file that names no key is named by the one its chords are in, as on the screen; that key is already in the
            // reader's notation, so it is set after the notation rather than before.
            val inferred = if (song != null && song.key.isNullOrBlank()) printSong.text?.let { songRenderer.inferredKeyOfText(it) } else null
            val shapeNames = song?.let { songRenderer.shapeNamesOf(song = it, playback = playback, preferences = preferences, spelling = spelling, inferredKey = inferred) }
            val inferredKey = if (song != null && inferred != null) songRenderer.renderKey(song = song, transposition = transposition, spelling = spelling, inferredKey = inferred) else null
            // A numbering counts the chords of a song naming no key from that key, in the frame of the printed chords.
            val inferredChordsKey = inferred?.let { songRenderer.movedKey(inferredKey = it, transposition = transposition, spelling = spelling) }
            // The scales and the degrees read the file's own capo, which says how its key is meant, as on the screen.
            val reading = printSong.text?.let { songRenderer.songReadingOf(it, transposition, tabCapo, spelling, tabs, shapeNames, inferredChordsKey) }
            // Tempo and capo are printed as the screen shows them, as the key is: the setlist's, else the reader's own,
            // else the file's.
            val tempo = playback.tempo.takeUnless { it.isDefault }?.bpm
            val capo = playback.capo.takeUnless { it.isDefault }?.fret
            // One walk answers the scales, the keys the chords are grouped by, and the degrees, as on the screen.
            val analysis = if (reading != null && (suggestsScales || chordTuning != null)) printScaleAnalysisOf(reading.transposed, sectionLabels) else null
            fun scaleGroupsBy(labels: DefaultSectionLabels) = if (reading != null && suggestsScales) {
                printScaleGroupsOf(reading.transposed, labels, spelling.notation.toChordNotation(), analysis?.withSectionsNumbered(labels), inferredChordsKey,
                    namedSong = reading.named, nameCapo = reading.nameCapo, namedInferredKey = reading.namedInferredKey)
            } else {
                emptyList()
            }
            printSong.copy(
                // Read again with the chords it moves, as sync may have changed it since [read].
                transposition = playback.transposition,
                song = reading?.let { songRenderer.shownSongOf(it, spelling, tempo, capo, inferredKey).withCapo(null, isShown = playback.isCapoShownFor(preferences)) },
                chords = if (reading != null && chordTuning != null) {
                    printChordsOf(
                        song = reading.transposed,
                        notation = spelling.notation.toChordNotation(),
                        tuning = chordTuning,
                        storedShapes = storedChordShapes,
                        showsDegrees = true,
                        analysis = analysis,
                        capo = shapeCapo,
                        inferredKey = inferredChordsKey,
                        namedSong = reading.named,
                        nameCapo = reading.nameCapo,
                        namedInferredKey = reading.namedInferredKey,
                    )
                } else {
                    emptyList()
                },
                scaleGroups = scaleGroupsBy(sectionLabels),
                numberedScaleGroups = scaleGroupsBy(sectionLabels.copy(shouldNumberSections = true)),
                shapesKey = shapeNames?.shapesKey,
                // A capo printed over chords that have no shape names is one they are named as they sound over.
                areChordsSounding = shapeNames == null,
                notationChords = NotationChordSpelling(
                    semitones = (reading?.named?.metadata?.transpose ?: 0) + transposition,
                    preferFlats = spelling.accidentals.toPreferFlats(),
                    notation = spelling.notation.toChordNotation(),
                    nameCapo = shapeNames?.capo ?: 0,
                    tablature = tabs?.abcTablature(capo = tabCapo),
                ),
            )
        }
        return source.copy(songs = printSongs, instrument = preferences?.instrument, isAnalysed = true)
    }

    private fun songsByFileName() = screenData.value.data?.run { unfilteredSongs + followedSongs }.orEmpty().associateBy { it.fileName }

    private fun Map<String, Song>.songOf(fileName: String, dialog: DialogType.Export) =
        this[fileName] ?: dialog.songs.firstOrNull { it.fileName == fileName } ?: dialog.song

    /**
     * The setlist the exported songs are played in. They are read the way the viewer reads them, so that the page is in
     * the key the screen shows: wrapped, and for a song a setlist names more than once, the one amount the viewer settles
     * on rather than whichever entry comes first.
     */
    private val DialogType.Export.playedSetlistFileName get() = setlist?.fileName ?: songSetlistFileName

    private fun playbackOf(
        songFileName: String,
        setlistFileName: String?,
        transpositions: Transpositions,
        preferences: UserPreferences?,
        reading: Song? = null,
    ) = SongPlayback(
        transposition = transpositions[songFileName, setlistFileName],
        capo = effectiveCapoOf(songFileName, setlistFileName, reading),
        tempo = effectiveTempoOf(songFileName, setlistFileName, reading),
        capoKeepsKey = preferences?.capoKeepsKey == true,
    )
}
