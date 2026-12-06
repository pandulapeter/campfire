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

/**
 * The update check of every build (see the package's `CLAUDE.md`), one per process: [check] is called as the app comes
 * on screen and every time it returns to the foreground, and [CheckForUpdateUseCase] decides whether that day's request
 * is still owed. A process rather than a screen owns it, so that a recreated activity neither sends a second request
 * while one is in flight nor forgets the version it found.
 *
 * @param platform How the request names this build, or null where nothing is ever sent: the web build, and a debug
 *   build, which is an app of its own and would be counted as a device. Asked at every check rather than once, since on
 *   Android whether the build is a debug one is read from the application's context.
 * @param todayEpochDay The UTC date now, in days since 1970-01-01.
 */
class UpdateChecker(
    private val scope: CoroutineScope,
    private val checkForUpdate: CheckForUpdateUseCase,
    private val updateUserPreferences: UpdateUserPreferencesUseCase,
    userPreferences: Flow<UserPreferences?>,
    private val platform: () -> UpdatePlatform?,
    private val versionName: String,
    private val todayEpochDay: () -> Long,
) {
    private var job: Job? = null
    private var isOffForThisRun = false

    /** The version this process's last answer named, until it is opened or dismissed. */
    private val latestVersion = MutableStateFlow<String?>(null)

    /**
     * The version the prompt offers, or null. Gone at once when the switch is turned off, which hides the prompt as
     * every switch only hides; the version found is kept in memory and comes back with the switch.
     */
    val offeredVersion: StateFlow<String?> = combine(latestVersion, userPreferences) { latest, preferences ->
        if (preferences?.isUpdateCheckEnabled != true) {
            null
        } else {
            offeredUpdateVersion(latest = latest, current = versionName, dismissed = preferences.updateCheck.dismissedVersion)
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
            when (val outcome = checkForUpdate(platform = platform, versionName = versionName, todayEpochDay = todayEpochDay())) {
                UpdateCheckOutcome.SwitchedOff, UpdateCheckOutcome.CheckedToday -> Unit
                UpdateCheckOutcome.Unanswered -> println("Update check: no answer")
                UpdateCheckOutcome.NoVersion -> println("Update check: answered without a version")
                is UpdateCheckOutcome.Answered -> {
                    val isNewer = isNewerVersion(outcome.version, versionName)
                    println(if (isNewer) "Update check: a newer version is out" else "Update check: up to date")
                    if (isNewer) latestVersion.value = outcome.version
                }
            }
        }
    }

    /** The prompt's Update was pressed: it goes for this process, and comes back with the next answer if not installed. */
    fun onUpdateOpened() {
        println("Update check: store page opened")
        latestVersion.value = null
    }

    /** The prompt was dismissed: [offeredVersion] is never offered again on this device, a newer one is. */
    fun dismiss() {
        val version = offeredVersion.value ?: return
        println("Update check: dismissed")
        latestVersion.value = null
        scope.launch {
            try {
                updateUserPreferences { it.copy(updateCheck = it.updateCheck.copy(dismissedVersion = version)) }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                println("Update check: could not remember the dismissed version: ${exception::class.simpleName}")
            }
        }
    }
}
