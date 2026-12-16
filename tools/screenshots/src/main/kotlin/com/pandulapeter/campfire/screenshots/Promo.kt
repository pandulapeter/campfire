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
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import org.koin.mp.KoinPlatform
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The footage of the promotional video: clips the app is recorded playing at 60 frames a second, and stills. The video is
 * cut to the music the app itself plays for it ([renderPromoSoundtrack]), in 4/4 at a bar every [FRAMES_PER_BAR] frames, so
 * what a clip does on a beat's frame is heard on the beat when the clip starts on a bar. What the app shows of that music
 * is read from the same file ([promoSong]), never written again here, so that the backing seen is the one heard.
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
        // The Backing screen on the song's own style and opening chords, its tracks unmuted a bar apart, where the soundtrack
        // brings each of them in: the drums and sleigh bells alone, the bass, the guitar, and the piano and chimes. In orange
        // rather than the default theme, whose purple the grid is so full of that it sinks into the video's blue painting.
        clip(
            name = "groovebox",
            preferences = mapOf("themeColor" to JsonPrimitive(UserPreferences.ThemeColor.ORANGE.id)),
            files = mapOf("preferences/backing-draft.cho" to promoDraft),
            drive = {
                viewModel.selectTopLevelDestination(CampfireDestination.Backing)
                settle()
                val player = viewModel.metronomeController.backingPlayer
                fun mute(track: Int, isMuted: Boolean) = player.updateTrackMix { with(PROMO_STYLE) { withTrack(track) { copy(isMuted = isMuted) } } }
                PROMO_ENTRANCES.forEach { mute(it.track, isMuted = true) }
                tap(string("metronome_start"))
                awaitBacking()
                record(frames = 4 * FRAMES_PER_BAR + TAIL_FRAMES) { frame ->
                    PROMO_ENTRANCES.forEach { if (frame == it.bar * FRAMES_PER_BAR) mute(it.track, isMuted = false) }
                    hearBeat(frame, loopBar = { it })
                }
            },
        ),
        // The song's chorus, its backing already playing, lit a chord at a time.
        clip(
            name = "play",
            preferences = continuousSong,
            drive = {
                playChorus(headingY = 0.2f)
                record(frames = 3 * FRAMES_PER_BAR + TAIL_FRAMES) { frame -> hearBeat(frame, loopBar = { CHORUS_BAR + it }) }
            },
        ),
        // A carol as a web page prints it, chords over the lyrics, landing on the Songs screen: the editor opens on it as a
        // song, its title and artist read from the subject a browser's share carries, and a chord is held and moved. The library's own copy of the carol is left out.
        clip(
            name = "import",
            files = mapOf("library/songs/$DECK_THE_HALLS" to null),
            preferences = mapOf("sortingMode" to JsonPrimitive(UserPreferences.SortingMode.BY_TITLE.id)),
            prepare = {
                val unfiltered = awaitSongGroups { it.groups.isNotEmpty() }.filterKey
                viewModel.songListState.toggleTagFilter(CHRISTMAS_TAG)
                awaitSongGroups { it.filterKey != unfiltered }
            },
            drive = {
                var chord = Offset.Zero
                record(frames = 5 * FRAMES_PER_BAR / 2 + TAIL_FRAMES) { frame ->
                    if (frame == PASTE_FRAME) viewModel.pastedSongController.newSongFromText(PASTED_SHEET, PASTED_SUBJECT)
                    val moved = ((frame - CHORD_MOVE_FRAME) / CHORD_MOVE_FRAMES.toFloat()).coerceIn(0f, 1f)
                    val finger = chord + Offset(device.density * CHORD_DISTANCE * moved * moved * (3 - 2 * moved), 0f)
                    when (frame) {
                        CHORD_HOLD_FRAME -> {
                            val line = checkNotNull(topLeftOf(CHORD_LINE)) { "The editor does not show the line of the moved chord." }
                            chord = line + Offset(CHORD_X, CHORD_Y) * device.density
                            touch(PointerEventType.Press, chord)
                        }
                        in CHORD_HOLD_FRAME + 1..CHORD_MOVE_FRAME + CHORD_MOVE_FRAMES + 8 -> if (frame >= CHORD_MOVE_FRAME) touch(PointerEventType.Move, finger)
                        CHORD_MOVE_FRAME + CHORD_MOVE_FRAMES + 9 -> touch(PointerEventType.Release, finger)
                    }
                }
            },
        ),
        // The chorus's eighth bar on, taken up a semitone on its third beat and another on its fourth, as the soundtrack
        // climbs into the chorus's second half.
        clip(
            name = "transpose",
            preferences = continuousSong,
            drive = {
                viewModel.preferencesController.setAccidentals(UserPreferences.Accidentals.SHARPS)
                playChorus(headingY = 0.14f)
                metronome.beat(beatIndex = 0, accompanimentBar = CLIMB_LOOP_BAR)
                settle()
                val keyChip = checkNotNull(centersOf(KEY_CHIP).firstOrNull()) { "The song shows no key." }
                touch(PointerEventType.Press, keyChip)
                settle(FRAME_MILLIS * 4)
                touch(PointerEventType.Release, keyChip)
                settle()
                val up = checkNotNull(centerOf(string("song_details_transpose_up"))) { "The song has no transposition stepper." }
                record(frames = 2 * FRAMES_PER_BAR + TAIL_FRAMES) { frame ->
                    // A tap lands on its release, so the press comes a few frames before the beat.
                    listOf(frameOfBeat(2), frameOfBeat(3)).forEach { beat ->
                        if (frame == beat - 4) touch(PointerEventType.Press, up)
                        if (frame == beat) touch(PointerEventType.Release, up)
                    }
                    hearBeat(frame, loopBar = { CLIMB_LOOP_BAR + it })
                }
            },
        ),
        // The Chords tab, its diagrams redrawn for another instrument on the third beat.
        clip(
            name = "chords",
            preferences = mapOf("instrument" to JsonPrimitive(UserPreferences.Instrument.UKULELE.id)),
            drive = {
                viewModel.selectTopLevelDestination(CampfireDestination.Chords)
                settle()
                record(frames = FRAMES_PER_BAR + TAIL_FRAMES) { frame ->
                    if (frame == frameOfBeat(2)) viewModel.preferencesController.setInstrument(UserPreferences.Instrument.KEYBOARD)
                }
            },
        ),
        // The Christmas setlist in its reorder mode, the fifth song lifted by its grip and dropped in third place on the
        // third beat.
        clip(
            name = "setlist-reorder",
            preferences = mapOf("setlistSortingMode" to JsonPrimitive(SetlistSortingMode.BY_DATE.id)),
            drive = {
                viewModel.selectTopLevelDestination(CampfireDestination.Setlists)
                settle()
                viewModel.setlistsController.reorderingSetlistFileName = CHRISTMAS_SETLIST
                settle(3_000)
                val handles = centersOf(string("setlists_reorder"))
                check(handles.size > 4) { "The setlist shows ${handles.size} rows to reorder." }
                val from = handles[4]
                val to = handles[2]
                record(frames = FRAMES_PER_BAR + TAIL_FRAMES) { frame ->
                    val progress = ((frame - REORDER_START_FRAME) / (frameOfBeat(2) - REORDER_START_FRAME).toFloat()).coerceIn(0f, 1f)
                    val position = Offset(from.x, from.y + (to.y - from.y) * progress * progress * (3 - 2 * progress))
                    when (frame) {
                        0 -> touch(PointerEventType.Press, from)
                        in 1..frameOfBeat(2) + 4 -> touch(PointerEventType.Move, position)
                        frameOfBeat(2) + 5 -> touch(PointerEventType.Release, position)
                    }
                }
            },
        ),
        // A carol whole on the laptop, its sheet music and its picture with it, in both themes for the video to turn one into
        // the other, the last page of another, which ends with its picture, on the iPad held upright, and the setlist on a phone.
        still(name = "laptop-song-dark", device = Device.LAPTOP, uiMode = UserPreferences.UiMode.DARK, drive = { openSong(DECK_THE_HALLS) }),
        still(name = "laptop-song-light", device = Device.LAPTOP, uiMode = UserPreferences.UiMode.LIGHT, drive = { openSong(DECK_THE_HALLS) }),
        still(
            name = "ipad-portrait-song-light",
            device = Device.IPAD_PORTRAIT,
            uiMode = UserPreferences.UiMode.LIGHT,
            drive = {
                openSong(O_HOLY_NIGHT)
                tap(string("song_details_next_page"))
            },
        ),
        still(
            name = "android-setlist-light",
            device = Device.ANDROID_PHONE,
            uiMode = UserPreferences.UiMode.LIGHT,
            preferences = mapOf("setlistSortingMode" to JsonPrimitive(SetlistSortingMode.BY_DATE.id)),
            drive = { viewModel.selectTopLevelDestination(CampfireDestination.Setlists) },
        ),
    )
}

