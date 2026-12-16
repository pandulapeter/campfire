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
import com.pandulapeter.campfire.data.model.preferences.SetlistSortingMode
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.tuner.api.Tuner
import com.pandulapeter.campfire.tuner.api.model.TunerReading
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.koin.mp.KoinPlatform
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The footage of the promotional video: clips the app is recorded playing at 60 frames a second, and stills. The video is
 * cut to the music the app itself plays for it ([renderPromoSoundtrack]), in 6/8 at an eighth note every
 * [FRAMES_PER_EIGHTH] frames, so what a clip does on a multiple of them is heard on the beat when the clip starts on a bar.
 * The 30-second video's own clips are [shortPromoShots].
 *
 * @property isClip Whether the shot's drive records frames; a still is only the picture the shot ends on.
 */
internal class PromoShot(
    val name: String,
    val device: Device,
    val shot: Shot,
    val isClip: Boolean,
)

internal val promoShots: List<PromoShot> by lazy {
    listOf(
        // House of the Rising Sun with its first verse at hand, its play chip pressed on the first frame: a bar counted in,
        // then the verse lit a chord at a time as the soundtrack plays it.
        PromoShot(
            name = "play",
            device = Device.IPHONE,
            isClip = true,
            shot = Shot(
                id = "play",
                uiMode = UserPreferences.UiMode.DARK,
                preferences = { continuousSong + mapOf("backingCountInBars" to JsonPrimitive(1)) },
                drive = {
                    openSong(HOUSE_OF_THE_RISING_SUN)
                    playVerse()
                    record(frames = 5 * FRAMES_PER_BAR + TAIL_FRAMES) { frame ->
                        hearBeat(frame, loopBar = { bar -> if (bar == 0) null else VERSE_LOOP_BAR + bar - 1 })
                    }
                },
            ),
        ),
        // The Backing screen's step grid, a style built a track at a time: its drums alone, then the bass, the guitar, and
        // the organ unmuted on the next three bar lines, where the soundtrack brings each of them in.
        PromoShot(
            name = "groovebox",
            device = Device.IPHONE,
            isClip = true,
            shot = Shot(
                id = "groovebox",
                uiMode = UserPreferences.UiMode.DARK,
                files = { mapOf("preferences/backing-draft.cho" to GROOVEBOX_DRAFT) },
                drive = {
                    viewModel.selectTopLevelDestination(CampfireDestination.Backing)
                    settle()
                    val player = viewModel.metronomeController.backingPlayer
                    fun mute(track: Int, isMuted: Boolean) = player.updateTrackMix { with(GROOVEBOX_STYLE) { withTrack(track) { copy(isMuted = isMuted) } } }
                    GROOVEBOX_ENTRANCES.forEach { (_, track) -> mute(track, isMuted = true) }
                    tap(string("metronome_start"))
                    awaitBacking()
                    metronome.beat(beatIndex = 0, accompanimentBar = 0)
                    settle()
                    record(frames = 6 * FRAMES_PER_BAR + TAIL_FRAMES) { frame ->
                        GROOVEBOX_ENTRANCES.forEach { (bar, track) -> if (frame == bar * FRAMES_PER_BAR) mute(track, isMuted = false) }
                        hearBeat(frame, loopBar = { it })
                    }
                },
            ),
        ),
        // A chord sheet as a web page prints it, chords over the lyrics, landing on the Songs screen: the editor opens on it
        // as a song, its title and artist read from the subject a browser's share carries, and a chord is held and moved to
        // the next word.
        PromoShot(
            name = "import",
            device = Device.IPHONE,
            isClip = true,
            shot = Shot(
                id = "import",
                uiMode = UserPreferences.UiMode.DARK,
                preferences = { mapOf("sortingMode" to JsonPrimitive(UserPreferences.SortingMode.BY_ARTIST.id)) },
                prepare = { englishOnly() },
                drive = {
                    var chord = Offset.Zero
                    record(frames = 3 * FRAMES_PER_BAR + TAIL_FRAMES) { frame ->
                        if (frame == PASTE_FRAME) viewModel.pastedSongController.newSongFromText(PASTED_SHEET, PASTED_SUBJECT)
                        val moved = ((frame - CHORD_MOVE_FRAME) / CHORD_MOVE_FRAMES.toFloat()).coerceIn(0f, 1f)
                        val finger = chord + Offset(device.density * CHORD_DISTANCE * moved * moved * (3 - 2 * moved), 0f)
                        when (frame) {
                            CHORD_HOLD_FRAME -> {
                                val line = checkNotNull(topLeftOf("Traveling through")) { "The editor does not show the line of the moved chord." }
                                chord = line + Offset(CHORD_X, CHORD_Y) * device.density
                                touch(PointerEventType.Press, chord)
                            }
                            in CHORD_HOLD_FRAME + 1..CHORD_MOVE_FRAME + CHORD_MOVE_FRAMES + 8 -> if (frame >= CHORD_MOVE_FRAME) touch(PointerEventType.Move, finger)
                            CHORD_MOVE_FRAME + CHORD_MOVE_FRAMES + 9 -> touch(PointerEventType.Release, finger)
                        }
                    }
                },
            ),
        ),
        // The same verse transposed while its backing plays, a semitone up on each of the three bar lines after the first, as
        // the soundtrack modulates: the chords, the diagrams, and the band move together.
        PromoShot(
            name = "transpose",
            device = Device.IPHONE,
            isClip = true,
            shot = Shot(
                id = "transpose",
                uiMode = UserPreferences.UiMode.DARK,
                preferences = { continuousSong + mapOf("backingCountInBars" to JsonPrimitive(0)) },
                drive = {
                    viewModel.preferencesController.setAccidentals(UserPreferences.Accidentals.SHARPS)
                    openSong(HOUSE_OF_THE_RISING_SUN)
                    playVerse()
                    metronome.beat(beatIndex = 0, accompanimentBar = VERSE_LOOP_BAR)
                    settle()
                    val keyChip = checkNotNull(centersOf(KEY_CHIP).firstOrNull()) { "The song shows no key." }
                    touch(PointerEventType.Press, keyChip)
                    settle(FRAME_MILLIS * 4)
                    touch(PointerEventType.Release, keyChip)
                    settle()
                    val up = checkNotNull(centerOf(string("song_details_transpose_up"))) { "The song has no transposition stepper." }
                    record(frames = 4 * FRAMES_PER_BAR + TAIL_FRAMES) { frame ->
                        // A tap lands on its release, so the press comes a few frames before the bar line.
                        (1..3).map { it * FRAMES_PER_BAR }.forEach { line ->
                            if (frame == line - 4) touch(PointerEventType.Press, up)
                            if (frame == line) touch(PointerEventType.Release, up)
                        }
                        // The soundtrack stays on the verse's first chord as it changes key, so that is the chord kept lit.
                        hearBeat(frame, loopBar = { VERSE_LOOP_BAR })
                    }
                },
            ),
        ),
        // The Chords tab, its diagrams redrawn for another instrument on every bar line, the one the soundtrack then plays.
        PromoShot(
            name = "chords",
            device = Device.IPHONE,
            isClip = true,
            shot = Shot(
                id = "chords",
                uiMode = UserPreferences.UiMode.DARK,
                preferences = { mapOf("instrument" to JsonPrimitive(CHORD_INSTRUMENTS.first().id)) },
                drive = {
                    viewModel.selectTopLevelDestination(CampfireDestination.Chords)
                    settle()
                    record(frames = CHORD_INSTRUMENTS.size * FRAMES_PER_BAR + TAIL_FRAMES) { frame ->
                        if (frame % FRAMES_PER_BAR == 0) CHORD_INSTRUMENTS.getOrNull(frame / FRAMES_PER_BAR)?.let(viewModel.preferencesController::setInstrument)
                    }
                },
            ),
        ),
        // The Tuner tab on a guitar: the G string plucked flat and brought into tune over the soundtrack's four plucks.
        PromoShot(
            name = "tuner",
            device = Device.IPHONE,
            isClip = true,
            shot = Shot(
                id = "tuner",
                uiMode = UserPreferences.UiMode.DARK,
                preferences = {
                    mapOf(
                        "instrument" to JsonPrimitive(UserPreferences.Instrument.GUITAR.id),
                        "tunerSettings" to buildJsonObject {
                            put("referencePitch", 440)
                            put("hasTurnedOnMicrophone", true)
                        },
                    )
                },
                drive = {
                    viewModel.selectTopLevelDestination(CampfireDestination.Tuner)
                    settle()
                    val tuner = KoinPlatform.getKoin().get<Tuner>() as ScriptedTuner
                    record(frames = 2 * FRAMES_PER_BAR + TAIL_FRAMES) { frame ->
                        // Two readings a frame would be twice the platforms' rate; one every other frame is close to it.
                        if (frame % 2 == 0) tuner.hear(reading(note = G_STRING, cents = tunedCents(frame)))
                    }
                },
            ),
        ),
        // The Metronome tab in the soundtrack's own meter and tempo, its beats lit on the soundtrack's clicks.
        PromoShot(
            name = "metronome",
            device = Device.IPHONE,
            isClip = true,
            shot = Shot(
                id = "metronome",
                uiMode = UserPreferences.UiMode.DARK,
                preferences = {
                    mapOf(
                        "metronomeSettings" to buildJsonObject {
                            put("bpm", VIDEO_BPM)
                            put("timeSignature", "6/8")
                        },
                    )
                },
                drive = {
                    viewModel.selectTopLevelDestination(CampfireDestination.Metronome)
                    settle()
                    viewModel.metronomeController.toggleMetronome()
                    settle()
                    record(frames = 2 * FRAMES_PER_BAR + TAIL_FRAMES) { frame ->
                        if (frame % FRAMES_PER_EIGHTH == 0) metronome.beat(frame / FRAMES_PER_EIGHTH % EIGHTHS_PER_BAR)
                    }
                },
            ),
        ),
        // Friday Night by the Lake in its reorder mode, Ring of Fire lifted by its grip on the first bar's middle and dragged
        // from fifth to second place, dropped on the next bar line.
        PromoShot(
            name = "setlist-reorder",
            device = Device.IPHONE,
            isClip = true,
            shot = Shot(
                id = "setlist-reorder",
                uiMode = UserPreferences.UiMode.DARK,
                preferences = { mapOf("setlistSortingMode" to JsonPrimitive(SetlistSortingMode.BY_DATE.id)) },
                drive = {
                    viewModel.selectTopLevelDestination(CampfireDestination.Setlists)
                    settle()
                    viewModel.setlistsController.reorderingSetlistFileName = FRIDAY_NIGHT_BY_THE_LAKE
                    settle(3_000)
                    val handles = centersOf(string("setlists_reorder"))
                    check(handles.size > 4) { "The setlist shows ${handles.size} rows to reorder." }
                    val from = handles[4]
                    val to = handles[1]
                    record(frames = 2 * FRAMES_PER_BAR + TAIL_FRAMES) { frame ->
                        val progress = ((frame - REORDER_START_FRAME) / (REORDER_END_FRAME - REORDER_START_FRAME).toFloat()).coerceIn(0f, 1f)
                        val eased = progress * progress * (3 - 2 * progress)
                        val position = Offset(from.x, from.y + (to.y - from.y) * eased)
                        when {
                            frame == REORDER_PRESS_FRAME -> touch(PointerEventType.Press, from)
                            frame in REORDER_PRESS_FRAME + 1..REORDER_END_FRAME + 8 -> touch(PointerEventType.Move, position)
                            frame == REORDER_END_FRAME + 9 -> touch(PointerEventType.Release, position)
                        }
                    }
                },
            ),
        ),
        // Home on the Range's PDF, its two pages swiped through by a finger on the preview.
        PromoShot(
            name = "export",
            device = Device.IPHONE,
            isClip = true,
            shot = Shot(
                id = "export",
                uiMode = UserPreferences.UiMode.DARK,
                preferences = { mapOf("printSettings" to printSettings(isLandscape = false)) },
                drive = {
                    viewModel.dialogHost.showDialog(DialogType.Export(song = song(HOME_ON_THE_RANGE)))
                    settle(3_000)
                    val y = device.heightPx * EXPORT_PAGE_Y
                    record(frames = 2 * FRAMES_PER_BAR + TAIL_FRAMES) { frame ->
                        PAGE_SWIPES.forEach { (start, isForward) ->
                            val progress = (frame - start) / PAGE_SWIPE_FRAMES.toFloat()
                            val from = if (isForward) 0.8f else 0.2f
                            val to = if (isForward) 0.2f else 0.8f
                            val position = Offset(device.widthPx * (from + (to - from) * progress.coerceIn(0f, 1f)), y)
                            when (frame - start) {
                                0 -> touch(PointerEventType.Press, position)
                                in 1..PAGE_SWIPE_FRAMES -> touch(PointerEventType.Move, position)
                                PAGE_SWIPE_FRAMES + 1 -> touch(PointerEventType.Release, position)
                            }
                        }
                    }
                },
            ),
        ),
        // A song on the iPad held upright, in the light theme the laptop beside it turns to.
        PromoShot(
            name = "ipad-portrait-song-light",
            device = Device.IPAD_PORTRAIT,
            isClip = false,
            shot = Shot(
                id = "ipad-portrait-song-light",
                uiMode = UserPreferences.UiMode.LIGHT,
                preferences = { mapOf("fontScale" to JsonPrimitive(0.9f)) },
                drive = { openSong("jonathan_coulton-still_alive.cho") },
            ),
        ),
        // A song on the laptop in both themes, for the video to turn one into the other.
        laptopSong(UserPreferences.UiMode.DARK),
        laptopSong(UserPreferences.UiMode.LIGHT),
        PromoShot(
            name = "android-songs-light",
            device = Device.ANDROID_PHONE,
            isClip = false,
            shot = Shot(
                id = "android-songs-light",
                uiMode = UserPreferences.UiMode.LIGHT,
                preferences = { mapOf("sortingMode" to JsonPrimitive(UserPreferences.SortingMode.BY_ARTIST.id)) },
                prepare = {
                    englishOnly()
                    scrollSongsTo(artist = "Queen")
                },
            ),
        ),
    ) + shortPromoShots
}

