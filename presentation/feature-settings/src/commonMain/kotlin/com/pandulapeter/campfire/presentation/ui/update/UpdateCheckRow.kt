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

/** What Settings' Check for updates row says, and so what pressing it does ([updateCheckRowOf]). */
internal sealed interface UpdateCheckRow {

    /** A newer version is known: the row names it, and opens the build's store page rather than asking again. */
    data class NewerVersion(val version: String) : UpdateCheckRow

    /** Today's request is in flight. */
    data object Checking : UpdateCheckRow

    /** The last request got no answer (no connection, a timeout): pressing asks again, since the day is still owed. */
    data object Unanswered : UpdateCheckRow

    /** Today's request had an answer naming nothing newer: pressing sends nothing, as the day's one request is spent. */
    data object UpToDate : UpdateCheckRow

    /** Nothing asked yet today: pressing sends the day's request now. */
    data object NotCheckedToday : UpdateCheckRow
}

/**
 * What the row says from what the check remembers ([updateCheck]), the running [current] version, and whether a request
 * is in flight or went unanswered. A newer version is named whatever Later said to the prompt: somebody who opens the row
 * is asking.
 */
internal fun updateCheckRowOf(
    updateCheck: UpdateCheck,
    current: String,
    todayEpochDay: Long,
    isChecking: Boolean,
    wasUnanswered: Boolean,
): UpdateCheckRow {
    val latest = updateCheck.latestVersion
    return when {
        isChecking -> UpdateCheckRow.Checking
        latest != null && isNewerVersion(latest, current) -> UpdateCheckRow.NewerVersion(latest)
        wasUnanswered -> UpdateCheckRow.Unanswered
        updateCheck.lastEpochDay == todayEpochDay -> UpdateCheckRow.UpToDate
        else -> UpdateCheckRow.NotCheckedToday
    }
}
