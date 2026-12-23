/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.drawing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.drawing.SongDrawing
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.SongDetailsHolders
import com.pandulapeter.campfire.presentation.ui.tabs.readerTextOf
import com.pandulapeter.campfire.presentation.ui.tabs.rememberTabReading
import kotlinx.coroutines.Job

/**
 * Drawing on the song being read: while it is on, a finger on the page draws rather than steps, and the app bar holds what
 * it draws with. Every way out of it writes the strokes into the song's file, once.
 */
@Stable
internal class SongDrawingMode(
    private val write: (fileName: String, edit: (String) -> String) -> Job,
    private val sayNoLyrics: () -> Unit,
) {

    /** The song drawn on, by file name, kept once the mode is over: its page shows the strokes from here until it has read them. */
    private var drawn by mutableStateOf<Pair<String, SongDrawing>?>(null)
    private var isActive by mutableStateOf(false)
    private var writing: Job? = null

    /** What the finger draws on, null while the song is only read. */
    val active get() = drawn?.second?.takeIf { isActive }

    /** Starts drawing on the song on screen, null where it cannot be drawn on. */
    var start by mutableStateOf<(() -> Unit)?>(null)
        internal set

    /** The strokes the page of [fileName] draws from here rather than from its text. */
    fun drawingOf(fileName: String) = drawn?.takeIf { it.first == fileName }?.second

    /** The drawing of [fileName], whose text is [text], to go on with where what was drawn is not in the file yet, or could not be written. */
    internal fun unwrittenOf(fileName: String, text: String) = drawingOf(fileName)?.takeIf { it.isUnwrittenIn(text) }

    /** Says that there is no line of lyrics to draw on, in the song or on the page of it shown. */
    internal fun refuse() {
        println("Drawing: refused, no line of lyrics ${if (active == null) "in the song" else "on the page"}")
        sayNoLyrics()
    }

    internal fun begin(fileName: String, drawing: SongDrawing) {
        println("Drawing: started")
        drawn = fileName to drawing
        isActive = true
    }

    /** Writes what was drawn so far, drawing on. */
    fun save() {
        val (fileName, drawing) = drawn?.takeIf { isActive } ?: return
        if (drawing.isChanged) writing = write(fileName, drawing::applyTo)
    }

    /** [save] for a process that may end right after: returns once what was drawn is in the file. */
    suspend fun saveBeforeLeaving() {
        save()
        writing?.join()
    }

    fun finish() {
        if (!isActive) return
        println("Drawing: finished, ${if (active?.isChanged == true) "with" else "without"} a change")
        save()
        isActive = false
    }

    /**
     * Ends drawing once [fileName] is another song, or its [text] another than the one drawn on (a sync run changed it), and
     * leaves the strokes to the song's own text from there.
     */
    internal fun follow(fileName: String?, text: String?) {
        val (drawnFileName, drawing) = drawn ?: return
        if (fileName == drawnFileName && drawing.isOf(text)) return drawing.showed(text)
        finish()
        if (fileName == drawnFileName) drawn = null
    }
}

/** The screen's [SongDrawingMode], null where a song cannot be drawn on. */
internal val LocalSongDrawingMode = staticCompositionLocalOf<SongDrawingMode?> { null }

/**
 * The [SongDrawingMode] of a song details screen on the song [fileName], whose file holds [text]: startable where it
 * [isOffered] and the song has a line to draw on, [onStarted] stopping what would move the page under the finger. The
 * song changing, the screen left, and a step back end it; the app no longer in front, or closed, writes what is drawn so far.
 */
@Composable
internal fun rememberSongDrawingMode(
    holders: SongDetailsHolders,
    userPreferences: UserPreferences?,
    fileName: String?,
    text: String?,
    isOffered: Boolean,
    onStarted: () -> Unit,
): SongDrawingMode {
    val mode = remember(holders.songTextStore, holders.messageSink) {
        SongDrawingMode(
            write = { name, edit ->
                holders.messageSink.launchLibraryChange("write the strokes drawn on a song") {
                    // The song's new name, where it was renamed elsewhere, is nowhere said: sync sees a file gone and another come.
                    if (!holders.songTextStore.editSongText(name, edit)) {
                        println("Drawing: not kept, the song's file is gone")
                        holders.messageSink.sendMessage(Message.DrawingNotKept)
                    }
                }
            },
            sayNoLyrics = { holders.messageSink.sendMessage(Message.NoLyricsToDrawOn) },
        )
    }
    val tabs = rememberTabReading(userPreferences)
    val isAllowed = isOffered && userPreferences?.areDrawingsEnabled != false
    mode.start = if (!isAllowed || fileName == null || text == null) null else {
        {
            val drawing = mode.unwrittenOf(fileName, text) ?: SongDrawing(text = text, readerText = tabs?.readerTextOf(text) ?: text)
            if (drawing.canDraw) {
                onStarted()
                mode.begin(fileName, drawing)
            } else {
                mode.refuse()
            }
        }
    }
    LaunchedEffect(mode, fileName, text) { mode.follow(fileName, text) }
    // A synced preference or setlist may take the drawing away in the middle of it.
    LaunchedEffect(mode, isAllowed) { if (!isAllowed) mode.finish() }
    DisposableEffect(mode, holders.pendingWrites) {
        val release = holders.pendingWrites.hold(isUnwritten = { mode.active?.isLeftUnwritten == true }, write = mode::saveBeforeLeaving)
        onDispose {
            release()
            mode.finish()
        }
    }
    if (mode.active != null) {
        NavigationBackHandler(state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None), onBackCompleted = mode::finish)
    }
    return mode
}