/** A song in one column scrolling by itself, its text large enough to be read on a phone in a video. */
internal val continuousSong = mapOf("fontScale" to JsonPrimitive(1.1f), "songLayout" to JsonPrimitive(SongLayout.CONTINUOUS.id))

internal val metronome get() = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome

/** Waits until the backing just started is on the engine, which arranges it off the main thread. */
internal suspend fun ShotScope.awaitBacking() {
    withTimeoutOrNull(BACKING_TIMEOUT_MILLIS) {
        while (!viewModel.metronomeController.backingPlayer.isOnEngine) settle(FRAME_MILLIS)
    } ?: error("The backing never started.")
}

/** Brings the song's first verse up and presses its play chip, returning once its backing is on the engine. */
private suspend fun ShotScope.playVerse() {
    scrollTo("Verse 1", VERSE_Y)
    val play = playChipOf("Verse 1")
    touch(PointerEventType.Press, play)
    settle(FRAME_MILLIS * 3)
    touch(PointerEventType.Release, play)
    awaitBacking()
}

/** The play chip on the line of the section headed [section]. */
internal fun ShotScope.playChipOf(section: String): Offset {
    val heading = checkNotNull(centerOf(section)) { "The song shows no $section." }
    return checkNotNull(centersOf(string("song_details_backing_play")).minByOrNull { abs(it.y - heading.y) }) { "No section of the song can be played." }
}

