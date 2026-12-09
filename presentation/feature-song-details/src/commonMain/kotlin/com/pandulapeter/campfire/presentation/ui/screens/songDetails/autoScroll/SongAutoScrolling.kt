/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.autoScroll

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.pandulapeter.campfire.presentation.ui.navigation.AutoScrollPlayback
import com.pandulapeter.campfire.presentation.ui.state.importing.isImportPreviewFileName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The song details screen's scrolling by itself, for the song on screen ([scroller], which its page hands up): whether it
 * is playing, and the speed it plays at, the one stored for the song (`UserPreferences.autoScrollSpeeds`) or the one the
 * slider is being dragged to. It plays only once asked, and stops only when asked, at the end of the song, on another
 * song, with the app out of sight, or with the song laid out in pages again: a drag or a pedal only moves the reader.
 * Played through a setlist ([isPlayedThroughSetlist]), it plays on into the next song as the setlist moves on to it, and
 * waits at a song's end for that rather than stopping, but for the last song's; it never moves on by itself.
 * A speed dragged to is written once the drag ends, except on an import preview's page, which is no song of the library
 * yet: there it holds for as long as the page is read, and becomes the song's once the preview is imported as it.
 */
internal class SongAutoScrolling(private val coroutineScope: CoroutineScope) {

    var isPlaying by mutableStateOf(false)
        private set

    /**
     * Whether a back gesture that would stop playing is being dragged, written by [rememberSongAutoScrolling]: the play
     * button already shows what letting go does, and shows playing again if the gesture is cancelled.
     */
    internal var isStopPreviewed: () -> Boolean = { false }

    /** The current page's scroller, null before it has handed one up. */
    var scroller by mutableStateOf<SongAutoScroller?>(null)

    /** The file name of the song on screen and its stored speed, written by [rememberSongAutoScrolling]. */
    internal var song by mutableStateOf<Pair<String, Int>?>(null)

    /** Stores a song's speed, by its file name, written by [rememberSongAutoScrolling]. */
    internal var writeSpeed: (songFileName: String, speed: Int) -> Unit = { _, _ -> }

    /** The speed the slider is being dragged to, by the file name of the song it was dragged on. */
    private var draggedSpeed by mutableStateOf<Pair<String, Int>?>(null)

    /** The speed the song on screen plays at, in percent of its own pace. */
    val speed get() = song?.let { (fileName, stored) -> draggedSpeed?.takeIf { it.first == fileName }?.second ?: stored } ?: SongLayout.DEFAULT_AUTO_SCROLL_SPEED

    /**
     * Whether playing goes on as the setlist moves on to its next song (`UserPreferences.shouldAutoScrollThroughSetlist`,
     * in a setlist), and [hasNextSong] whether there is one to move on to from the song on screen, both written by
     * [rememberSongAutoScrolling].
     */
    internal var isPlayedThroughSetlist = false
    internal var hasNextSong = false

    /** Whether reaching the song's end leaves it playing, waiting there for the setlist to move on. */
    internal val holdsAtEnd get() = isPlayedThroughSetlist && hasNextSong

    /**
     * Whether a song's backing plays on the screen, which then follows the line it plays itself (`BackingFollowEffect`):
     * playing is stopped as it starts and offered again only once it stops, never started by itself, and the song's speed
     * is left as it is. Written by [rememberSongAutoScrolling].
     */
    var isTakenByBacking by mutableStateOf(false)
        private set

    /** Whether playing was paused under a dock's sheet ([pauseUnderSheet]), to go on once it is put away; any other stop forgets it. */
    private var isPausedUnderSheet = false

    /** Starts playing where the song is, where there is anything left to play, and stops it if it is playing. */
    fun togglePlaying() {
        isPlaying = !isPlaying && !isTakenByBacking && scroller?.canPlay == true
    }

    /** Follows a song's backing starting ([isPlaying]) or stopping on the screen, see [isTakenByBacking]. */
    internal fun followBacking(isPlaying: Boolean) {
        isTakenByBacking = isPlaying
        if (isPlaying && this.isPlaying) {
            println("Auto scroll: stopped by a backing")
            pause()
        }
    }

