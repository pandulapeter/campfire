/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.launch

import androidx.compose.runtime.snapshotFlow
import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.song.SongOnScreen
import com.pandulapeter.campfire.presentation.CAMPFIRE_VERSION_NAME
import com.pandulapeter.campfire.presentation.ui.firstRun.hasWhatsNew
import com.pandulapeter.campfire.presentation.ui.navigation.BrowserRoutes
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.navigation.Navigator
import com.pandulapeter.campfire.presentation.ui.state.PendingWrites
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Opens the app on the song it was closed, killed, or crashed on, for a player whose device let them down in the middle of a
 * set: the song on screen ([songPath]) is noted on the device, and a start within [REOPENING_LIMIT] goes back to it
 * ([LaunchState.reopenOnLaunch]) unless there is something else to open on. The note goes as the song is left, so nobody is
 * taken back to one they were done with.
 *
 * A song that ends the app or hangs it is opened again once at most: its note is off the device before it is, and only a song
 * that has been drawn gets another, after [NOTED_AFTER] ([NOTED_AGAIN_AFTER] for the one opened again) or as the user leaves
 * the app from it.
 */
class SongReopening(
    private val scope: CoroutineScope,
    private val songPath: () -> String?,
    private val isNothingInFront: () -> Boolean,
    private val launchState: LaunchState,
    private val userPreferencesState: StateFlow<DataState<UserPreferences>>,
    private val useCases: LeavingUseCases,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) {

    /** The song opened again, until another screen or song is turned to. */
    private var reopenedPath: String? = null

    /** Called once, as the app starts. The limit is counted from when the app was left, which is when [pendingWrites] are written. */
    fun start(pendingWrites: PendingWrites) {
        launchState.reopenOnLaunch(takePath = ::takePath, isNothingInFront = isNothingInFront)
        // Not as the view model goes ([scope] is over by then), which can be hours after the app was left.
        val _ = pendingWrites.hold(isUnwritten = { false }) { if (launchState.isAppOnScreen.value && scope.isActive) note(songPath()) }
        scope.launch {
            launchState.isAppOnScreen.first { it }
            snapshotFlow(songPath).collectLatest { path ->
                if (path != reopenedPath) reopenedPath = null
                if (path != null) delay(if (path == reopenedPath) NOTED_AGAIN_AFTER else NOTED_AFTER)
                note(path)
            }
        }
    }

    /** Takes the note the last start left off the device, and answers the address to open, null too where it is still there. */
    private suspend fun takePath(): String? {
        val note = quietly { useCases.takeSongOnScreen() } ?: return null
        val preferences = userPreferencesState.first { it !is DataState.Loading }.data ?: return null
        val isIntroductionOwed = preferences.isOnboardingPending || (CAMPFIRE_VERSION_NAME !in preferences.seenWhatsNewVersions && hasWhatsNew())
        reopenedPath = note.path.takeIf { !isIntroductionOwed && note.isReopenedAt(now()) }
        return reopenedPath
    }

    private suspend fun note(path: String?) = quietly { useCases.noteSongOnScreen(path?.let { SongOnScreen(path = it, atEpochMillis = now()) }) }

    /** Null where [access] failed, as it does on a full device at every song: nobody is told, since nothing of theirs is lost. */
    private suspend fun <T> quietly(access: suspend () -> T): T? = try {
        access()
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        println("Could not keep the song on screen: ${exception::class.simpleName}")
        null
    }

    companion object {

        /** The address of the song on top, null under any other screen and for a song of an import under review. */
        fun songPathOf(navigator: Navigator): String? {
            val destination = (navigator.backStack.lastOrNull() as? CampfireDestination.SongDetails)?.takeIf { it.importPreview == null } ?: return null
            val songFileName = navigator.currentSongFileName(destination) ?: return null
            return destination.setlistFileName?.let { BrowserRoutes.setlistPathOf(it, songFileName) } ?: BrowserRoutes.songPathOf(songFileName)
        }
    }
}

/** Whether a start at [now] opens the song again: not one before it either, by a clock set back. */
internal fun SongOnScreen.isReopenedAt(now: Long) = now - atEpochMillis in 0..REOPENING_LIMIT.inWholeMilliseconds

/** A rehearsal's break and the wait between a soundcheck and the concert fit in it, and no evening's last song is the next morning's first. */
private val REOPENING_LIMIT = 3.hours

/** Long enough for a song that cannot be drawn to have ended the app. */
private val NOTED_AFTER = 5.seconds

/** Long enough for one that ends the app later than [NOTED_AFTER], which would otherwise come back at every start. */
private val NOTED_AGAIN_AFTER = 1.minutes