/** Reports the eighth note that falls on a clip's [frame] as heard, if one does, in the loop's bar [loopBar] gives for the clip's. */
private fun hearBeat(frame: Int, loopBar: (Int) -> Int?) {
    if (frame % FRAMES_PER_EIGHTH == 0) metronome.beat(beatIndex = frame / FRAMES_PER_EIGHTH % EIGHTHS_PER_BAR, accompanimentBar = loopBar(frame / FRAMES_PER_BAR))
}

/**
 * How far off the string is heard [frame]s into the tuner's clip: at the pitch of the soundtrack's last pluck
 * (`PromoSoundtrack.kt`), the needle gliding there from the one before, with the tremble of a real string.
 */
private fun tunedCents(frame: Int): Float {
    val pluck = frame / (FRAMES_PER_BAR / 2)
    val to = STRING_CENTS[pluck.coerceAtMost(STRING_CENTS.lastIndex)]
    val from = STRING_CENTS[(pluck - 1).coerceIn(0, STRING_CENTS.lastIndex)]
    val glide = (frame % (FRAMES_PER_BAR / 2) / 14f).coerceAtMost(1f).takeIf { pluck <= STRING_CENTS.lastIndex } ?: 1f
    val tremble = 0.7f * sin(frame * 1.7f) + 0.4f * sin(frame * 0.63f)
    return ((from + (to - from) * glide + tremble) * 10).roundToInt() / 10f
}

