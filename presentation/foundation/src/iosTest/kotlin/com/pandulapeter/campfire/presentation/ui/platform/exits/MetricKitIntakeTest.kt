/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(BetaInteropApi::class)

package com.pandulapeter.campfire.presentation.ui.platform.exits

import kotlinx.cinterop.BetaInteropApi
import platform.Foundation.NSData
import platform.Foundation.NSDate
import platform.Foundation.NSMeasurement
import platform.Foundation.NSNumber
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUnitDuration
import platform.Foundation.create
import platform.Foundation.dataUsingEncoding
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.MetricKit.MXCallStackTree
import platform.MetricKit.MXCrashDiagnostic
import platform.MetricKit.MXDiagnosticPayload
import platform.MetricKit.MXHangDiagnostic
import platform.MetricKit.MXMetaData
import kotlin.test.Test
import kotlin.test.assertEquals

/** Payloads of MetricKit's own types, which the simulator never hands over. */
class MetricKitIntakeTest {

    private class MetaData(private val bundle: String) : MXMetaData() {
        override fun bundleIdentifier() = bundle
        override fun applicationBuildVersion() = "630"
        override fun osVersion() = "iPhone OS 27.3 (24C64)"
        override fun deviceType() = "iPhone18,3"
        override fun platformArchitecture() = "arm64e"
        override fun pid() = 4242
    }

    private class Tree : MXCallStackTree() {
        override fun JSONRepresentation(): NSData = NSString.create(
            string = """{"callStacks": [{"threadAttributed": true, "callStackRootFrames": [
                {"binaryUUID": "70B8", "offsetIntoBinaryTextSegment": 16, "binaryName": "Campfire", "address": 4096}]}]}""",
        ).dataUsingEncoding(NSUTF8StringEncoding)!!
    }

    private class Crash(private val bundle: String) : MXCrashDiagnostic() {
        override fun metaData() = MetaData(bundle)
        override fun applicationVersion() = "6.3.0"
        override fun callStackTree() = Tree()
        override fun signal() = NSNumber(int = 11)
        override fun exceptionType() = NSNumber(int = 1)
        override fun exceptionCode() = NSNumber(int = 0)
        override fun terminationReason() = "Namespace SIGNAL, Code 11"
        override fun exceptionReason() = null
    }

    private class Hang(private val bundle: String) : MXHangDiagnostic() {
        override fun metaData() = MetaData(bundle)
        override fun applicationVersion() = "6.3.0"
        override fun callStackTree() = Tree()
        override fun hangDuration() = NSMeasurement(doubleValue = 6_000.0, unit = NSUnitDuration.milliseconds)
    }

    private class Payload(private val bundle: String) : MXDiagnosticPayload() {
        override fun timeStampBegin() = NSDate.dateWithTimeIntervalSince1970(0.0)
        override fun timeStampEnd() = NSDate.dateWithTimeIntervalSince1970(60.0)
        override fun crashDiagnostics() = listOf(Crash(bundle))
        override fun hangDiagnostics() = listOf(Hang(bundle))
    }

    @Test
    fun `a payload’s crash and hang are records with their stack and build`() {
        val (crash, hang) = Payload(bundle = "com.pandulapeter.campfire").toRecords("com.pandulapeter.campfire")
        val build = "Campfire 6.3.0 (630), iPhone OS 27.3 (24C64), iPhone18,3, arm64e"
        val stack = "  #0 Campfire 0x1000 +16\nCampfire 70B8 loaded at 0xff0"
        assertEquals("by 1970-01-01T00:01:00Z, crashed, $build", crash.headline)
        assertEquals("Signal 11, exception type 1, code 0\nNamespace SIGNAL, Code 11\n$stack", crash.details())
        assertEquals(4242, crash.processId)
        assertEquals("by 1970-01-01T00:01:00Z, did not respond for 6.0 seconds, $build", hang.headline)
        assertEquals(stack, hang.details())
        assertEquals(listOf(true, false), listOf(crash.isCrash, hang.isCrash))
    }

    @Test
    fun `what a widget or the share extension recorded is not the app’s`() =
        assertEquals(emptyList(), Payload(bundle = "com.pandulapeter.campfire.widgets").toRecords("com.pandulapeter.campfire"))
}
