/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.preferences.SetlistSortingMode
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.data.model.preferences.SortingMode
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.tuner.api.Tuner
import com.pandulapeter.campfire.tuner.api.model.TunerReading
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.koin.mp.KoinPlatform
import kotlin.math.pow
import kotlin.math.abs
import java.io.File

/** Every screen the listing's images ([listing]) and the [banners] show. */
internal val shots = listOf(
    // A song as it is played: the public domain House of the Rising Sun, its play buttons and folding section names over
    // the lyrics, its scales, diagrams, and tempo in the dock. The picking pattern, a whole phone screen of tablature, is
    // folded everywhere, and a phone reads the song as one column with its intro folded too, so that two verses show.
    Shot(
        id = "song",
        uiMode = UserPreferences.UiMode.DARK,
        preferences = { device ->
            buildMap {
                put("fontScale", JsonPrimitive(device.songFontScale))
                if (device.isPhone) put("songLayout", JsonPrimitive(SongLayout.CONTINUOUS.id))
                put(
                    "foldedSections",
                    buildJsonObject {
                        putJsonArray(HOUSE_OF_THE_RISING_SUN) {
                            add("Picking pattern#1")
                            if (device.isPhone) add("Intro#1")
                        }
                    },
                )
            }
        },
        drive = { openSong(HOUSE_OF_THE_RISING_SUN) },
    ),
    // The Backing screen playing a style over its chart of chords, the third beat lit: a bar of eighths where the screen
    // is narrow, a bar of sixteenths where there is room for one.
    Shot(
        id = "backing",
        uiMode = UserPreferences.UiMode.DARK,
        files = { device -> mapOf("preferences/backing-draft.cho" to if (device.isUpright) BACKING_EIGHTHS else BACKING_SIXTEENTHS) },
        drive = {
            viewModel.selectTopLevelDestination(CampfireDestination.Backing)
            settle()
            tap(string("metronome_start"))
            // The play button waits for the engine's first beat before it turns into a stop button.
            (KoinPlatform.getKoin().get<Metronome>() as SilentMetronome).beat(beatIndex = 0, accompanimentBar = 0)
            settle()
        },
        beat = 2,
    ),
    // The setlists, latest day first: the Frey-Tully Nuptials in two days, open, and Friday Night by the Lake tomorrow,
    // each counting down under its header next to its running time, and the rest of the gigs below.
    Shot(
        id = "setlists",
        uiMode = UserPreferences.UiMode.LIGHT,
        preferences = { mapOf("setlistSortingMode" to JsonPrimitive(SetlistSortingMode.BY_DATE.id)) },
        drive = { viewModel.selectTopLevelDestination(CampfireDestination.Setlists) },
    ),
    // The chord diagrams: the Chords tab on a ukulele in its standard tuning, so that the listing shows the app drawing
    // more than the guitar the other shots play, with the chords of C in the shapes the songs would draw them with.
    Shot(
        id = "chords",
        uiMode = UserPreferences.UiMode.LIGHT,
        preferences = { mapOf("instrument" to JsonPrimitive(UserPreferences.Instrument.UKULELE.id)) },
        drive = { viewModel.selectTopLevelDestination(CampfireDestination.Chords) },
    ),
    // The scales: the Scales tab on a guitar in its standard tuning, in the key of A, with the sheet of A minor
    // pentatonic open over it, its shapes along the neck and the chords it stacks into.
    Shot(
        id = "scales",
        uiMode = UserPreferences.UiMode.LIGHT,
        preferences = { mapOf("instrument" to JsonPrimitive(UserPreferences.Instrument.GUITAR.id)) },
        prepare = { viewModel.chordTools.scales.keyIndex = KEY_A },
        drive = {
            viewModel.selectTopLevelDestination(CampfireDestination.Scales)
            settle()
            viewModel.dialogHost.showDialog(DialogType.Scale(scaleId = "minor_pentatonic", rootName = "A"))
        },
    ),
    // The editor's Visual pane on House of the Rising Sun, from its first verse, a chord of the verse's third line held by
    // a finger on its way to the next syllable.
    Shot(
        id = "editor",
        uiMode = UserPreferences.UiMode.DARK,
        preferences = { mapOf("fontScale" to JsonPrimitive(1f)) },
        drive = {
            val lines = librarySong(HOUSE_OF_THE_RISING_SUN).readLines()
            viewModel.editorSession.openEditor(HOUSE_OF_THE_RISING_SUN, startLine = lines.indexOfFirst { "There [Am]is" in it })
            settle()
            holdChord()
        },
    ),
    // The metronome playing 4/4, its first beat lit.
    Shot(
        id = "metronome",
        uiMode = UserPreferences.UiMode.DARK,
        preferences = { mapOf("metronomeSettings" to buildJsonObject { put("bpm", 96) }) },
        drive = {
            viewModel.selectTopLevelDestination(CampfireDestination.Metronome)
            settle()
            tap(string("metronome_start"))
        },
        beat = 0,
    ),
    // The tuner sheet over the song being played, the public domain Home on the Range on a guitar, the A string heard a
    // little flat. The sheet covers most of a phone or a foldable, whose song is moved on until its
    // sheet music shows above it.
    Shot(
        id = "tuner",
        uiMode = UserPreferences.UiMode.DARK,
        preferences = { device ->
            buildMap {
                put("fontScale", JsonPrimitive(1f))
                put("instrument", JsonPrimitive(UserPreferences.Instrument.GUITAR.id))
                put(
                    "tunerSettings",
                    buildJsonObject {
                        put("referencePitch", 440)
                        put("hasTurnedOnMicrophone", true)
                    },
                )
                if (device.isCoveredBySheet) put("songLayout", JsonPrimitive(SongLayout.CONTINUOUS.id))
            }
        },
        drive = {
            openSong(HOME_ON_THE_RANGE)
            if (device.isCoveredBySheet) scrollTo(string("song_details_section_abc"), SHEET_MUSIC_Y)
            viewModel.dialogHost.showDialog(DialogType.Tuner)
            settle()
            (KoinPlatform.getKoin().get<Tuner>() as ScriptedTuner).hear(reading(note = 45, cents = -4f))
            settle()
        },
    ),
    // The review of an import of sixteen of the library's own songs, taken out of it so that they are new, scrolled past
    // its heading to their list.
    Shot(
        id = "import",
        uiMode = UserPreferences.UiMode.LIGHT,
        files = { IMPORTED_SONGS.associate { "library/songs/$it" to null } },
        drive = {
            viewModel.importController.importFiles(IMPORTED_SONGS.map { ImportedFile(name = it, bytes = librarySong(it).readBytes()) })
            settle(IMPORT_READ_MILLIS)
            scrollUp(IMPORT_SCROLL)
        },
    ),
    // Amazing Grace exported as a PDF, from the library's own song menu: an upright A4 page of two columns with every
    // option ticked, so the preview shows the chord diagrams, the key, the tempo, the comments, and the details. A phone's
    // screen is moved on past the formats until the page shows whole.
    Shot(
        id = "export",
        uiMode = UserPreferences.UiMode.LIGHT,
        preferences = { mapOf("printSettings" to printSettings(isLandscape = false)) },
        drive = {
            viewModel.dialogHost.showDialog(DialogType.Export(song = song(AMAZING_GRACE)))
            settle()
            if (device.isPhone) scrollTo(CHORDPRO, EXPORT_FORMAT_Y)
        },
    ),
    // The library: the songs in English only, sorted by artist, from the top of the list.
    Shot(
        id = "songs",
        uiMode = UserPreferences.UiMode.LIGHT,
        preferences = { mapOf("sortingMode" to JsonPrimitive(SortingMode.BY_ARTIST.id)) },
        prepare = {
            val unfiltered = awaitSongGroups { it.groups.isNotEmpty() }.filterKey
            viewModel.songListState.toggleLanguageFilter("en")
            awaitSongGroups { it.filterKey != unfiltered }
        },
    ),
    // A second song for a laptop standing in front of the library: Amazing Grace, its sheet music beside its verses.
    Shot(
        id = "amazing-grace",
        uiMode = UserPreferences.UiMode.LIGHT,
        preferences = { mapOf("fontScale" to JsonPrimitive(1f)) },
        drive = { openSong(AMAZING_GRACE) },
    ),
)