private fun laptopSong(uiMode: UserPreferences.UiMode) = PromoShot(
    name = "laptop-song-${uiMode.id}",
    device = Device.LAPTOP,
    isClip = false,
    shot = Shot(
        id = "laptop-song-${uiMode.id}",
        uiMode = uiMode,
        preferences = { mapOf("fontScale" to JsonPrimitive(1.05f)) },
        drive = { openSong("the_rembrandts-ill_be_there_for_you.cho") },
    ),
)

private suspend fun PrepareScope.englishOnly() {
    val unfiltered = awaitSongGroups { it.groups.isNotEmpty() }.filterKey
    viewModel.songListState.toggleLanguageFilter("en")
    awaitSongGroups { it.filterKey != unfiltered }
}

/** What the microphone hears of [note] played [cents] off, at the frequency that would be. */
internal fun reading(note: Int, cents: Float) = TunerReading(
    note = note,
    cents = cents,
    frequency = (440 * 2.0.pow((note - 69 + cents / 100.0) / 12)).toFloat(),
    isInTune = abs(cents) <= IN_TUNE_CENTS,
)

/** The soundtrack's eighth notes a minute, and what that is in the video's frames. */
private const val VIDEO_BPM = 240
private const val FRAMES_PER_EIGHTH = 15
private const val EIGHTHS_PER_BAR = 6
internal const val FRAMES_PER_BAR = FRAMES_PER_EIGHTH * EIGHTHS_PER_BAR

