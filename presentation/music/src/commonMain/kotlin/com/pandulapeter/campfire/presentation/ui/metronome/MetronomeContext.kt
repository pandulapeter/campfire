/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.metronome

import com.pandulapeter.campfire.data.model.preferences.MetronomeSettings
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.mapper.timeSignatureOrDefault
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination

/**
 * What a click plays for right now: the song on the song details screen, which is one of the three screens that hold a
 * metronome, or nothing in particular, which is the Metronome tab's own pattern (and the Backing screen's, whose backing
 * lays the grid's tempo and time signature over it). Nothing else can be playing, since a click stops with the screen it
 * is played from.
 */
sealed interface MetronomeContext {

    data object Standalone : MetronomeContext

    /** @param timing Where in the song the page being read is, null at its opening. */
    data class Song(
        val songFileName: String,
        val setlistFileName: String?,
        val timing: SongTiming? = null,
    ) : MetronomeContext
}

/**
 * The stretch of a song after its [index]-th change of tempo or time signature (counted from 0), and how the page plays
 * it: the [bpm] it shows, an override of the song's opening tempo already scaled into it, null where the song names no
 * tempo at all, and the [timeSignature] it counts.
 */
data class SongTiming(
    val index: Int,
    val bpm: Int?,
    val timeSignature: TimeSignature,
)

/**
 * The context of [backStack]: the song details screen on top of it, at the page its pager is heading for
 * ([currentSongOf]), or [MetronomeContext.Standalone] for every other screen - the Metronome tab, and the screens a
 * click never survives.
 */
internal fun metronomeContextOf(
    backStack: List<CampfireDestination>,
    currentSongOf: (CampfireDestination.SongDetails) -> String?,
    currentTimingOf: (CampfireDestination.SongDetails) -> SongTiming? = { null },
): MetronomeContext {
    val destination = backStack.lastOrNull() as? CampfireDestination.SongDetails ?: return MetronomeContext.Standalone
    val songFileName = currentSongOf(destination) ?: return MetronomeContext.Standalone
    return MetronomeContext.Song(songFileName = songFileName, setlistFileName = destination.setlistFileName, timing = currentTimingOf(destination))
}

/**
 * Whether [playback] is the Metronome tab's own click, which the navigation's Metronome icon swings for: a click playing
 * for no song (a song's is its dock's) and with no backing laid over it (the Backing screen's), except one the backing
 * joined ([hasBackingJoinedClick]), which was the tab's before the backing came in and plays on after it stops. The
 * context tells the tab's click from a song's because a click stops with the screen it is played from.
 */
internal fun isMetronomeTabClickOf(playback: MetronomePlayback, context: MetronomeContext, hasBackingJoinedClick: Boolean): Boolean {
    val playing = playback as? MetronomePlayback.Playing ?: return false
    return context == MetronomeContext.Standalone && (hasBackingJoinedClick || (playing.pendingPattern ?: playing.pattern).accompaniment == null)
}

/**
 * Whether a back stack change leaves the screen a click (and a backing with it) is played from: the new top holds no
 * metronome, or it is another screen than the one that was on top - a song opened over the Metronome tab, or over
 * another song.
 */
internal fun isMetronomeScreenLeft(previousTop: CampfireDestination?, top: CampfireDestination?) =
    !top.playsMetronome || top?.contentKey != previousTop?.contentKey

/** The screens a click may play on: a song, the Metronome tab, the Backing screen, and the song editor's Visual pane. */
private val CampfireDestination?.playsMetronome
    get() = this is CampfireDestination.SongDetails || this == CampfireDestination.Metronome || this == CampfireDestination.Backing ||
        this is CampfireDestination.SongEditor

/**
 * Whether a screen that can start a click is on top - the Metronome tab, or a song whose toolbar keeps its metronome,
 * with the feature on, or the Backing screen, the song editor (its Visual pane), or a song (its backing button, shown
 * whatever the metronome switches say) with the backing tracks on - which is where the web's audio output listens for
 * the presses that allow a page's audio to start (`Metronome.setStartable`). Preferences not yet read count as the
 * defaults, every switch on.
 */
internal fun isMetronomeStartable(top: CampfireDestination?, preferences: UserPreferences?) =
    (
        (top == CampfireDestination.Backing || top is CampfireDestination.SongEditor || top is CampfireDestination.SongDetails) &&
            preferences?.areBackingTracksEnabled != false
        ) ||
        preferences?.isMetronomeEnabled != false && (
            top == CampfireDestination.Metronome ||
                (top is CampfireDestination.SongDetails && preferences?.isDockMetronomeEnabled != false)
            )

/**
 * Whether a song is on top whose click [preferences] have taken away, the feature or its toolbar's metronome switched off
 * (in the Preferences sheet over it), which leaves a click played there no way to be stopped; a backing playing there
 * keeps its own button and plays on with its clicks silenced (`BackingPlayer.silenceClick`).
 */
internal fun isSongClickRemoved(top: CampfireDestination?, preferences: UserPreferences?) =
    top is CampfireDestination.SongDetails && preferences != null && !(preferences.isMetronomeEnabled && preferences.isDockMetronomeEnabled)

/**
 * Whether [context] is another song than [last] rather than the same one under the name a rename gave it, or another
 * stretch of the same song. Under another setlist it is the same one too: a screen left stops its click, so only a
 * rename of the setlist gives the song on screen another. A stretch whose tempo changed with the song's opening one (a stepper, a tap) is the same
 * stretch, and the change is played from the next beat.
 */
internal fun isMetronomeContextMoved(last: MetronomeContext, context: MetronomeContext, renames: Map<String, String>) =
    context.place != last.place && !(
        last is MetronomeContext.Song && context is MetronomeContext.Song && renames[last.songFileName] == context.songFileName
        )

/** Where in the app a click plays, which is the context without its setlist and the values a stretch of a song is played with. */
private val MetronomeContext.place: Any
    get() = if (this is MetronomeContext.Song) copy(setlistFileName = null, timing = timing?.let { SongTiming(index = it.index, bpm = null, timeSignature = TimeSignature.COMMON_TIME) }) else this

/**
 * The bar the click counts in [context], which is the one the metronome panel draws and its accents are stored under:
 * the song's time signature where it declares one (that of the stretch of it the page is on, where it changes further
 * down), so a song in 6/8 is accented as the tab's 6/8 is, and the tab's own otherwise. The tempo is nothing the panel
 * shows, so none of what overrides it is read here. [songOf] finds a song being renamed too, which is still the click's
 * song, and its bar still its own, for the moment the library no longer has the old name.
 */
internal fun metronomeTimeSignatureOf(context: MetronomeContext, settings: MetronomeSettings, songOf: (String) -> Song?): TimeSignature = when (context) {
    MetronomeContext.Standalone -> settings.timeSignatureOrDefault
    is MetronomeContext.Song -> context.timing?.timeSignature ?: songOf(context.songFileName).timeSignatureOrDefault
}

/**
 * The pattern of the bar being heard while a change to another time signature waits for it to end, or null when the
 * bar heard is the one the panel would draw anyway. The click finishes that bar with its own accents, which belong
 * to the song (or the stretch of it) being left, so the panel draws them and takes no taps until the change lands.
 */
internal val MetronomePlayback.barBeingLeft: MetronomePattern?
    get() = (this as? MetronomePlayback.Playing)?.takeIf { playing ->
        // No smart cast: Playing is declared in another module.
        playing.pendingPattern?.let { it.timeSignature != playing.pattern.timeSignature } == true
    }?.pattern
