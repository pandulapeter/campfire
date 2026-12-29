/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform.exits

import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * A record of Android's (`ApplicationExitInfo`, whose constants the numbers are, some newer than the oldest Android that
 * keeps records).
 *
 * @param status The signal's number for a process a signal ended.
 * @param isLowMemoryReported False on a device whose kills for memory are recorded as a plain SIGKILL.
 * @param description The system's own words.
 */
@OptIn(ExperimentalTime::class)
internal fun androidExitRecord(
    reason: Int,
    status: Int,
    importance: Int,
    isLowMemoryReported: Boolean,
    processId: Long,
    time: Long,
    description: String?,
    details: () -> String,
): ExitRecord {
    val isInFront = importance == IMPORTANCE_FOREGROUND
    val isMemoryKill = reason == REASON_LOW_MEMORY || reason == REASON_MEMORY_LIMITER ||
        (reason == REASON_SIGNALED && status == SIGKILL && !isLowMemoryReported)
    val name = REASON_NAMES[reason] ?: "reason $reason"
    return ExitRecord(
        id = "$processId/$time",
        isCrash = when {
            isMemoryKill -> isInFront
            reason == REASON_SIGNALED -> status in CRASH_SIGNALS
            else -> reason == REASON_CRASH || reason == REASON_CRASH_NATIVE || reason == REASON_ANR
        },
        processId = processId,
        time = time,
        mayBeException = reason == REASON_CRASH,
        headline = listOfNotNull(
            "${Instant.fromEpochMilliseconds(time)}, $name",
            "status $status".takeIf { status != 0 },
            if (isInFront) "in front" else "importance $importance",
            description?.takeIf { it.isNotBlank() },
        ).joinToString(", "),
        details = details,
    )
}

private const val IMPORTANCE_FOREGROUND = 100
private const val REASON_SIGNALED = 2
private const val REASON_LOW_MEMORY = 3
private const val REASON_CRASH = 4
internal const val REASON_CRASH_NATIVE = 5
private const val REASON_ANR = 6
private const val REASON_MEMORY_LIMITER = 17
private const val SIGKILL = 9

/** SIGILL, SIGTRAP, SIGABRT, SIGBUS, SIGFPE, SIGSEGV, and SIGSYS. */
private val CRASH_SIGNALS = setOf(4, 5, 6, 7, 8, 11, 31)

private val REASON_NAMES = mapOf(
    0 to "ended for a reason unknown",
    1 to "ended by itself",
    REASON_SIGNALED to "ended by a signal",
    REASON_LOW_MEMORY to "ended to free memory",
    REASON_CRASH to "crashed on an error nobody caught",
    REASON_CRASH_NATIVE to "crashed in native code",
    REASON_ANR to "ended as it did not respond",
    7 to "failed to start",
    8 to "ended by a changed permission",
    9 to "ended for using too much of the device",
    10 to "ended by the user",
    11 to "ended as its user was stopped",
    12 to "ended with something it depended on",
    13 to "ended by the system",
    14 to "ended while frozen in the background",
    15 to "ended by a changed component",
    16 to "ended by an update",
    REASON_MEMORY_LIMITER to "ended for using too much memory",
    18 to "ended for breaking a limit of the system's",
)
