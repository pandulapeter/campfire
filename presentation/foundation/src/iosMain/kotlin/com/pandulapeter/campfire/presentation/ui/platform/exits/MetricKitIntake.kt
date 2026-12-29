/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(BetaInteropApi::class, ExperimentalForeignApi::class)

package com.pandulapeter.campfire.presentation.ui.platform.exits

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.Foundation.NSBundle
import platform.Foundation.NSDate
import platform.Foundation.NSLock
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUnitDuration
import platform.Foundation.create
import platform.Foundation.timeIntervalSince1970
import platform.MetricKit.MXCallStackTree
import platform.MetricKit.MXCrashDiagnostic
import platform.MetricKit.MXDiagnostic
import platform.MetricKit.MXDiagnosticPayload
import platform.MetricKit.MXHangDiagnostic
import platform.MetricKit.MXMetricManager
import platform.MetricKit.MXMetricManagerSubscriberProtocol
import platform.darwin.DISPATCH_QUEUE_PRIORITY_LOW
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_global_queue

/**
 * Writes the crashes and hangs MetricKit recorded of the app's earlier processes into the log, see [ExitIntake]. MetricKit
 * collects them on the device whether it is asked or not and hands them to the app alone; nothing is sent. It hands over what
 * is new on a queue of its own, some time after the start, while what it handed over before is there to be read, which covers
 * a process that ended before writing it down. A process ended for memory is not among them: MetricKit only counts those.
 */
internal fun takeDiagnosticsOfMetricKit(intake: ExitIntake) {
    if (subscriber != null) return
    val metricKitSubscriber = MetricKitSubscriber(intake).also { subscriber = it }
    dispatch_async(dispatch_get_global_queue(DISPATCH_QUEUE_PRIORITY_LOW.toLong(), 0u)) {
        val manager = MXMetricManager.sharedManager
        metricKitSubscriber.take(manager.pastDiagnosticPayloads)
        manager.addSubscriber(metricKitSubscriber)
    }
}

/** Held for as long as the process lives, whatever MetricKit does with its subscribers. */
private var subscriber: MetricKitSubscriber? = null

private class MetricKitSubscriber(private val intake: ExitIntake) : NSObject(), MXMetricManagerSubscriberProtocol {
    private val lock = NSLock()

    override fun didReceiveDiagnosticPayloads(payloads: List<*>) = take(payloads)

    fun take(payloads: List<*>) {
        lock.lock()
        try {
            intake.take(payloads.filterIsInstance<MXDiagnosticPayload>().flatMap { it.toRecords(NSBundle.mainBundle.bundleIdentifier) })
        } catch (exception: Exception) {
            println("Could not read the system's records: ${exception.message}")
        } finally {
            lock.unlock()
        }
    }
}

/** @param applicationId Whose records are taken. */
internal fun MXDiagnosticPayload.toRecords(applicationId: String?) =
    crashDiagnostics.orEmpty().filterIsInstance<MXCrashDiagnostic>().filter { it.isOf(applicationId) }.mapIndexed { index, crash ->
        crash.toRecord(
            payload = this,
            index = index,
            signal = crash.signal?.intValue,
            hangSeconds = null,
            reasons = listOfNotNull(
                "Signal ${crash.signal}, exception type ${crash.exceptionType}, code ${crash.exceptionCode}",
                crash.terminationReason,
                if (isIos(17)) crash.exceptionReason?.let { "${it.exceptionName}: ${it.composedMessage}" } else null,
            ),
            stackTree = crash.callStackTree,
        )
    } + hangDiagnostics.orEmpty().filterIsInstance<MXHangDiagnostic>().filter { it.isOf(applicationId) }.mapIndexed { index, hang ->
        hang.toRecord(
            payload = this,
            index = index,
            signal = null,
            hangSeconds = hang.hangDuration.measurementByConvertingToUnit(NSUnitDuration.seconds).doubleValue,
            reasons = emptyList(),
            stackTree = hang.callStackTree,
        )
    }

private fun MXDiagnostic.toRecord(
    payload: MXDiagnosticPayload,
    index: Int,
    signal: Int?,
    hangSeconds: Double?,
    reasons: List<String>,
    stackTree: MXCallStackTree,
) = iosExitRecord(
    from = payload.timeStampBegin.inMilliseconds,
    until = payload.timeStampEnd.inMilliseconds,
    index = index,
    processId = if (isIos(17)) metaData.pid.toLong().takeIf { it > 0 } else null,
    build = "Campfire $applicationVersion (${metaData.applicationBuildVersion}), ${metaData.osVersion}, " +
        "${metaData.deviceType}, ${metaData.platformArchitecture}",
    signal = signal,
    hangSeconds = hangSeconds,
    reasons = reasons,
    stackTree = { NSString.create(data = stackTree.JSONRepresentation(), encoding = NSUTF8StringEncoding)?.toString().orEmpty() },
)

private val NSDate.inMilliseconds get() = (timeIntervalSince1970 * 1000).toLong()

/** Not the widgets' or the share extension's, which end by themselves. Before iOS 26 the system does not say whose one is. */
private fun MXDiagnostic.isOf(applicationId: String?) = !isIos(26) || metaData.bundleIdentifier == applicationId

private fun isIos(version: Long) = NSProcessInfo.processInfo.operatingSystemVersion.useContents { majorVersion >= version }
