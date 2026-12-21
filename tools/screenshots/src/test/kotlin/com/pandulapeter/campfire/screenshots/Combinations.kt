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

import androidx.compose.ui.test.ExperimentalTestApi
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.domain.api.preferences.UpdateUserPreferencesUseCase
import com.pandulapeter.campfire.presentation.localization.AppLocale
import kotlinx.coroutines.runBlocking
import org.koin.mp.KoinPlatform
import kotlin.test.fail

/** The windows a combination is shown in, by the name a failure gives them. */
internal val combinedWindows = mapOf(
    "phone" to TestWindow.PHONE,
    "phone on its side" to TestWindow.PHONE_ON_ITS_SIDE,
    "tablet" to TestWindow.TABLET,
    "desktop" to TestWindow.DESKTOP,
)

/**
 * Runs [problemsOf] on every combination of [settings] that [coveringRows] picks and [isShownHere] keeps (those of the
 * window this app was started in), over one start of the app, and fails with everything it found in all of them. It is
 * handed the screen of the combination before too, so that the app can be brought from the one to the other while it runs.
 *
 * A failure names its combination by its number and by every value of it: `CAMPFIRE_COMBINATION=<number>` in the
 * environment of the same Gradle command runs it alone, from the one before it as the whole run does.
 */
internal fun <S> AppTestScope.checkCombinations(
    settings: List<Setting<S>>,
    start: S,
    crashes: CrashRecorder,
    required: List<Map<Int, Int>> = emptyList(),
    isShownHere: (S) -> Boolean,
    problemsOf: AppTestScope.(screen: S, before: S) -> List<String>,
) {
    val rows = coveringRows(settings.map { it.options.size }, required).withIndex().filter { isShownHere(settings.applyRow(it.value, start)) }
    val befores = listOf(start) + rows.map { settings.applyRow(it.value, start) }
    val only = System.getenv("CAMPFIRE_COMBINATION")?.toInt()
    val failures = rows.zip(befores).filter { (row, _) -> only == null || row.index == only }.mapNotNull { (indexedRow, before) ->
        val (index, row) = indexedRow
        val problems = try {
            problemsOf(settings.applyRow(row, start), before).also { crashes.check() }
        } catch (throwable: Throwable) {
            // The app may be left anywhere, so the combinations after it would fail for this one's reason.
            throw AssertionError("Combination $index ended in $throwable: ${settings.describe(row)}", throwable)
        }
        problems.takeIf { it.isNotEmpty() }?.joinToString("\n", prefix = "Combination $index, ${settings.describe(row)}:\n")
    }
    if (failures.isNotEmpty()) fail(failures.joinToString("\n\n"))
}

/** The running app given [preferences], as its switches write them, and the system text size it is shown at. */
@OptIn(ExperimentalTestApi::class)
internal fun AppTestScope.show(preferences: UserPreferences, textScale: Float) {
    setTextScale(textScale)
    locale = AppLocale.findByCode(preferences.language.id)
    fun update(transform: (UserPreferences) -> UserPreferences) {
        runBlocking { KoinPlatform.getKoin().get<UpdateUserPreferencesUseCase>()(transform) }
        waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { viewModel.preferencesController.userPreferences.value.let { it != null && transform(it) == it } }
        waitForIdle()
    }
    // Apart from the rest, as Settings writes it, and never synced with them: `ApplyLanguagePreference` writes state as it
    // is composed, for which Compose forgets what else changed in that frame inside a subcomposition, the navigation's.
    update { it.copy(language = preferences.language) }
    // The app's own notes, neither of them varied, are kept: it may write one more while this is awaited (the count of a
    // song just opened, the tuner's of having asked for the microphone, which waits for its settings to hold still).
    update { preferences.copy(songOpens = it.songOpens, tunerSettings = it.tunerSettings) }
}