/** The file of the tool's library song called [fileName], for what the app is to be given from outside it. */
private fun librarySong(fileName: String) = File(checkNotNull(System.getProperty("campfire.screenshots.library")), "library/songs/$fileName")

/** Holds a chord of the editor's Visual pane with a finger and moves it along its line, without letting go. */
private suspend fun ShotScope.holdChord() {
    val line = checkNotNull(topLeftOf(HELD_CHORD_LINE)) { "The editor does not show the line of the held chord." }
    val from = line + Offset(HELD_CHORD_X, HELD_CHORD_Y) * device.density
    touch(PointerEventType.Press, from)
    settle(HOLD_MILLIS)
    repeat(HOLD_FRAMES) { frame ->
        touch(PointerEventType.Move, from + Offset(device.density * HOLD_DISTANCE * (frame + 1) / HOLD_FRAMES, 0f))
        settle(FRAME_MILLIS)
    }
    settle(HOLD_MILLIS)
}

/**
 * The largest text at which House of the Rising Sun fills the first page with no line broken before its last word, found
 * by rendering it at every size; a change to the song, the device, or the layout calls for looking again.
 */
private val Device.songFontScale
    get() = when (this) {
        Device.ANDROID_PHONE, Device.ANDROID_FOLDABLE_FOLDED -> 1f
        Device.ANDROID_SMALL_TABLET, Device.ANDROID_LARGE_TABLET, Device.ANDROID_FOLDABLE_SQUARE, Device.ANDROID_FOLDABLE_LANDSCAPE -> 0.9f
        else -> 1.1f
    }