private fun clip(
    name: String,
    preferences: Map<String, JsonElement> = emptyMap(),
    files: Map<String, String?> = emptyMap(),
    prepare: suspend PrepareScope.() -> Unit = {},
    drive: suspend ShotScope.() -> Unit,
) = PromoShot(name = name, device = Device.IPHONE, shot = promoShot(name, UserPreferences.UiMode.DARK, preferences, files, prepare, drive), isClip = true)

private fun still(
    name: String,
    device: Device,
    uiMode: UserPreferences.UiMode,
    preferences: Map<String, JsonElement> = emptyMap(),
    drive: suspend ShotScope.() -> Unit,
) = PromoShot(name = name, device = device, shot = promoShot(name, uiMode, preferences, emptyMap(), {}, drive), isClip = false)

/** A shot in the app's default theme, with its songs and setlist ([promoLibrary]) among the library's own. */
private fun promoShot(
    name: String,
    uiMode: UserPreferences.UiMode,
    preferences: Map<String, JsonElement>,
    files: Map<String, String?>,
    prepare: suspend PrepareScope.() -> Unit,
    drive: suspend ShotScope.() -> Unit,
) = Shot(
    id = name,
    uiMode = uiMode,
    preferences = { mapOf("themeColor" to JsonPrimitive(UserPreferences.ThemeColor.CAMPFIRE.id), "backingCountInBars" to JsonPrimitive(0)) + preferences },
    overlay = promoLibrary,
    files = { promoLibraryChanges + files },
    prepare = prepare,
    drive = drive,
    day = PUBLISHED_DAY,
)

