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

import androidx.compose.ui.input.pointer.PointerEventType
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import kotlinx.serialization.json.JsonPrimitive
import kotlin.math.roundToInt

/**
 * The clips only the 30-second promotional video has, on its own song ([SAINTS], which is planted in the library), in 4/4
 * at a beat every 22.5 frames. Its bars are as long as the long video's, so the clips that show no music serve both.
 */
internal val shortPromoShots: List<PromoShot> = listOf(
    // The first verse, its play chip pressed: a bar counted in, then lit a chord a bar as the soundtrack plays it.
    PromoShot(
        name = "short-play",
        device = Device.IPHONE,
        isClip = true,
        shot = Shot(
            id = "short-play",
            uiMode = UserPreferences.UiMode.DARK,
            preferences = { continuousSong + mapOf("backingCountInBars" to JsonPrimitive(1)) },
            files = { saints },
            drive = {
                playSaints()
                record(frames = 4 * FRAMES_PER_BAR + TAIL_FRAMES) { frame -> hearQuarter(frame, loopBar = { bar -> if (bar == 0) null else bar - 1 }) }
            },
        ),
    ),
    // The step grid, a track or two unmuted on every half bar: the drums alone, the bass, the guitar, and the banjo.
    PromoShot(
        name = "short-groovebox",
        device = Device.IPHONE,
        isClip = true,
        shot = Shot(
            id = "short-groovebox",
            uiMode = UserPreferences.UiMode.DARK,
            files = { mapOf("preferences/backing-draft.cho" to STOMP_DRAFT) },
            drive = {
                viewModel.selectTopLevelDestination(CampfireDestination.Backing)
                settle()
                val player = viewModel.metronomeController.backingPlayer
                fun mute(track: Int, isMuted: Boolean) = player.updateTrackMix { with(STOMP) { withTrack(track) { copy(isMuted = isMuted) } } }
                STOMP_ENTRANCES.forEach { (_, track) -> mute(track, isMuted = true) }
                tap(string("metronome_start"))
                awaitBacking()
                metronome.beat(beatIndex = 0, accompanimentBar = 0)
                settle()
                record(frames = 3 * FRAMES_PER_BAR + TAIL_FRAMES) { frame ->
                    STOMP_ENTRANCES.forEach { (halfBar, track) -> if (frame == halfBar * FRAMES_PER_BAR / 2) mute(track, isMuted = false) }
                    hearQuarter(frame, loopBar = { it })
                }
            },
        ),
    ),
    // The verse's eleventh bar on, taken up a semitone on its middle and another on the next bar line, as the soundtrack
    // climbs into its last line.
    PromoShot(
        name = "short-transpose",
        device = Device.IPHONE,
        isClip = true,
        shot = Shot(
            id = "short-transpose",
            uiMode = UserPreferences.UiMode.DARK,
            preferences = { continuousSong + mapOf("backingCountInBars" to JsonPrimitive(0)) },
            files = { saints },
            drive = {
                viewModel.preferencesController.setAccidentals(UserPreferences.Accidentals.SHARPS)
                playSaints()
                metronome.beat(beatIndex = 0, accompanimentBar = CLIMB_LOOP_BAR)
                settle()
                val keyChip = checkNotNull(centersOf(KEY_CHIP).firstOrNull()) { "The song shows no key." }
                touch(PointerEventType.Press, keyChip)
                settle(FRAME_MILLIS * 4)
                touch(PointerEventType.Release, keyChip)
                settle()
                val up = checkNotNull(centerOf(string("song_details_transpose_up"))) { "The song has no transposition stepper." }
                record(frames = 2 * FRAMES_PER_BAR + TAIL_FRAMES) { frame ->
                    listOf(FRAMES_PER_BAR / 2, FRAMES_PER_BAR).forEach { line ->
                        if (frame == line - 4) touch(PointerEventType.Press, up)
                        if (frame == line) touch(PointerEventType.Release, up)
                    }
                    hearQuarter(frame, loopBar = { CLIMB_LOOP_BAR + it })
                }
            },
        ),
    ),
)