/** Whether a sheet leaves too little of this device's screen beside it for the song under it to be seen there. */
private val Device.isCoveredBySheet get() = isPhone || this == Device.IPHONE_DUO || this == Device.ANDROID_FOLDABLE_SQUARE

private const val AMAZING_GRACE = "john_newton-amazing_grace.cho"
private const val HOME_ON_THE_RANGE = "traditional_american-home_on_the_range_my_western_home.cho"

/** The format's name, the same in every language, which a phone's export is scrolled by. */
private const val CHORDPRO = "ChordPro"

/** Where a phone's export moves the ChordPro format to, as a fraction of the screen's height: out of the page's way. */
private const val EXPORT_FORMAT_Y = 0.04f

/** Where a phone's tuner shot moves the Sheet music heading to, as a fraction of the screen's height: over the sheet. */
private const val SHEET_MUSIC_Y = 0.17f

/** How long an import is given to read its files, which shows progress the whole while and so never looks settled. */
private const val IMPORT_READ_MILLIS = 4_000L

/** How far the review of an import is scrolled, as a fraction of the screen's height: to the songs' list. */
private const val IMPORT_SCROLL = 0.3f

/** A word of the lyric line whose C is held, and where in the line, in dp from its corner, the chord is drawn. */
private const val HELD_CHORD_LINE = "ruin"
private const val HELD_CHORD_X = 100f
private const val HELD_CHORD_Y = 8f
private const val HOLD_MILLIS = 700L
private const val HOLD_FRAMES = 20

/** How far the held chord is moved, in dp. */
private const val HOLD_DISTANCE = 30f

private val IMPORTED_SONGS = listOf(
    "eagles-hotel_california.cho",
    "bob_dylan-blowin_in_the_wind.cho",
    "johnny_cash-ring_of_fire.cho",
    "the_beatles-let_it_be.cho",
    "adele-someone_like_you.cho",
    "coldplay-viva_la_vida.cho",
    "leonard_cohen-hallelujah.cho",
    "eric_clapton-tears_in_heaven.cho",
    "prince-purple_rain.cho",
    "u2-one.cho",
    "elvis_presley-love_me_tender.cho",
    "van_morrison-brown_eyed_girl.cho",
    "ben_e_king-stand_by_me.cho",
    "extreme-more_than_words.cho",
    "queen-dont_stop_me_now.cho",
    "dire_straits-walk_of_life.cho",
)

private val BACKING_CHART = """
{start_of_grid: Verse}
| G . . . | D . . . | Em . . . | C . . . |
{end_of_grid}

{start_of_grid: Chorus}
| C . . . | D . . . | G . . . | Em . . . |
{end_of_grid}
""".trimStart()

/** The Backing screen's draft in eighths, whose six tracks of one bar fit a phone's width. */
private val BACKING_EIGHTHS = """
{key: G}
{tempo: 96}
{time: 4/4}
{x_campfire_style: Pop}
{x_campfire_start_of_style: label="Pop" time="4/4"}
{x_campfire_track: kick:   x . . x x . . .}
{x_campfire_track: clap:   . . x . . . x .}
{x_campfire_track: hat:    x x x x x x x x}
{x_campfire_track: bass:   R . . R R . 5 .}
{x_campfire_track: guitar: . . x . . x . x}
{x_campfire_track: pad:    ~}
{x_campfire_end_of_style}

""".trimStart() + BACKING_CHART

/** The Backing screen's draft in sixteenths, which fill a wide window. */
private val BACKING_SIXTEENTHS = """
{key: G}
{tempo: 96}
{time: 4/4}
{x_campfire_style: Funk}
{x_campfire_start_of_style: label="Funk" time="4/4"}
{x_campfire_track: kick:   x . . . . . . x . . x . . . . .}
{x_campfire_track: snare:  . . . . X . . . . . . . X . . .}
{x_campfire_track: hat:    x . x . x . x . x . x . x . x .}
{x_campfire_track: bass:   R . . R . . 8 . . . R . . 5 8 .}
{x_campfire_track: guitar: . . x x . . x . . x . x . . x .}
{x_campfire_track: keys:   x . . . . . . x . . . . . . . .}
{x_campfire_end_of_style}

""".trimStart() + BACKING_CHART

/** What the microphone hears of [note] played [cents] off, at the frequency that would be. */
private fun reading(note: Int, cents: Float) = TunerReading(
    note = note,
    cents = cents,
    frequency = (440 * 2.0.pow((note - 69 + cents / 100.0) / 12)).toFloat(),
    isInTune = abs(cents) <= IN_TUNE_CENTS,
)

private const val IN_TUNE_CENTS = 3f

/** Where A is among the Scales tab's keys, from C, in every spelling of the accidentals. */
private const val KEY_A = 9
