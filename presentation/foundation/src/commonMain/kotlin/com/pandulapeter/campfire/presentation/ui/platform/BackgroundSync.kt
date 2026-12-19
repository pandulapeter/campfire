/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

import androidx.compose.runtime.staticCompositionLocalOf
import com.pandulapeter.campfire.data.model.sync.SyncProgress
import com.pandulapeter.campfire.presentation.localization.AppLocale
import com.pandulapeter.campfire.presentation.localization.currentLanguage
import com.pandulapeter.campfire.presentation.localization.grouped

/**
 * Keeps a sync run alive and visible while the app is not the thing the user is looking at.
 *
 * A run already belongs to the app rather than to a screen (see `SyncRepository.synchronize`), but on a phone that
 * is not enough by itself: Android stops a process nobody can see, and iOS suspends one. Each shell therefore has to
 * tell its platform that something worth keeping alive is going on, in the way that platform understands - a
 * foreground service on Android, a background task on iOS - and both show it to the user as a notification.
 *
 * A shell rather than the shared UI, for the same reason as [FilePicker]: a service and a notification belong to the
 * host application. Desktop and the web provide nothing, because neither needs anything.
 */
fun interface SyncNotifier {

    /**
     * Called with what to show once a run starts (and again should the words change, the language chosen in the app
     * with them), and with null the moment there is nothing to show. Not once per file the run moves: the count is
     * the shell's to keep moving, see [SyncNotification].
     */
    fun onSyncNotificationChanged(notification: SyncNotification?)
}

/**
 * Everything a platform needs in order to show one run. The words arrive already translated, because the language
 * the user picked is only visible to the UI - a notification built from Android resources would follow the system's
 * language instead, and would be in the wrong one for anybody who changed it in the app.
 *
 * The words are handed over as the sentence taken apart - [preparingBody], [progressBodyFormat], and
 * [checkingBodyFormat] - rather than as the text to show right now, because the notification outlives the UI that
 * resolved them: on Android the run and its notification carry on after the app is swiped away, and on iOS the
 * composition stops as soon as the app is in the background, so from that point there is nothing left to send a new
 * text as the count goes up. Handing the shell the pieces lets it keep the text moving on its own, still in the
 * language chosen in the app.
 *
 * @param preparingBody What to say before there is anything to count.
 * @param progressBodyFormat The sentence to put the two counts into, filled in with [withSyncCounts].
 * @param checkingBodyFormat The same for the files the folder is asked about before anything moves
 *   ([SyncProgress.isChecking]).
 * @param stopLabel The label of the action that stops it, where the platform can offer one.
 * @param progress How far the run had got when this was handed over, which is what a platform that starts showing it
 *   at that moment starts from.
 */
data class SyncNotification(
    val channelName: String,
    val title: String,
    val preparingBody: String,
    val progressBodyFormat: String,
    val checkingBodyFormat: String,
    val stopLabel: String,
    val progress: SyncProgress,
)

/** What a run's notification says of [progress], in the words a [SyncNotification] hands over. */
fun syncProgressBody(
    progress: SyncProgress,
    preparingBody: String,
    progressBodyFormat: String,
    checkingBodyFormat: String,
) = when {
    progress.isPreparing -> preparingBody
    progress.isChecking -> checkingBodyFormat.withSyncCounts(progress.completed, progress.total)
    else -> progressBodyFormat.withSyncCounts(progress.completed, progress.total)
}

/**
 * Puts the two counts into the sentence that carries them, grouped as [language] writes a count: the app's language as
 * it stands when the sentence is filled, which the process running a sync always has set (its UI set it), on Android
 * after the app is swiped away too, since the service keeps that process.
 *
 * The placeholders are plain text rather than the localization plugin's `%1$d`, because this substitution has to
 * happen in two places the plugin cannot reach: it only formats inside a composable, and the Android sync service
 * renders the same sentence long after the composition that resolved it is gone (see `SyncNotification`). Keeping
 * the sentence itself in one place per language is worth more here than the plugin's formatting.
 */
fun String.withSyncCounts(completed: Int, total: Int, language: AppLocale = currentLanguage.value) =
    replace(COMPLETED_PLACEHOLDER, completed.grouped(language)).replace(TOTAL_PLACEHOLDER, total.grouped(language))

private const val COMPLETED_PLACEHOLDER = "{completed}"
private const val TOTAL_PLACEHOLDER = "{total}"

/** No-op by default, which is exactly right for the desktop and the web. */
val LocalSyncNotifier = staticCompositionLocalOf { SyncNotifier { } }
