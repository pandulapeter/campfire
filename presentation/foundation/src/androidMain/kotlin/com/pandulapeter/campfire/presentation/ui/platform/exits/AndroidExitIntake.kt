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

import android.app.ActivityManager
import android.app.Application
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import com.pandulapeter.campfire.presentation.ui.platform.exitIntake
import java.io.InputStream
import kotlin.concurrent.thread

/**
 * Writes what Android recorded of the processes of the app's that ended before this one into the log, see [ExitIntake]:
 * kept from Android 11 on, a native crash's trace from Android 12 on. Off the main thread, since a trace can be megabytes.
 * Called once, after the log is installed.
 */
fun takeExitRecordsOfAndroid(context: Context) {
    val intake = exitIntake ?: return
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
    thread(name = "ExitRecords", priority = Thread.MIN_PRIORITY) {
        try {
            val activityManager = context.getSystemService(ActivityManager::class.java)
            // The renderer of a web view is recorded as a process of the app's too, which outlives it and any page it was reading.
            intake.take(
                activityManager.getHistoricalProcessExitReasons(context.packageName, 0, 0)
                    .filter { it.processName == Application.getProcessName() }
                    .map { it.toRecord() },
            )
        } catch (exception: Exception) {
            println("Could not read the system's records: ${exception.message}")
        }
    }
}

@RequiresApi(Build.VERSION_CODES.R)
private fun ApplicationExitInfo.toRecord() = androidExitRecord(
    reason = reason,
    status = status,
    importance = importance,
    isLowMemoryReported = ActivityManager.isLowMemoryKillReportSupported(),
    processId = pid.toLong(),
    time = timestamp,
    words = toString(),
    details = {
        try {
            traceInputStream?.use { it.readAtMost(MAX_TRACE_BYTES) }
                ?.let { if (reason == REASON_CRASH_NATIVE) crashOf(it) else blockedThreadsOf(it.decodeToString()) }
                .orEmpty()
        } catch (exception: Exception) {
            "Could not read the trace: ${exception.message}"
        }
    },
)

private fun InputStream.readAtMost(limit: Int): ByteArray {
    val bytes = ByteArray(limit)
    var size = 0
    while (size < limit) {
        val count = read(bytes, size, limit - size)
        if (count < 0) break
        size += count
    }
    return bytes.copyOf(size)
}

/** The main thread is near the start of a dump, and a tombstone's threads come before the system's log it ends in. */
private const val MAX_TRACE_BYTES = 2 * 1024 * 1024