/** How far every clip runs on past its scene, under the next one coming in. */
internal const val TAIL_FRAMES = 20
private const val BACKING_TIMEOUT_MILLIS = 20_000L
private const val IN_TUNE_CENTS = 3f

/** Where the verse's heading is dragged to, down the screen, and the first bar the song's loop plays of it, after the picking pattern's five and the intro's eight. */
private const val VERSE_Y = 0.22f
private const val VERSE_LOOP_BAR = 13

/** How the app bar's key chip starts for a screen reader; the resource takes the key, so its text is not among the plain ones. */
internal const val KEY_CHIP = "Key: "

/** The bar of the groovebox's clip each of the muted tracks comes in on, by its place in [GROOVEBOX_DRAFT]'s style. */
private val GROOVEBOX_ENTRANCES = listOf(1 to 3, 2 to 4, 3 to 5)
private const val GROOVEBOX_STYLE = "Campfire"
private val GROOVEBOX_DRAFT = """
{key: Am}
{tempo: $VIDEO_BPM}
{time: 6/8}
{x_campfire_style: $GROOVEBOX_STYLE}
{x_campfire_start_of_style: label="$GROOVEBOX_STYLE" time="6/8"}
{x_campfire_track: kick:   x . . . . x}
{x_campfire_track: snare:  . . . X . .}
{x_campfire_track: hat:    x x x x x x}
{x_campfire_track: bass:   R - R 5 - 3}
{x_campfire_track: guitar: R 3 5 8 5 3}
{x_campfire_track: organ:  ~}
{x_campfire_end_of_style}

{start_of_grid: Verse}
| Am | C | E7 | E7 |
| Am | C | D  | F  |
{end_of_grid}
""".trimStart()

private val CHORD_INSTRUMENTS = listOf(
    UserPreferences.Instrument.UKULELE,
    UserPreferences.Instrument.MANDOLIN,
    UserPreferences.Instrument.BANJO,
    UserPreferences.Instrument.KEYBOARD,
)

/** The tuner's string and how far off each of the soundtrack's four plucks of it is, in cents. */
private const val G_STRING = 55
private val STRING_CENTS = listOf(-35.8f, -23.8f, -11.8f, 0f)

/** Where A is among the Scales tab's keys, from C, in every spelling of the accidentals. */
internal const val KEY_A = 9

/** Where the PDF preview's page is, down the phone's screen, for a finger to swipe it. */
private const val EXPORT_PAGE_Y = 0.7f

/** The export's swipes, each a finger moved across the page from its frame: whether each goes to the next page. */
private val PAGE_SWIPES = listOf(38 to true, 110 to false)
private const val PAGE_SWIPE_FRAMES = 10

/** The grip is pressed just before the first bar's middle, and the row released on the next bar line. */
private const val REORDER_PRESS_FRAME = 36
private const val REORDER_START_FRAME = 45
private const val REORDER_END_FRAME = 81

/** The import's song, a few frames in so that the Songs screen is seen before the editor takes it over. */
private const val PASTE_FRAME = 10

/** The import's chord, held on its second bar line and moved over the half bar after the next: where it is drawn in its line, and how far it goes, in dp. */
private const val CHORD_HOLD_FRAME = 90
private const val CHORD_MOVE_FRAME = 135
private const val CHORD_MOVE_FRAMES = 40
private const val CHORD_X = 226f
private const val CHORD_Y = 8f
private const val CHORD_DISTANCE = 46f

private const val HOME_ON_THE_RANGE = "traditional_american-home_on_the_range_my_western_home.cho"
private const val FRIDAY_NIGHT_BY_THE_LAKE = "friday_night_by_the_lake.setlist.json"