/** Opens the song, which starts with its first verse, and presses that verse's play chip. */
private suspend fun ShotScope.playSaints() {
    openSong(SAINTS)
    val play = playChipOf("Verse 1")
    touch(PointerEventType.Press, play)
    settle(FRAME_MILLIS * 3)
    touch(PointerEventType.Release, play)
    awaitBacking()
}

/** Reports the beat that falls on a clip's [frame] as heard, if one does, in the loop's bar [loopBar] gives for the clip's. */
private fun hearQuarter(frame: Int, loopBar: (Int) -> Int?) {
    val bar = frame / FRAMES_PER_BAR
    val beat = (0 until BEATS_PER_BAR).firstOrNull { (it * FRAMES_PER_BAR / BEATS_PER_BAR.toFloat()).roundToInt() == frame % FRAMES_PER_BAR } ?: return
    metronome.beat(beatIndex = beat, accompanimentBar = loopBar(bar))
}

private const val BEATS_PER_BAR = 4

/** The verse's bar the transposed clip starts on, from 0: "number", before the last line. */
private const val CLIMB_LOOP_BAR = 10

private const val STOMP = "Stomp"
private const val STOMP_TRACKS = """{x_campfire_start_of_style: label="$STOMP" time="4/4" swing="0.2"}
{x_campfire_track: kick:       X . . . X . x .}
{x_campfire_track: snare:      . . X . . . X .}
{x_campfire_track: tambourine: x x X x x x X x}
{x_campfire_track: bass:       R . . R 5 . 3 .}
{x_campfire_track: guitar:     X . x u . u x u}
{x_campfire_track: banjo:      R 5 8 3 5 8 3 5}
{x_campfire_end_of_style}"""

/** The half bar of the groovebox's clip each of the muted tracks comes in on, by its place in [STOMP_TRACKS]. */
private val STOMP_ENTRANCES = listOf(1 to 3, 2 to 4, 3 to 5)
private const val STOMP_DRAFT = """{key: C}
{tempo: 160}
{time: 4/4}
{x_campfire_style: $STOMP}
$STOMP_TRACKS

{start_of_grid: Verse}
| F | C | Am | G |
{end_of_grid}
"""

/** The video's song, in the public domain, its verse's grid the chords `soundtrack-short.cho` plays, two semitones lower from the key change on. */
private const val SAINTS = "traditional-when_the_saints_go_marching_in.cho"
private val saints = mapOf(
    "library/songs/$SAINTS" to """{title: When the Saints Go Marching In}
{artist: Traditional}
{key: C}
{tempo: 160}
{time: 4/4}
{meta: language en}
{x_campfire_style: $STOMP}
$STOMP_TRACKS

{start_of_grid: Verse}
{x_campfire_hidden}
| C | Am | Em | F |
| C | Am | G | G7 |
| C | C7 | F | F . G . |
| C | Am . G . | C | F . G . |
{end_of_grid}

{start_of_verse: Verse 1}
{x_campfire_over: Verse}
Oh when the [C]saints [Am]go marching [Em]in,
[F]Oh when the [C]saints go [Am]marching [G]in,
[G7]Oh Lord, I [C]want to be [C7]in that [F]number,
When [G]the [C]saints go [Am]march[G]ing [C]in. [F]
{end_of_verse}

{start_of_verse: Verse 2}
{x_campfire_over: Verse}
Oh when the [C]sun [Am]begins to [Em]shine,
[F]Oh when the [C]sun be[Am]gins to [G]shine,
[G7]Oh Lord, I [C]want to be [C7]in that [F]number,
When [G]the [C]saints go [Am]march[G]ing [C]in. [F]
{end_of_verse}

{start_of_verse: Verse 3}
{x_campfire_over: Verse}
Oh when the [C]trumpet [Am]sounds its [Em]call,
[F]Oh when the [C]trumpet [Am]sounds its [G]call,
[G7]Oh Lord, I [C]want to be [C7]in that [F]number,
When [G]the [C]saints go [Am]march[G]ing [C]in. [F]
{end_of_verse}
""",
)
