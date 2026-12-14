/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.update

import com.pandulapeter.campfire.data.model.preferences.UpdateCheck
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.update.UpdatePlatform
import com.pandulapeter.campfire.domain.api.preferences.UpdateUserPreferencesUseCase
import com.pandulapeter.campfire.domain.api.update.CheckForUpdateUseCase
import com.pandulapeter.campfire.domain.api.update.UpdateCheckOutcome
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.time.Clock

/**
 * The update check of every build (see the package's `CLAUDE.md`), one per process: [check] is called as the app comes
 * on screen and every time it returns to the foreground, and [CheckForUpdateUseCase] decides whether that day's request
 * is still owed. A process rather than a screen owns it, so that a recreated activity neither sends a second request
 * while one is in flight nor forgets the version it found.
 *
 * @param platform How the request names this build, or null where nothing is ever sent: the web build, and a debug
 *   build, which is an app of its own and would be counted as a device. Asked at every check rather than once, since on
 *   Android whether the build is a debug one is read from the application's context.
 * @param clock What tells the UTC date a request is owed for and how old a dismissal is.
 */
class UpdateChecker(
    private val scope: CoroutineScope,
    private val checkForUpdate: CheckForUpdateUseCase,
    private val updateUserPreferences: UpdateUserPreferencesUseCase,
    userPreferences: Flow<UserPreferences?>,
    private val platform: () -> UpdatePlatform?,
    private val versionName: String,
    private val clock: Clock,
) {
    private var job: Job? = null
    private var isOffForThisRun = false

    /**
     * The version a prompt was put away from without an answer (Update, or a tap outside), kept from this process only:
     * the next launch offers it again, read from [UpdateCheck.latestVersion].
     */
    private val hiddenVersion = MutableStateFlow<String?>(null)

    private val isCheckingNowState = MutableStateFlow(false)
    private val wasUnansweredState = MutableStateFlow(false)

    /** Whether Settings' Check for updates waits for the request it sent, see [checkNow]. */
    val isCheckingNow: StateFlow<Boolean> = isCheckingNowState

    /** Whether the last request this process sent got no answer, so the day's request is still owed. */
    val wasUnanswered: StateFlow<Boolean> = wasUnansweredState

    /** Whether a request can be sent at all: a release build of a native platform, its launch not marked as automated. */
    val canCheck get() = !isOffForThisRun && platform() != null

    /** The UTC date a request is owed for, in days since 1970-01-01. */
    val todayEpochDay get() = clock.now().toEpochMilliseconds().floorDiv(MILLIS_PER_DAY)

    /**
     * The version the prompt offers, or null. Gone at once when the switch is turned off, which hides the prompt as
     * every switch only hides; the version found is kept in memory and comes back with the switch.
     */
    val offeredVersion: StateFlow<String?> = combine(hiddenVersion, userPreferences) { hidden, preferences ->
        if (preferences?.isUpdateCheckEnabled != true) {
            null
        } else {
            // Read again whenever the preferences change, so a dismissal that ran out while the app stayed open counts
            // as expired by the next day's answer at the latest, which stores the day.
            offeredUpdateVersion(
                latest = preferences.updateCheck.latestVersion,
                current = versionName,
                dismissed = preferences.updateCheck.dismissedVersion,
                dismissedAtEpochMillis = preferences.updateCheck.dismissedAtEpochMillis,
                nowEpochMillis = clock.now().toEpochMilliseconds(),
            )?.takeIf { it != hidden }
        }
    }.stateIn(scope, SharingStarted.Eagerly, null)

    /**
     * Nothing is sent for the rest of the process: its launch was marked as automated
     * ([isLaunchMarkedWithoutUpdateCheck]), and a later launch of an activity without the mark is still that run.
     */
    fun turnOffForThisRun() {
        if (isOffForThisRun) return
        println("Update check: off for this launch")
        isOffForThisRun = true
    }

    /**
     * Asks for the newest version unless a request is in flight, the build is a debug one, the launch was marked as
     * automated, or the rules say no.
     */
    fun check() {
        if (isOffForThisRun || job?.isActive == true) return
        val platform = platform() ?: return
        job = scope.launch {
            when (val outcome = checkForUpdate(platform = platform, versionName = versionName, todayEpochDay = todayEpochDay)) {
                UpdateCheckOutcome.SwitchedOff, UpdateCheckOutcome.CheckedToday -> Unit
                UpdateCheckOutcome.Unanswered -> {
                    println("Update check: no answer")
                    wasUnansweredState.value = true
                }
                UpdateCheckOutcome.NoVersion -> {
                    println("Update check: answered without a version")
                    wasUnansweredState.value = false
                }
                is UpdateCheckOutcome.Answered -> {
                    wasUnansweredState.value = false
                    val isNewer = isNewerVersion(outcome.version, versionName)
                    println(if (isNewer) "Update check: a newer version is out" else "Update check: up to date")
                    remember("the version found") { it.copy(latestVersion = outcome.version) }
                }
            }
        }
    }

    /**
     * Settings' Check for updates: the day's request sent now rather than at the next return to the foreground, or the
     * one in flight waited for. Never a second request on a day that already had an answer, which is what the row then
     * shows ([updateCheckRowOf]): the check stays one request per installation and day.
     */
    fun checkNow() {
        println("Update check: asked from Settings")
        check()
        val running = job?.takeIf { it.isActive } ?: return
        isCheckingNowState.value = true
        scope.launch {
            running.join()
            isCheckingNowState.value = false
        }
    }

    /** The prompt's Update was pressed: it goes for this process, and the next launch offers it again if not installed. */
    fun onUpdateOpened() {
        println("Update check: store page opened")
        hiddenVersion.value = offeredVersion.value
    }

    /**
     * The prompt went without an answer (a tap outside it, back, Escape), which is as likely an accident as a no: it
     * goes for this process only, as [onUpdateOpened] does.
     */
    fun hideForThisRun() {
        println("Update check: put away")
        hiddenVersion.value = offeredVersion.value
    }

    /** Later was pressed: [offeredVersion] is not offered again on this device for [DISMISSAL_LIFETIME], a newer one is. */
    fun dismiss() {
        val version = offeredVersion.value ?: return
        println("Update check: dismissed")
        hiddenVersion.value = version
        val now = clock.now().toEpochMilliseconds()
        remember("the dismissed version") { it.copy(dismissedVersion = version, dismissedAtEpochMillis = now) }
    }

    private fun remember(what: String, update: (UpdateCheck) -> UpdateCheck) {
        scope.launch {
            try {
                updateUserPreferences { it.copy(updateCheck = update(it.updateCheck)) }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                println("Update check: could not remember $what: ${exception::class.simpleName}")
            }
        }
    }

    private companion object {
        const val MILLIS_PER_DAY = 24 * 60 * 60 * 1000L
    }
}