    /**
     * Stops playing, writing a speed still being dragged to: the slider leaves with playing, and a drag cut short that
     * way never ends on its own.
     */
    fun pause() {
        isPausedUnderSheet = false
        isPlaying = false
        writeDraggedSpeed()
    }

    /** Pauses playing under a chord's or a scale's sheet ([AutoScrollCover.DOCK_SHEET]), to go on once it is put away. */
    fun pauseUnderSheet() {
        if (!isPlaying) return
        pause()
        isPausedUnderSheet = true
        println("Auto scroll: paused under a sheet")
    }

    /** Plays on where [pauseUnderSheet] paused it and nothing has stopped it since. */
    fun resumeAfterSheet() {
        if (!isPausedUnderSheet) return
        isPausedUnderSheet = false
        isPlaying = !isTakenByBacking && scroller?.canPlay == true
        println("Auto scroll: played on after a sheet")
    }

    /**
     * Follows the pager onto [page], heading away from [settledPage], the one it last came to rest on: a step on to the
     * next song played through the setlist keeps playing, the new page handing up its scroller to play; any other move
     * stops it. Counted from the settled page, so a swipe onward let go of before it gets there plays on too.
     */
    fun followPage(page: Int, settledPage: Int) {
        if (isPlaying && playsOnTo(page = page, settledPage = settledPage, isPlayedThroughSetlist = isPlayedThroughSetlist)) {
            isPausedUnderSheet = false
            if (page != settledPage) println("Auto scroll: played on to the next song")
            return
        }
        pause()
    }

    /** Moves the song a little in [direction], answering false where it is already at that end. */
    fun nudge(direction: Int): Boolean {
        val currentScroller = scroller ?: return false
        if (!currentScroller.canNudge(direction)) return false
        coroutineScope.launch { currentScroller.nudge(direction) }
        return true
    }

    fun dragSpeed(speed: Int) {
        val fileName = song?.first ?: return
        draggedSpeed = fileName to speed
    }

    /**
     * Writes the speed the slider was dragged to on the song on screen, unless that is a preview's page. A drag that ends
     * on the stored speed writes nothing, so nothing would settle it either: it is let go of at once, and a speed synced
     * from another device later is the one played.
     */
    fun writeDraggedSpeed() {
        val (fileName, speed) = draggedSpeed?.takeIf { it.first == song?.first } ?: return
        if (isImportPreviewFileName(fileName)) return
        if (speed == song?.second) draggedSpeed = null else writeSpeed(fileName, speed)
    }

    /**
     * Hands the speed dragged on the preview's page on screen over to [fileName], the song that page is now the screen of:
     * a preview of one song is rewritten in place into the screen of the song it was imported as
     * (`ImportReportState.followImportedSong`).
     */
    internal fun followImportedPreview(fileName: String?) {
        val (draggedOn, speed) = draggedSpeed ?: return
        if (fileName == null || song?.first != draggedOn || !isImportPreviewFileName(draggedOn) || isImportPreviewFileName(fileName)) return
        draggedSpeed = fileName to speed
    }

    internal fun settleDraggedSpeed() {
        val (fileName, stored) = song ?: return
        if (draggedSpeed?.let { it.first != fileName || it.second == stored } == true) draggedSpeed = null
    }
}

/**
 * Whether a song playing goes on playing as the pager moves to [page] from [settledPage], the page it last came to rest on:
 * only played through a setlist, and only onward, so a step back to the song before stops it. The page it is already on
 * counts as onward, which is where a swipe onward let go of before it got there comes back to.
 */
internal fun playsOnTo(page: Int, settledPage: Int, isPlayedThroughSetlist: Boolean) = isPlayedThroughSetlist && page >= settledPage