/** A song in one column scrolling by itself, its text large enough to be read on a phone in a video. */
private val continuousSong = mapOf("fontScale" to JsonPrimitive(1.1f), "songLayout" to JsonPrimitive(SongLayout.CONTINUOUS.id))

private val metronome get() = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome

/** Waits until the backing just started is on the engine, which arranges it off the main thread, and its first beat, its [bar]th bar's, is seen. */
private suspend fun ShotScope.awaitBacking(bar: Int = 0) {
    withTimeoutOrNull(BACKING_TIMEOUT_MILLIS) {
        while (!viewModel.metronomeController.backingPlayer.isOnEngine) settle(FRAME_MILLIS)
    } ?: error("The backing never started.")
    metronome.beat(beatIndex = 0, accompanimentBar = bar)
    settle()
}

/**
 * Opens the video's song and presses its first chorus's play chip, which is then heard from its first bar, and scrolls the
 * chorus's heading to [headingY] of the screen's height, so that what is sung is read near the top rather than in the middle.
 */
private suspend fun ShotScope.playChorus(headingY: Float) {
    openSong(PROMO_SONG)
    val heading = checkNotNull(centerOf("Chorus")) { "The song shows no chorus." }
    val play = checkNotNull(centersOf(string("song_details_backing_play")).minByOrNull { abs(it.y - heading.y) }) { "No section of the song can be played." }
    touch(PointerEventType.Press, play)
    settle(FRAME_MILLIS * 3)
    touch(PointerEventType.Release, play)
    awaitBacking(bar = CHORUS_BAR)
    scrollTo("Chorus", y = headingY)
}

/** Reports the beat that falls on a clip's [frame] as heard, if one does, in the loop's bar [loopBar] gives for the clip's. */
private fun hearBeat(frame: Int, loopBar: (Int) -> Int) {
    val beat = (0 until BEATS_PER_BAR).firstOrNull { frameOfBeat(it) == frame % FRAMES_PER_BAR } ?: return
    metronome.beat(beatIndex = beat, accompanimentBar = loopBar(frame / FRAMES_PER_BAR))
}

/** The frame of its bar the [beat]th beat, from 0, falls on. */
private fun frameOfBeat(beat: Int) = (beat * FRAMES_PER_BAR / BEATS_PER_BAR.toFloat()).roundToInt()

/** A bar of the soundtrack's four beats at 160 a minute. */
private const val FRAMES_PER_BAR = 90
private const val BEATS_PER_BAR = 4

/** How far every clip runs on past its scene, under the next one coming in. */
private const val TAIL_FRAMES = 20
private const val BACKING_TIMEOUT_MILLIS = 20_000L

/** An [instrument] the band is joined by on a [bar] of the song, from 0, unmuted on the screen and first heard there: the [track]th of the song's style. */
internal class PromoEntrance(val bar: Int, val track: Int, val instrument: String)

/** The entrances of the Backing screen's clip and of the soundtrack alike; the other tracks play from the start. */
internal val PROMO_ENTRANCES = listOf(
    PromoEntrance(bar = 1, track = 3, instrument = "bass"),
    PromoEntrance(bar = 2, track = 4, instrument = "guitar"),
    PromoEntrance(bar = 3, track = 5, instrument = "keys"),
    PromoEntrance(bar = 3, track = 6, instrument = "vibraphone"),
)

/** The song's bar its first chorus starts on, from 0, after its intro's four and its first verse's sixteen. */
private const val CHORUS_BAR = 20

/** The song's bar the transposed clip starts on: the end of the first half of its chorus. */
private const val CLIMB_LOOP_BAR = CHORUS_BAR + 7

/** How the app bar's key chip starts for a screen reader; the resource takes the key, so its text is not among the plain ones. */
private const val KEY_CHIP = "Key: "
private const val REORDER_START_FRAME = 9

/** The import's song, a few frames in so that the Songs screen is seen before the editor takes it over. */
private const val PASTE_FRAME = 10

/** The import's chord, held on its second bar line and moved over the half bar after the next: its line, where it is drawn in it, and how far it goes, in dp. */
private const val CHORD_HOLD_FRAME = 90
private const val CHORD_MOVE_FRAME = 135
private const val CHORD_MOVE_FRAMES = 40
private const val CHORD_LINE = "'Tis the season"
private const val CHORD_X = 6f
private const val CHORD_Y = 8f
private const val CHORD_DISTANCE = 62f
