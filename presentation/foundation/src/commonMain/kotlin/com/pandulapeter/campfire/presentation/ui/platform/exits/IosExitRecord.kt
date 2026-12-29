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
 * A crash or a hang of MetricKit's (`MXCrashDiagnostic`, `MXHangDiagnostic`), which has no id and no time of its own: it is
 * told from the others by the payload it came in, its place there, and its process, or before iOS 17 its stack, whose
 * addresses are other ones in every process. A hang is one the app survived, so it is never offered: one the system ended the
 * app for is a crash.
 *
 * @param from The start of the time the payload covers, and [until] its end, in milliseconds since the epoch.
 * @param processId Null before iOS 17, which does not say.
 * @param build The version and build of the app that crashed, with the device's model and system.
 * @param signal Null for a hang.
 * @param hangSeconds Null for a crash.
 * @param reasons What else the system says of it, each a line.
 * @param stackTree `MXCallStackTree`'s JSON.
 */
@OptIn(ExperimentalTime::class)
internal fun iosExitRecord(
    from: Long,
    until: Long,
    index: Int,
    processId: Long?,
    build: String,
    signal: Int?,
    hangSeconds: Double?,
    reasons: List<String>,
    stackTree: () -> String,
): ExitRecord {
    val stack by lazy { stackOf(stackTree()) }
    return ExitRecord(
        id = "${if (hangSeconds == null) "crash" else "hang"}/$from/$until/$index/${processId ?: stack.hashCode()}",
        isCrash = hangSeconds == null,
        processId = processId,
        time = until,
        mayBeException = hangSeconds == null && signal == SIGABRT,
        headline = listOf(
            "by ${Instant.fromEpochMilliseconds(until)}",
            if (hangSeconds == null) "crashed" else "did not respond for $hangSeconds seconds",
            build,
        ).joinToString(", "),
        details = { (reasons.filter { it.isNotBlank() } + stack).joinToString("\n") },
    )
}

private const val SIGABRT = 6