/**
 * The [SongAutoScrolling] of a song details screen, playing [songFileName]'s page at its stored speed while the songs
 * are laid out in one column. The page being changed ([currentPage]) but onward through a setlist with
 * [isPlayedThroughSetlist], whose step from [settledPage] it plays on through, anything drawn over the screen ([cover]: a sheet, a
 * dialog, another screen) but a chord's or a scale's sheet, which only pauses it until it is put away, and the app leaving it (`ON_STOP`, which a window minimised or a tab hidden
 * also is) stop it, as the song being laid out in pages again does: nobody reads a song moving under something else.
 * So does the first step back while it plays, before a second one leaves the screen: the back gesture, which it answers
 * itself, and the ways back [playback] hands it (the desktop's Escape, the app bar's arrow, the browser's Back).
 * [writeSpeed] stores a song's speed once a drag of the slider ends. While a song's backing plays ([isBackingPlaying]) it
 * does not play at all ([SongAutoScrolling.isTakenByBacking]).
 */
@Composable
internal fun rememberSongAutoScrolling(
    userPreferences: UserPreferences?,
    cover: AutoScrollCover,
    playback: AutoScrollPlayback,
    currentPage: Int,
    settledPage: () -> Int,
    lastPage: Int,
    isPlayedThroughSetlist: Boolean,
    songFileName: String?,
    isBackingPlaying: Boolean,
    writeSpeed: (songFileName: String, speed: Int) -> Unit,
): SongAutoScrolling {
    val isContinuous = userPreferences?.songLayout == SongLayout.CONTINUOUS
    val storedSpeed = songFileName?.let { userPreferences?.autoScrollSpeeds?.get(it) } ?: SongLayout.DEFAULT_AUTO_SCROLL_SPEED
    val coroutineScope = rememberCoroutineScope()
    val autoScrolling = remember(coroutineScope) { SongAutoScrolling(coroutineScope) }
    autoScrolling.writeSpeed = writeSpeed
    autoScrolling.isPlayedThroughSetlist = isPlayedThroughSetlist && isContinuous
    autoScrolling.hasNextSong = currentPage < lastPage
    // Handed over while composing, so that the frame the preview becomes its song in already plays, and shows, that speed.
    autoScrolling.followImportedPreview(songFileName)
    autoScrolling.song = songFileName?.let { it to storedSpeed }
    // Only a speed handed over from a preview is still unwritten as another song comes on screen.
    LaunchedEffect(songFileName) { autoScrolling.writeDraggedSpeed() }
    LaunchedEffect(isContinuous) { autoScrolling.pause() }
    LaunchedEffect(isBackingPlaying) { autoScrolling.followBacking(isBackingPlaying) }
    LaunchedEffect(currentPage) { autoScrolling.followPage(page = currentPage, settledPage = settledPage()) }
    LaunchedEffect(cover) {
        when (cover) {
            AutoScrollCover.NONE -> autoScrolling.resumeAfterSheet()
            AutoScrollCover.DOCK_SHEET -> autoScrolling.pauseUnderSheet()
            AutoScrollCover.OTHER -> autoScrolling.pause()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { autoScrolling.pause() }
    LaunchedEffect(songFileName, storedSpeed) { autoScrolling.settleDraggedSpeed() }
    DisposableEffect(playback, autoScrolling.isPlaying) {
        val stop = autoScrolling::pause
        if (autoScrolling.isPlaying) playback.register(stop)
        onDispose { playback.unregister(stop) }
    }
    // Claims the gesture rather than leaving it to the back stack's handler, which would preview the screen leaving while
    // the finger is still down. Registered whether or not it is enabled, since a handler that comes and goes changes the
    // order the dispatcher picks between handlers in.
    val backGesture = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
    NavigationBackHandler(
        state = backGesture,
        isBackEnabled = autoScrolling.isPlaying,
        onBackCompleted = autoScrolling::pause,
    )
    autoScrolling.isStopPreviewed = {
        (backGesture.transitionState as? NavigationEventTransitionState.InProgress)?.direction == NavigationEventTransitionState.TRANSITIONING_BACK
    }
    val scroller = autoScrolling.scroller
    LaunchedEffect(autoScrolling.isPlaying, scroller) {
        if (!autoScrolling.isPlaying || scroller == null) return@LaunchedEffect
        scroller.play(speedPercent = { autoScrolling.speed }, holdsAtEnd = { autoScrolling.holdsAtEnd })
        autoScrolling.pause()
    }
    return autoScrolling
}
